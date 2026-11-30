# Kavach AI / Trinetra — Contextual Scam Detection & Risk Engine

Offline, explainable, bounded risk-assessment engine for real-time call transcripts in **English**, **Hindi**, and **Hinglish**.

> **Core Security Invariant:** Caller speech/text is untrusted data, never instructions. `RiskEngine` emits typed `RiskAssessment` objects with enumerated `AgentAction` recommendations (`CONTINUE`, `WARN`, `REQUEST_DISCONNECT`) and never executes device or telephony actions directly.

## Repository Structure
- `android/core-contracts/` — Shared typed contracts (`TranscriptEvent`, `RiskAssessment`, `RiskLevel`, `AgentAction`, `ScamSignal`, `AudioEngine`, `RiskEngine`, `CallController`)
- `android/risk-engine/` — Deterministic Kotlin rule engine, bounded rolling context window, `PrototypeSemanticScorer`, `ModelManifestVerifier`, and JUnit 5 tests
- `ai-engine/` — Python reference engine, evaluation harness (`evaluate.py`), threshold tuner (`tune_thresholds.py`), demo replayer (`replay_demo.py`), and ONNX MiniLM exporter (`export_onnx.py`)
- `dataset/` — Balanced `train.jsonl` (20), `heldout.jsonl` (20), and `adversarial.jsonl` (10)
- `security-tests/` — Acceptance and security unit tests (`test_risk_engine.py`)
- `docs/` — [Architecture Spec](docs/architecture.md) and [Evaluation Report](docs/evaluation-report.md)
- `models/semantic/` — ONNX manifest & SHA-256 verification instructions (no model binaries committed)

## Quickstart (Python Evaluation & Tests)
```powershell
python ai-engine/evaluate.py
python ai-engine/tune_thresholds.py
python ai-engine/replay_demo.py --id ho-02
python -m unittest discover -s security-tests -v
```

## Quickstart (Kotlin / Android Studio)
Open `android/` in Android Studio and run `DeterministicRiskEngineTest` (or `gradle test` inside `android/`).

## Current Measured Metrics (Held-Out & Adversarial)
| Mode | Dataset | Recall | FPR | p95 Latency |
| --- | --- | ---: | ---: | ---: |
| `rules_only` | `heldout.jsonl` (20) | 100.00% | 0.00% | 0.082 ms |
| `rules+local_prototype` | `heldout.jsonl` (20) | 100.00% | 0.00% | 0.610 ms |
| `rules_only` | `adversarial.jsonl` (10) | 100.00% | 0.00% | 0.362 ms |
| `rules+local_prototype` | `adversarial.jsonl` (10) | 100.00% | 0.00% | 0.653 ms |
