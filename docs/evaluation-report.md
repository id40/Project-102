# Evaluation Report

| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| rules_only | `train.jsonl` | 1200 (600 / 600) | 94.67% | 0.00% | 0 | 0.056 |
| rules_only | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 0 | 0.056 |
| rules+local_prototype | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 40 | 20.385 |
| rules+trained_model | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 50 | 0.206 |
| rules_only | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 0 | 0.052 |
| rules+local_prototype | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 9 | 20.403 |
| rules+trained_model | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 15 | 0.219 |

Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.
