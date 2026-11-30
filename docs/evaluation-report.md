# Evaluation Report

| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| rules_only | `train.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 0 | 0.093 |
| rules_only | `heldout.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 0 | 0.082 |
| rules+local_prototype | `heldout.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 6 | 0.610 |
| rules_only | `adversarial.jsonl` | 10 (5 / 5) | 100.00% | 0.00% | 0 | 0.362 |
| rules+local_prototype | `adversarial.jsonl` | 10 (5 / 5) | 100.00% | 0.00% | 3 | 0.653 |

Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.
