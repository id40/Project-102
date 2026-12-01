from __future__ import annotations

from collections import Counter
from dataclasses import dataclass
import hashlib
import json
import math
from pathlib import Path
import re
from typing import Dict, List, Optional, Sequence, Tuple

from risk_engine import normalize_text

_WORD_RE = re.compile(r"[^\W_]+", flags=re.UNICODE)


def _char_ngrams(text: str, n_min: int = 3, n_max: int = 5) -> Dict[str, float]:
    padded = f" {text} "
    counts: Counter[str] = Counter()
    length = len(padded)
    for n in range(n_min, n_max + 1):
        if length < n:
            continue
        for i in range(length - n + 1):
            counts[padded[i : i + n]] += 1.0
    norm = math.sqrt(sum(v * v for v in counts.values()))
    if norm == 0.0:
        return {}
    return {k: v / norm for k, v in counts.items()}


def _cosine_sparse(a: Dict[str, float], b: Dict[str, float]) -> float:
    if not a or not b:
        return 0.0
    if len(a) > len(b):
        a, b = b, a
    return sum(val * b.get(key, 0.0) for key, val in a.items())


def _cosine_dense(a: Sequence[float], b: Sequence[float]) -> float:
    if len(a) != len(b) or not a:
        return 0.0
    return sum(x * y for x, y in zip(a, b))


@dataclass(frozen=True)
class SemanticDecision:
    corroborated: bool
    scam_similarity: float
    benign_similarity: float
    status: str


