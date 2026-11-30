from __future__ import annotations

import json
from pathlib import Path
import sys
import time
from typing import Dict, List, Optional

from risk_engine import DeterministicRiskEngine, RiskLevel, SemanticScorer, TranscriptEvent
from semantic_scorer import LocalPrototypeSemanticScorer, TrainedJsonSemanticScorer


def evaluate_dataset(
    jsonl_path: Path,
    semantic_scorer: Optional[SemanticScorer] = None,
) -> Dict[str, object]:
    engine = DeterministicRiskEngine(semantic_scorer=semantic_scorer)
    records: List[dict] = []
    with jsonl_path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line:
                records.append(json.loads(line))

    tp = fp = tn = fn = 0
    corroborated_scams = 0
    latencies_ms: List[float] = []
    misses: List[dict] = []

    for rec in records:
        session_id = rec["id"]
        label = rec["label"]
        lang = rec.get("language", "en")
        engine.reset(session_id)

        final_assessment = None
        for idx, utt in enumerate(rec["utterances"], start=1):
            t0 = time.perf_counter()
            final_assessment = engine.assess(
                TranscriptEvent(
                    session_id=session_id,
                    sequence_id=idx,
                    text=utt,
                    language=lang,
                    elapsed_realtime_ms=idx * 2000,
                )
            )
            latencies_ms.append((time.perf_counter() - t0) * 1000.0)

        predicted_scam = final_assessment is not None and final_assessment.level in (
            RiskLevel.MEDIUM,
            RiskLevel.HIGH,
        )
        if final_assessment is not None and final_assessment.semantic_corroboration and label == "scam":
            corroborated_scams += 1

        if label == "scam":
            if predicted_scam:
                tp += 1
            else:
                fn += 1
                misses.append({"id": session_id, "label": label, "assessment": final_assessment})
        else:
            if predicted_scam:
                fp += 1
                misses.append({"id": session_id, "label": label, "assessment": final_assessment})
            else:
                tn += 1

    total_scam = tp + fn
    total_benign = tn + fp
    recall = (tp / total_scam) if total_scam else 0.0
    fpr = (fp / total_benign) if total_benign else 0.0
    latencies_sorted = sorted(latencies_ms)
    p95_idx = min(len(latencies_sorted) - 1, int(0.95 * len(latencies_sorted))) if latencies_sorted else 0

    return {
        "dataset": str(jsonl_path.name),
        "samples": len(records),
        "scam_samples": total_scam,
        "benign_samples": total_benign,
        "tp": tp,
        "fp": fp,
        "tn": tn,
        "fn": fn,
        "corroborated_scams": corroborated_scams,
        "recall": round(recall, 4),
        "fpr": round(fpr, 4),
        "p95_latency_ms": round(latencies_sorted[p95_idx], 4) if latencies_sorted else 0.0,
        "max_latency_ms": round(max(latencies_sorted), 4) if latencies_sorted else 0.0,
        "misses": misses,
    }


def write_report(root: Path, reports: List[tuple[str, Dict[str, object]]]) -> None:
    lines = [
        "# Evaluation Report",
        "",
        "| Mode | Dataset | Samples (Scam / Benign) | Recall | FPR | Semantic Corroborations | p95 Latency (ms) |",
        "| --- | --- | --- | ---: | ---: | ---: | ---: |",
    ]
    for mode, rep in reports:
        lines.append(
            f"| {mode} | `{rep['dataset']}` | {rep['samples']} ({rep['scam_samples']} / {rep['benign_samples']}) | "
            f"{rep['recall']:.2%} | {rep['fpr']:.2%} | {rep['corroborated_scams']} | {rep['p95_latency_ms']:.3f} |"
        )
    lines.append("")
    lines.append("Targets: Recall > 90%, FPR < 10%, Latency < 5000 ms.")
    (root / "docs" / "evaluation-report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    train_path = root / "dataset" / "train.jsonl"
    heldout_path = root / "dataset" / "heldout.jsonl"
    adversarial_path = root / "dataset" / "adversarial.jsonl"

    proto_scorer = LocalPrototypeSemanticScorer.from_jsonl(train_path)
    trained_scorer = TrainedJsonSemanticScorer(root / "models" / "semantic")

    runs = [
        ("rules_only", train_path, None),
        ("rules_only", heldout_path, None),
        ("rules+local_prototype", heldout_path, proto_scorer),
        ("rules+trained_model", heldout_path, trained_scorer),
        ("rules_only", adversarial_path, None),
        ("rules+local_prototype", adversarial_path, proto_scorer),
        ("rules+trained_model", adversarial_path, trained_scorer),
    ]

    reports: List[tuple[str, Dict[str, object]]] = []
    for mode, path, scorer in runs:
        report = evaluate_dataset(path, semantic_scorer=scorer)
        reports.append((mode, report))
        print(
            f"[{mode} | {report['dataset']}] samples={report['samples']} "
            f"(scam={report['scam_samples']}, benign={report['benign_samples']}) | "
            f"recall={report['recall']:.2%} | fpr={report['fpr']:.2%} | "
            f"corroborated={report['corroborated_scams']} | p95_latency={report['p95_latency_ms']:.3f}ms"
        )
        if report["misses"]:
            print("  Misses:", report["misses"])

    write_report(root, reports)
    return 0


if __name__ == "__main__":
    sys.exit(main())
