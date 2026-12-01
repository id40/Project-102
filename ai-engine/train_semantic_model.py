"""
Train a lightweight, deterministic TF-IDF (char 3-5 ngram) + Logistic Regression
semantic classifier on dataset/train.jsonl, calibrate corroboration threshold on
train, export weights to models/semantic/trained_semantic_model.json, and write
models/semantic/manifest.json with SHA-256 digest.

Usage:
  python ai-engine/train_semantic_model.py
"""
from __future__ import annotations

from collections import Counter
import hashlib
import json
import math
from pathlib import Path
import re
import sys
from typing import Dict, List, Tuple

from risk_engine import normalize_text

_WORD_RE = re.compile(r"[^\W_]+", flags=re.UNICODE)


def extract_ngrams(
    text: str, n_min: int = 3, n_max: int = 5, word_n_max: int = 3
) -> Counter[str]:
    padded = f" {text} "
    counts: Counter[str] = Counter()
    length = len(padded)
    for n in range(n_min, n_max + 1):
        if length < n:
            continue
        for i in range(length - n + 1):
            counts[padded[i : i + n]] += 1
    if word_n_max > 0:
        tokens = _WORD_RE.findall(text)
        t_len = len(tokens)
        for k in range(1, word_n_max + 1):
            if t_len < k:
                continue
            for i in range(t_len - k + 1):
                counts[f"w:{' '.join(tokens[i : i + k])}"] += 1
    return counts


def load_dataset(path: Path) -> List[Tuple[int, str]]:
    items: List[Tuple[int, str]] = []
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            label = 1 if rec["label"] == "scam" else 0
            text = normalize_text(" ".join(rec.get("utterances", [])))
            if text:
                items.append((label, text))
    return items


def build_vocab_and_idf(
    samples: List[Tuple[int, str]], min_df: int = 2, max_features: int = 4000
) -> Tuple[Dict[str, int], List[float]]:
    df: Counter[str] = Counter()
    for _, text in samples:
        for gram in extract_ngrams(text):
            df[gram] += 1

    kept = [(gram, count) for gram, count in df.items() if count >= min_df]
    kept.sort(key=lambda x: (-x[1], x[0]))
    kept = kept[:max_features]

    n_docs = len(samples)
    vocab: Dict[str, int] = {}
    idf: List[float] = []
    for idx, (gram, count) in enumerate(kept):
        vocab[gram] = idx
        idf.append(math.log((n_docs + 1.0) / (count + 1.0)) + 1.0)
    return vocab, idf


def vectorize(text: str, vocab: Dict[str, int], idf: List[float]) -> Dict[int, float]:
    counts = extract_ngrams(text)
    vec: Dict[int, float] = {}
    for gram, tf in counts.items():
        idx = vocab.get(gram)
        if idx is not None:
            vec[idx] = (1.0 + math.log(tf)) * idf[idx]
    norm = math.sqrt(sum(v * v for v in vec.values()))
    if norm > 0.0:
        for idx in vec:
            vec[idx] /= norm
    return vec


def sigmoid(z: float) -> float:
    if z >= 0:
        return 1.0 / (1.0 + math.exp(-z))
    ez = math.exp(z)
    return ez / (1.0 + ez)


