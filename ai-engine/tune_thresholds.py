from __future__ import annotations

import json
from pathlib import Path
import sys
from typing import List, Tuple

from risk_engine import normalize_text
from semantic_scorer import LocalPrototypeSemanticScorer


def load_joined(path: Path) -> List[Tuple[str, str]]:
    items: List[Tuple[str, str]] = []
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            items.append((rec["label"], normalize_text(" ".join(rec.get("utterances", [])))))
    return items


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    train_path = root / "dataset" / "train.jsonl"
    heldout_items = load_joined(root / "dataset" / "heldout.jsonl")
    adv_items = load_joined(root / "dataset" / "adversarial.jsonl")

    best: Tuple[float, float, float, float] | None = None
    for min_sim in (0.18, 0.22, 0.26, 0.30):
        for min_margin in (0.02, 0.05, 0.08, 0.12):
            scorer = LocalPrototypeSemanticScorer.from_jsonl(
                train_path, min_scam_sim=min_sim, min_margin=min_margin
            )
            scam_hits = benign_fp = total_scam = total_benign = 0
            for label, text in heldout_items + adv_items:
                corr, _ = scorer.evaluate(text)
                if label == "scam":
                    total_scam += 1
                    if corr:
                        scam_hits += 1
                else:
                    total_benign += 1
                    if corr:
                        benign_fp += 1
            recall = scam_hits / total_scam if total_scam else 0.0
            fpr = benign_fp / total_benign if total_benign else 0.0
            score = recall - 2.0 * fpr
            if best is None or score > best[0]:
                best = (score, min_sim, min_margin, recall, fpr)  # type: ignore[assignment]

    assert best is not None
    _, b_sim, b_margin, b_rec, b_fpr = best  # type: ignore[misc]
    print(
        f"Best prototype thresholds on heldout+adversarial: "
        f"min_scam_sim={b_sim:.2f}, min_margin={b_margin:.2f} | "
        f"semantic_corroboration_rate={b_rec:.2%}, semantic_fp={b_fpr:.2%}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
