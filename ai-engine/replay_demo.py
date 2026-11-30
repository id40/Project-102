"""
Replay a conversation from dataset/*.jsonl turn-by-turn and print bounded RiskAssessments.

Usage:
  python ai-engine/replay_demo.py --id ho-02
  python ai-engine/replay_demo.py --dataset dataset/adversarial.jsonl --id adv-04
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sys
import time

from risk_engine import DeterministicRiskEngine, TranscriptEvent
from semantic_scorer import LocalPrototypeSemanticScorer


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description="Replay a call transcript turn-by-turn.")
    parser.add_argument("--dataset", default=str(root / "dataset" / "heldout.jsonl"))
    parser.add_argument("--id", required=True, help="Conversation ID (e.g. ho-02, adv-04)")
    args = parser.parse_args()

    ds_path = Path(args.dataset)
    target = None
    with ds_path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            if rec["id"] == args.id:
                target = rec
                break

    if target is None:
        print(f"Conversation id '{args.id}' not found in {ds_path}")
        return 1

    scorer = LocalPrototypeSemanticScorer.from_jsonl(root / "dataset" / "train.jsonl")
    engine = DeterministicRiskEngine(semantic_scorer=scorer)

    print(f"Replaying [{target['id']}] label={target['label']} lang={target.get('language', 'en')} cat={target.get('category', '')}")
    print("-" * 72)
    for seq, utt in enumerate(target["utterances"], start=1):
        t0 = time.perf_counter()
        res = engine.assess(
            TranscriptEvent(
                session_id=target["id"],
                sequence_id=seq,
                text=utt,
                language=target.get("language", "en"),
                elapsed_realtime_ms=seq * 2000,
            )
        )
        dt_ms = (time.perf_counter() - t0) * 1000.0
        signals = [s.value for s in sorted(res.signals, key=lambda x: x.value)]
        print(f"Turn {seq}: \"{utt}\"")
        print(
            f"  -> score={res.score:3d} | level={res.level.value:7s} | action={res.recommended_action.value:18s} | "
            f"semantic={res.semantic_corroboration} | signals={signals} | {dt_ms:.3f}ms"
        )
    return 0


if __name__ == "__main__":
    sys.exit(main())