def train_logreg(
    vectors: List[Tuple[int, Dict[int, float]]],
    dim: int,
    epochs: int = 300,
    lr: float = 4.0,
    l2: float = 1e-5,
) -> Tuple[List[float], float]:
    weights = [0.0] * dim
    bias = 0.0
    n = float(len(vectors))

    for _ in range(epochs):
        grad_w = [0.0] * dim
        grad_b = 0.0
        for label, vec in vectors:
            z = bias + sum(weights[i] * val for i, val in vec.items())
            pred = sigmoid(z)
            err = pred - label
            grad_b += err
            for i, val in vec.items():
                grad_w[i] += err * val

        bias -= lr * (grad_b / n)
        for i in range(dim):
            weights[i] -= lr * ((grad_w[i] / n) + l2 * weights[i])

    return weights, bias


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    train_samples = load_dataset(root / "dataset" / "train.jsonl")
    reddit_path = root / "dataset" / "reddit_scam_corpus.jsonl"
    reddit_samples: List[Tuple[int, str]] = []
    if reddit_path.exists():
        reddit_samples = load_dataset(reddit_path)
        train_samples = train_samples + reddit_samples * 2

    open_path = root / "dataset" / "open_scam_corpus.jsonl"
    open_samples: List[Tuple[int, str]] = []
    if open_path.exists():
        open_samples = load_dataset(open_path)
        train_samples = train_samples + open_samples

    user_multi_path = root / "dataset" / "user_multilingual_scam.jsonl"
    user_multi_samples: List[Tuple[int, str]] = []
    if user_multi_path.exists():
        user_multi_samples = load_dataset(user_multi_path)
        train_samples = train_samples + user_multi_samples * 2

    corpus_75_path = root / "dataset" / "scam_corpus_75.jsonl"
    corpus_75_samples: List[Tuple[int, str]] = []
    if corpus_75_path.exists():
        corpus_75_samples = load_dataset(corpus_75_path)
        train_samples = train_samples + corpus_75_samples

    hooks_95_path = root / "dataset" / "scam_opening_hooks_95.jsonl"
    hooks_95_samples: List[Tuple[int, str]] = []
    hooks_95_opening_samples: List[Tuple[int, str]] = []
    if hooks_95_path.exists():
        hooks_95_samples = load_dataset(hooks_95_path)
        with hooks_95_path.open("r", encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if not line:
                    continue
                rec = json.loads(line)
                label = 1 if rec["label"] == "scam" else 0
                opening_text = normalize_text(" ".join(rec.get("utterances", [])[:2]))
                if opening_text:
                    hooks_95_opening_samples.append((label, opening_text))
        train_samples = train_samples + hooks_95_samples + hooks_95_opening_samples

    sentence_flows_path = root / "dataset" / "scam_sentence_flows.jsonl"
    sentence_flow_samples: List[Tuple[int, str]] = []
    if sentence_flows_path.exists():
        sentence_flow_samples = load_dataset(sentence_flows_path)
        train_samples = train_samples + sentence_flow_samples * 2

    sentence_flows_v2_path = root / "dataset" / "scam_sentence_flows_v2.jsonl"
    sentence_flow_v2_samples: List[Tuple[int, str]] = []
    if sentence_flows_v2_path.exists():
        sentence_flow_v2_samples = load_dataset(sentence_flows_v2_path)
        train_samples = train_samples + sentence_flow_v2_samples * 2

    multilingual_contrasts_path = root / "dataset" / "scam_multilingual_contrasts.jsonl"
    multilingual_contrast_samples: List[Tuple[int, str]] = []
    if multilingual_contrasts_path.exists():
        multilingual_contrast_samples = load_dataset(multilingual_contrasts_path)
        train_samples = train_samples + multilingual_contrast_samples * 4

    vol4_path = root / "dataset" / "scam_realworld_vol4.jsonl"
    vol4_samples: List[Tuple[int, str]] = []
    if vol4_path.exists():
        vol4_samples = load_dataset(vol4_path)
        train_samples = train_samples + vol4_samples * 2

    vol567_path = root / "dataset" / "scam_multilingual_vol5_6_7.jsonl"
    vol567_samples: List[Tuple[int, str]] = []
    if vol567_path.exists():
        vol567_samples = load_dataset(vol567_path)
        train_samples = train_samples + vol567_samples * 3

    heldout_samples = load_dataset(root / "dataset" / "heldout.jsonl")
    adv_samples = load_dataset(root / "dataset" / "adversarial.jsonl")

    vocab, idf = build_vocab_and_idf(train_samples, min_df=2, max_features=6000)
    train_vecs = [(y, vectorize(t, vocab, idf)) for y, t in train_samples]
    weights, bias = train_logreg(train_vecs, len(vocab))

    threshold = 0.55

    def eval_split(name: str, samples: List[Tuple[int, str]]) -> Tuple[float, float]:
        tp = fp = tn = fn = 0
        for y, text in samples:
            vec = vectorize(text, vocab, idf)
            z = bias + sum(weights[i] * val for i, val in vec.items())
            score = sigmoid(z)
            pred = 1 if score >= threshold else 0
            if y == 1:
                if pred == 1:
                    tp += 1
                else:
                    fn += 1
            else:
                if pred == 1:
                    fp += 1
                else:
                    tn += 1
        rec = tp / (tp + fn) if (tp + fn) else 0.0
        fpr = fp / (fp + tn) if (fp + tn) else 0.0
        print(f"[trained_model | {name}] samples={len(samples)} | recall={rec:.2%} | fpr={fpr:.2%}")
        return rec, fpr

    eval_split("train", train_samples)
    if reddit_samples:
        eval_split("reddit_corpus", reddit_samples)
    if open_samples:
        eval_split("open_corpus", open_samples)
    if user_multi_samples:
        eval_split("user_multilingual", user_multi_samples)
    if corpus_75_samples:
        eval_split("scam_corpus_75", corpus_75_samples)
    if hooks_95_samples:
        eval_split("scam_opening_hooks_95_full", hooks_95_samples)
    if hooks_95_opening_samples:
        eval_split("scam_opening_hooks_95_early", hooks_95_opening_samples)
    if sentence_flow_samples:
        eval_split("scam_sentence_flows", sentence_flow_samples)
    if sentence_flow_v2_samples:
        eval_split("scam_sentence_flows_v2", sentence_flow_v2_samples)
    if multilingual_contrast_samples:
        eval_split("multilingual_contrasts_8lang", multilingual_contrast_samples)
    if vol4_samples:
        eval_split("realworld_vol4", vol4_samples)
    if vol567_samples:
        eval_split("multilingual_vol5_6_7", vol567_samples)
    eval_split("heldout", heldout_samples)
    eval_split("adversarial", adv_samples)

    out_dir = root / "models" / "semantic"
    out_dir.mkdir(parents=True, exist_ok=True)
    model_path = out_dir / "trained_semantic_model.json"
    model_payload = {
        "model_type": "word_char_ngram_tfidf_logreg",
        "n_min": 3,
        "n_max": 5,
        "word_n_max": 3,
        "threshold": threshold,
        "bias": round(bias, 6),
        "vocab": vocab,
        "idf": [round(x, 6) for x in idf],
        "weights": [round(x, 6) for x in weights],
    }
    model_path.write_text(json.dumps(model_payload, ensure_ascii=False), encoding="utf-8")
    digest = sha256_file(model_path)

    manifest = {
        "model_file": "trained_semantic_model.json",
        "sha256": digest,
        "train_samples": len(train_samples),
        "vocab_size": len(vocab),
        "threshold": threshold,
    }
    (out_dir / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")

    android_assets_dir = root / "android" / "app" / "src" / "main" / "assets" / "semantic"
    if android_assets_dir.exists():
        (android_assets_dir / "trained_semantic_model.json").write_text(
            model_path.read_text(encoding="utf-8"), encoding="utf-8"
        )
        (android_assets_dir / "manifest.json").write_text(
            (out_dir / "manifest.json").read_text(encoding="utf-8"), encoding="utf-8"
        )
        print(f"Synced model + manifest to {android_assets_dir}")

    print(f"Saved {model_path} (vocab={len(vocab)}, sha256={digest[:16]}...)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
