# Evaluation Report

| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| rules_only | `train.jsonl` | 240 (120 / 120) | 93.33% | 0.00% | 0 | 0.057 |
| rules_only | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 0 | 0.063 |
| rules+local_prototype | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 30 | 6.029 |
| rules+trained_model | `heldout.jsonl` | 100 (50 / 50) | 100.00% | 0.00% | 50 | 0.219 |
| rules_only | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 0 | 0.061 |
| rules+local_prototype | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 9 | 6.780 |
| rules+trained_model | `adversarial.jsonl` | 30 (15 / 15) | 100.00% | 0.00% | 15 | 0.266 |

Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.
