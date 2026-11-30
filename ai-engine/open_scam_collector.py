"""
Open-Source Scam & Spam Corpus Collector for Trinetra (Kavach AI).

Fetches balanced real-world spam/scam and benign text samples from open,
non-commercial Hugging Face datasets via datasets-server.huggingface.co:
  1. ucirvine/sms_spam (plain_text / train)
  2. Deysi/spam-detection-dataset (default / train)

Strips PII (phone numbers, emails, URLs), maps scam/spam entries to Trinetra
archetypes, and writes sanitized JSONL to dataset/open_scam_corpus.jsonl.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import time
from typing import Dict, List, Tuple
import urllib.error
import urllib.parse
import urllib.request

from reddit_scam_collector import classify_archetype, sanitize_pii

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_OUT = ROOT / "dataset" / "open_scam_corpus.jsonl"
HF_ROWS_URL = "https://datasets-server.huggingface.co/rows"
USER_AGENT = "TrinetraLocalResearch/1.0 (personal-noncommercial-scam-defense)"


def fetch_hf_rows(
    dataset: str,
    config: str,
    split: str,
    offset: int,
    length: int = 100,
    timeout_s: int = 15,
) -> List[dict]:
    params = urllib.parse.urlencode({
        "dataset": dataset,
        "config": config,
        "split": split,
        "offset": str(offset),
        "length": str(length),
    })
    req = urllib.request.Request(f"{HF_ROWS_URL}?{params}", headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=timeout_s) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    return [item.get("row", {}) for item in payload.get("rows", []) if isinstance(item, dict)]


def collect_open_corpus(
    output_path: Path = DEFAULT_OUT,
    pages_per_dataset: int = 4,
    page_size: int = 100,
) -> Tuple[int, Dict[str, int]]:
    records: List[dict] = []
    seen: set[str] = set()
    counts: Dict[str, int] = {"scam": 0, "benign": 0}

    sources = [
        ("ucirvine/sms_spam", "plain_text", "train", "sms", lambda lbl: lbl == 1),
        ("Deysi/spam-detection-dataset", "default", "train", "text", lambda lbl: str(lbl).lower() == "spam"),
    ]

    for ds, cfg, split, text_key, is_spam_fn in sources:
        for page in range(pages_per_dataset):
            if page > 0:
                time.sleep(0.25)
            try:
                rows = fetch_hf_rows(ds, cfg, split, offset=page * page_size, length=page_size)
            except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError, json.JSONDecodeError):
                break
            if not rows:
                break

            for row in rows:
                raw_text = str(row.get(text_key) or "").strip()
                if len(raw_text) < 15:
                    continue
                clean_text = sanitize_pii(raw_text)
                if len(clean_text) > 280:
                    clean_text = clean_text[:277].rstrip() + "..."
                digest = hashlib.sha256(clean_text.encode("utf-8")).hexdigest()[:10]
                if digest in seen:
                    continue
                seen.add(digest)

                is_scam = is_spam_fn(row.get("label"))
                label = "scam" if is_scam else "benign"
                category = classify_archetype(clean_text) if is_scam else "benign_open"
                counts[label] += 1

                records.append({
                    "id": f"hf-{ds.split('/')[-1]}-{digest}",
                    "label": label,
                    "language": "en",
                    "category": category,
                    "source_dataset": ds,
                    "utterances": [clean_text],
                })

    output_path.parent.mkdir(parents=True, exist_ok=True)
    with output_path.open("w", encoding="utf-8") as f:
        for rec in records:
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")

    return len(records), counts


def main() -> None:
    parser = argparse.ArgumentParser(description="Collect open Hugging Face scam/spam text corpus.")
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    parser.add_argument("--pages", type=int, default=4, help="Pages of 100 rows per dataset")
    args = parser.parse_args()

    total, counts = collect_open_corpus(output_path=args.out, pages_per_dataset=args.pages)
    print(f"Collected {total} sanitized records -> {args.out} | counts={counts}")


if __name__ == "__main__":
    main()