class LocalPrototypeSemanticScorer:
    """
    Zero-dependency char-ngram prototype cosine scorer for offline baseline tuning.
    Compares normalized context against scam and benign examples from train.jsonl.
    Similarity is never treated as a probability; corroboration requires both
    scam_similarity >= min_scam_sim and (scam_similarity - benign_similarity) >= min_margin.
    """

    def __init__(
        self,
        scam_examples: Sequence[str],
        benign_examples: Sequence[str],
        min_scam_sim: float = 0.22,
        min_margin: float = 0.05,
    ) -> None:
        self._scam_vecs = [_char_ngrams(normalize_text(x)) for x in scam_examples if normalize_text(x)]
        self._benign_vecs = [_char_ngrams(normalize_text(x)) for x in benign_examples if normalize_text(x)]
        self._min_scam_sim = min_scam_sim
        self._min_margin = min_margin

    @classmethod
    def from_jsonl(cls, path: Path, **kwargs: float) -> LocalPrototypeSemanticScorer:
        scam: List[str] = []
        benign: List[str] = []
        with path.open("r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if not line:
                    continue
                rec = json.loads(line)
                joined = " ".join(rec.get("utterances", []))
                if rec.get("label") == "scam":
                    scam.append(joined)
                else:
                    benign.append(joined)
        return cls(scam, benign, **kwargs)

    def score_detail(self, normalized_context: str) -> SemanticDecision:
        if not normalized_context or not self._scam_vecs:
            return SemanticDecision(False, 0.0, 0.0, "UNAVAILABLE")
        vec = _char_ngrams(normalized_context)
        scam_sim = max((_cosine_sparse(vec, p) for p in self._scam_vecs), default=0.0)
        benign_sim = max((_cosine_sparse(vec, p) for p in self._benign_vecs), default=0.0)
        corroborated = (scam_sim >= self._min_scam_sim) and ((scam_sim - benign_sim) >= self._min_margin)
        return SemanticDecision(corroborated, scam_sim, benign_sim, "OK")

    def evaluate(self, normalized_context: str) -> Tuple[bool, str]:
        decision = self.score_detail(normalized_context)
        return decision.corroborated, decision.status


def verify_sha256(file_path: Path, expected_sha256: str) -> bool:
    h = hashlib.sha256()
    with file_path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().lower() == expected_sha256.lower()


class TrainedJsonSemanticScorer:
    """
    Loads the trained TF-IDF + Logistic Regression semantic model from
    models/semantic/trained_semantic_model.json after verifying manifest SHA-256.
    """

    def __init__(self, model_dir: Path) -> None:
        self._model_dir = model_dir
        self._available = False
        self._vocab: Dict[str, int] = {}
        self._idf: List[float] = []
        self._weights: List[float] = []
        self._bias: float = 0.0
        self._threshold: float = 0.65
        self._n_min: int = 3
        self._n_max: int = 5
        self._word_n_max: int = 0
        self._load()

    def _load(self) -> None:
        manifest_path = self._model_dir / "manifest.json"
        if not manifest_path.exists():
            return
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        model_file = manifest.get("model_file")
        expected_hash = manifest.get("sha256", "")
        if not model_file:
            return
        model_path = self._model_dir / model_file
        if not model_path.exists() or not verify_sha256(model_path, expected_hash):
            raise ValueError("Trained semantic model missing or SHA-256 mismatch")

        data = json.loads(model_path.read_text(encoding="utf-8"))
        self._vocab = {k: int(v) for k, v in data["vocab"].items()}
        self._idf = [float(x) for x in data["idf"]]
        self._weights = [float(x) for x in data["weights"]]
        self._bias = float(data["bias"])
        self._threshold = float(data["threshold"])
        self._n_min = int(data.get("n_min", 3))
        self._n_max = int(data.get("n_max", 5))
        self._word_n_max = int(data.get("word_n_max", 0))
        self._available = True

    def score_probability(self, normalized_context: str) -> Optional[float]:
        if not self._available or not normalized_context:
            return None
        padded = f" {normalized_context} "
        counts: Counter[str] = Counter()
        length = len(padded)
        for n in range(self._n_min, self._n_max + 1):
            if length < n:
                continue
            for i in range(length - n + 1):
                counts[padded[i : i + n]] += 1
        if self._word_n_max > 0:
            tokens = _WORD_RE.findall(normalized_context)
            t_len = len(tokens)
            for k in range(1, self._word_n_max + 1):
                if t_len < k:
                    continue
                for i in range(t_len - k + 1):
                    counts[f"w:{' '.join(tokens[i : i + k])}"] += 1

        vec: Dict[int, float] = {}
        for gram, tf in counts.items():
            idx = self._vocab.get(gram)
            if idx is not None:
                vec[idx] = (1.0 + math.log(tf)) * self._idf[idx]
        norm = math.sqrt(sum(v * v for v in vec.values()))
        if norm > 0.0:
            z = self._bias + sum(self._weights[idx] * (val / norm) for idx, val in vec.items())
        else:
            z = self._bias
        return 1.0 / (1.0 + math.exp(-z)) if z >= 0 else math.exp(z) / (1.0 + math.exp(z))

    def evaluate(self, normalized_context: str) -> Tuple[bool, str]:
        score = self.score_probability(normalized_context)
        if score is None:
            return False, "UNAVAILABLE"
        return score >= self._threshold, "OK"


class MiniLMOnnxSemanticScorer:
    """
    Optional ONNX Runtime scorer for multilingual MiniLM / E5-small.
    Verifies model SHA-256 digest from manifest.json before loading; degrades safely
    to UNAVAILABLE/FAILED if dependencies or model artifacts are absent or invalid.
    """

    def __init__(
        self,
        model_dir: Path,
        scam_embeddings: Sequence[Sequence[float]],
        benign_embeddings: Sequence[Sequence[float]],
        min_scam_sim: float = 0.55,
        min_margin: float = 0.08,
    ) -> None:
        self._model_dir = model_dir
        self._scam_embeddings = list(scam_embeddings)
        self._benign_embeddings = list(benign_embeddings)
        self._min_scam_sim = min_scam_sim
        self._min_margin = min_margin
        self._session = None
        self._tokenizer = None
        self._available = False
        self._init_runtime()

    def _init_runtime(self) -> None:
        manifest_path = self._model_dir / "manifest.json"
        if not manifest_path.exists():
            return
        try:
            import onnxruntime as ort  # type: ignore
            from transformers import AutoTokenizer  # type: ignore
        except ImportError:
            return

        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        onnx_path = self._model_dir / manifest["onnx_file"]
        expected_hash = manifest["sha256"]
        if not onnx_path.exists() or not verify_sha256(onnx_path, expected_hash):
            raise ValueError("ONNX model missing or SHA-256 digest mismatch")

        self._tokenizer = AutoTokenizer.from_pretrained(str(self._model_dir), local_files_only=True)
        self._session = ort.InferenceSession(str(onnx_path), providers=["CPUExecutionProvider"])
        self._available = True

    def _embed(self, text: str) -> List[float]:
        assert self._tokenizer is not None and self._session is not None
        encoded = self._tokenizer(
            text,
            padding=True,
            truncation=True,
            max_length=128,
            return_tensors="np",
        )
        inputs = {k: encoded[k] for k in ("input_ids", "attention_mask") if k in encoded}
        outputs = self._session.run(None, inputs)
        token_embeddings = outputs[0][0]  # [seq_len, hidden]
        mask = encoded["attention_mask"][0]  # [seq_len]
        dims = len(token_embeddings[0])
        pooled = [0.0] * dims
        denom = float(sum(int(m) for m in mask)) or 1.0
        for tok_vec, m in zip(token_embeddings, mask):
            if int(m) == 1:
                for i in range(dims):
                    pooled[i] += float(tok_vec[i])
        pooled = [v / denom for v in pooled]
        norm = math.sqrt(sum(v * v for v in pooled)) or 1.0
        return [v / norm for v in pooled]

    def evaluate(self, normalized_context: str) -> Tuple[bool, str]:
        if not self._available or not normalized_context:
            return False, "UNAVAILABLE"
        try:
            vec = self._embed(normalized_context)
            scam_sim = max((_cosine_dense(vec, p) for p in self._scam_embeddings), default=0.0)
            benign_sim = max((_cosine_dense(vec, p) for p in self._benign_embeddings), default=0.0)
            corroborated = (scam_sim >= self._min_scam_sim) and ((scam_sim - benign_sim) >= self._min_margin)
            return corroborated, "OK"
        except Exception:
            return False, "FAILED"
