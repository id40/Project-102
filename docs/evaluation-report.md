# Evaluation Report

| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| rules_only | `train.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 0 | 0.077 |
| rules_only | `heldout.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 0 | 0.071 |
| rules+local_prototype | `heldout.jsonl` | 20 (10 / 10) | 100.00% | 0.00% | 6 | 0.630 |

Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.
