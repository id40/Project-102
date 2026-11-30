"""
Export sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2 to ONNX,
verify mean-pooling + L2-normalization parity against PyTorch, and write
models/semantic/manifest.json with the SHA-256 digest.

Usage:
  pip install sentence-transformers optimum[onnxruntime] onnxruntime
  python ai-engine/export_onnx.py
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import sys

MODEL_ID = "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    try:
        import numpy as np  # type: ignore
        import onnxruntime as ort  # type: ignore
        from optimum.onnxruntime import ORTModelForFeatureExtraction  # type: ignore
        from sentence_transformers import SentenceTransformer  # type: ignore
        from transformers import AutoTokenizer  # type: ignore
    except ImportError as exc:
        print(f"Missing export dependencies: {exc}")
        print("Install with: pip install sentence-transformers optimum[onnxruntime] onnxruntime")
        return 1

    root = Path(__file__).resolve().parent.parent
    out_dir = root / "models" / "semantic"
    out_dir.mkdir(parents=True, exist_ok=True)

    print(f"Exporting {MODEL_ID} to {out_dir} ...")
    tokenizer = AutoTokenizer.from_pretrained(MODEL_ID)
    tokenizer.save_pretrained(str(out_dir))

    ort_model = ORTModelForFeatureExtraction.from_pretrained(MODEL_ID, export=True)
    ort_model.save_pretrained(str(out_dir))

    onnx_file = out_dir / "model.onnx"
    digest = sha256_file(onnx_file)

    # Verify pooling + normalization parity against SentenceTransformer
    st_model = SentenceTransformer(MODEL_ID)
    probe = ["Tell me your 6 digit OTP right now", "Never share your OTP with anyone"]
    st_emb = st_model.encode(probe, normalize_embeddings=True)

    session = ort.InferenceSession(str(onnx_file), providers=["CPUExecutionProvider"])
    enc = tokenizer(probe, padding=True, truncation=True, max_length=128, return_tensors="np")
    ort_out = session.run(None, {"input_ids": enc["input_ids"], "attention_mask": enc["attention_mask"]})[0]
    mask = np.expand_dims(enc["attention_mask"], -1)
    pooled = (ort_out * mask).sum(axis=1) / np.clip(mask.sum(axis=1), 1e-9, None)
    ort_emb = pooled / np.linalg.norm(pooled, axis=1, keepdims=True)

    max_diff = float(np.max(np.abs(st_emb - ort_emb)))
    print(f"Max embedding parity diff (PyTorch vs ONNX): {max_diff:.6f}")

    manifest = {
        "model_id": MODEL_ID,
        "onnx_file": "model.onnx",
        "sha256": digest,
        "max_length": 128,
        "pooling": "mean",
        "normalized": True,
        "parity_max_diff": round(max_diff, 6),
    }
    (out_dir / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Wrote {out_dir / 'manifest.json'} (sha256={digest[:16]}...)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
