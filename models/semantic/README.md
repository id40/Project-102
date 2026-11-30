# Semantic Model Artifacts (`models/semantic/`)

Per team integration rules, **never commit model binaries** (`.onnx`, `.bin`, `.safetensors`, `.pt`) to git.
Only commit `manifest.json` (model ID, pooling/normalization config, and SHA-256 digest).

## Pinned Model
- **Model**: `sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2`
- **Pooling**: Mean pooling over non-padding tokens (`attention_mask == 1`) + L2 normalization
- **Max sequence length**: `128`

## Export & Verify
```powershell
pip install sentence-transformers optimum[onnxruntime] onnxruntime
python ai-engine/export_onnx.py
```
