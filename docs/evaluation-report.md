# Evaluation Report

| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| rules_only | `train.jsonl` | 1295 (695 / 600) | 93.38% | 0.00% | 0 | 0.089 |
| rules_only | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 0 | 0.076 |
| rules+local_prototype | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 45 | 35.739 |
| rules+trained_model | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 50 | 0.702 |
| rules_only | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 0 | 0.066 |
| rules+local_prototype | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 9 | 35.916 |
| rules+trained_model | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 15 | 0.580 |

Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.
