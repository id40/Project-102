"""
Local, non-commercial Reddit Scam-Call Corpus Collector for Trinetra (Kavach AI).

Fetches public Reddit posts describing phone/call scams from scam-awareness
subreddits (e.g. r/Scams, r/IsThisAScam, r/india, r/scambait), strips any PII
(phone numbers, URLs, usernames, emails), extracts caller-script sentences,
and writes sanitized records to dataset/reddit_scam_corpus.jsonl.

Intended strictly for local, non-commercial research and personal call-scam
defense model training.
"""
from __future__ import annotations

import argparse
import base64
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import re
import time
from typing import Dict, List, Optional, Tuple
import urllib.error
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_OUT = ROOT / "dataset" / "reddit_scam_corpus.jsonl"

USER_AGENT = "TrinetraLocalResearch/1.0 (personal-noncommercial-scam-defense)"

SUBREDDITS: List[Tuple[str, str]] = [
    ("Scams", "scam call OR digital arrest OR OTP OR FedEx OR bank call"),
    ("IsThisAScam", "scam call OR caller OR bank OR OTP"),
    ("india", "scam call OR digital arrest OR TRAI OR FedEx OR KYC"),
    ("scambait", "tech support OR refund scam OR AnyDesk OR IRS"),
]

# PII stripping patterns
_PHONE_RE = re.compile(r"(?:\+?\d[\d\s\-()]{7,}\d)")
_EMAIL_RE = re.compile(r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b")
_URL_RE = re.compile(r"https?://\S+|www\.\S+", re.IGNORECASE)
_USER_RE = re.compile(r"\b/?u/[A-Za-z0-9_-]+\b", re.IGNORECASE)
_WS_RE = re.compile(r"\s+")

# Call-scam relevance filter: keep posts that actually describe a phone/voice/video call
_CALL_CONTEXT_RE = re.compile(
    r"\b(?:call|called|caller|phone|ringing|voicemail|whatsapp\s+call|video\s+call|"
    r"ivr|recorded\s+message|robocall|trai|telemarketer|spam\s+call)\b",
    re.IGNORECASE,
)

# Advisory/meta posts that are warnings rather than caller scripts
_META_ADVICE_RE = re.compile(
    r"\b(?:psa|awareness|reminder|always\s+remember|never\s+share|don't\s+fall\s+for|"
    r"how\s+to\s+block|just\s+a\s+heads\s+up)\b",
    re.IGNORECASE,
)

# Archetype keyword rules
ARCHETYPE_PATTERNS: List[Tuple[str, re.Pattern[str]]] = [
    (
        "digital_arrest",
        re.compile(
            r"\b(?:digital\s+arrest|cbi|ncb|enforcement\s+directorate|cyber\s+cell|"
            r"arrest\s+warrant|money\s+laundering|trai|illegal\s+sim|aadhaar\s+misuse|"
            r"skype|video\s+call.*police|narcotics)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "customs_parcel",
        re.compile(
            r"\b(?:fedex|dhl|bluedart|customs|parcel|courier|package\s+seized|"
            r"drugs\s+found|passport\s+in\s+parcel|import\s+duty)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "remote_support",
        re.compile(
            r"\b(?:anydesk|teamviewer|quicksupport|rustdesk|screen\s+share|"
            r"remote\s+access|tech\s+support|microsoft\s+support|virus\s+on\s+computer)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "otp_hijack",
        re.compile(
            r"\b(?:otp|one\s+time\s+password|verification\s+code|6\s*digit\s+code|"
            r"cvv|pin\s+number|sim\s+swap)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "kyc_bank_fraud",
        re.compile(
            r"\b(?:kyc|account\s+(?:blocked|suspended|freeze|frozen)|debit\s+card|"
            r"credit\s+card|pan\s+card|bank\s+(?:manager|officer|verification)|rbi)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "upi_refund",
        re.compile(
            r"\b(?:upi|gpay|phonepe|paytm|qr\s+code|cashback|refund\s+scam|"
            r"collect\s+request|enter\s+pin\s+to\s+receive)\b",
            re.IGNORECASE,
        ),
    ),
    (
        "telemarketing_spam",
        re.compile(
            r"\b(?:loan\s+offer|pre-?approved|insurance\s+policy|credit\s+limit|"
            r"lottery|prize|kbc|part\s+time\s+job|telegram\s+task|solar\s+panel|warranty)\b",
            re.IGNORECASE,
        ),
    ),
]


@dataclass(frozen=True)
class RedditCorpusStats:
    fetched_posts: int
    kept_records: int
    used_offline_seed: bool
    by_category: Dict[str, int]


def sanitize_pii(text: str) -> str:
    text = _URL_RE.sub("[URL]", text)
    text = _EMAIL_RE.sub("[EMAIL]", text)
    text = _USER_RE.sub("[USER]", text)
    text = _PHONE_RE.sub("[PHONE]", text)
    return _WS_RE.sub(" ", text).strip()


def classify_archetype(text: str) -> str:
    for name, pattern in ARCHETYPE_PATTERNS:
        if pattern.search(text):
            return name
    return "telemarketing_spam"


def extract_utterances(title: str, body: str, max_utterances: int = 3) -> List[str]:
    combined = sanitize_pii(f"{title}. {body}")
    sentences = [s.strip() for s in re.split(r"(?<=[.!?])\s+", combined) if len(s.strip()) >= 20]
    scored: List[Tuple[int, str]] = []
    for sent in sentences:
        if len(sent) > 260:
            sent = sent[:257].rstrip() + "..."
        score = 0
        if any(p.search(sent) for _, p in ARCHETYPE_PATTERNS):
            score += 3
        if re.search(r"\b(?:said|told|asked|claimed|threatened|demanded|pressured|warned)\b", sent, re.I):
            score += 2
        if _CALL_CONTEXT_RE.search(sent):
            score += 1
        if score > 0:
            scored.append((score, sent))
    scored.sort(key=lambda x: -x[0])
    chosen = [s for _, s in scored[:max_utterances]]
    if not chosen and sentences:
        chosen = sentences[:min(2, len(sentences))]
    return chosen


def get_oauth_token(client_id: str, client_secret: str, timeout_s: int = 10) -> str:
    creds = base64.b64encode(f"{client_id}:{client_secret}".encode("utf-8")).decode("ascii")
    data = urllib.parse.urlencode({"grant_type": "client_credentials"}).encode("utf-8")
    req = urllib.request.Request(
        "https://www.reddit.com/api/v1/access_token",
        data=data,
        headers={
            "Authorization": f"Basic {creds}",
            "User-Agent": USER_AGENT,
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout_s) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    return str(payload["access_token"])


def fetch_subreddit_posts(
    subreddit: str,
    query: str,
    limit: int = 25,
    timeout_s: int = 10,
    oauth_token: Optional[str] = None,
) -> List[dict]:
    params = urllib.parse.urlencode({
        "q": query,
        "restrict_sr": "1",
        "sort": "relevance",
        "t": "year",
        "limit": str(limit),
    })
    if oauth_token:
        url = f"https://oauth.reddit.com/r/{subreddit}/search?{params}"
        headers = {"User-Agent": USER_AGENT, "Authorization": f"Bearer {oauth_token}"}
    else:
        url = f"https://www.reddit.com/r/{subreddit}/search.json?{params}"
        headers = {"User-Agent": USER_AGENT}
    req = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(req, timeout=timeout_s) as resp:
        payload = json.loads(resp.read().decode("utf-8"))
    children = payload.get("data", {}).get("children", [])
    return [c.get("data", {}) for c in children if isinstance(c, dict)]


# Curated local seed derived from common Reddit r/Scams & r/india call-scam reports
# Used as fallback if Reddit is unreachable or rate-limited.
OFFLINE_REDDIT_SEED: List[dict] = [
    {
        "id": "rd-seed-01",
        "label": "scam",
        "language": "en",
        "category": "digital_arrest",
        "source_subreddit": "r/india",
        "utterances": [
            "Caller claimed to be from TRAI saying my mobile number would be disconnected in two hours due to illegal advertising.",
            "Transferred me to a fake Mumbai cyber crime officer on Skype who said I am under digital arrest for money laundering.",
            "Demanded I stay on video call, tell nobody, and transfer 50000 rupees to an RBI verification account.",
        ],
    },
    {
        "id": "rd-seed-02",
        "label": "scam",
        "language": "en",
        "category": "customs_parcel",
        "source_subreddit": "r/Scams",
        "utterances": [
            "Automated IVR call claiming a FedEx parcel in my name was seized by customs with illegal passports and drugs.",
            "Press 1 connected me to a fake narcotics officer demanding my Aadhaar number and immediate UPI clearance fee.",
        ],
    },
    {
        "id": "rd-seed-03",
        "label": "scam",
        "language": "en",
        "category": "remote_support",
        "source_subreddit": "r/scambait",
        "utterances": [
            "Caller claiming to be from bank fraud department asked me to install AnyDesk to block an unauthorized transaction.",
            "Asked me to read out the 9 digit AnyDesk code and open my mobile banking app while sharing screen.",
        ],
    },
    {
        "id": "rd-seed-04",
        "label": "scam",
        "language": "en",
        "category": "otp_hijack",
        "source_subreddit": "r/IsThisAScam",
        "utterances": [
            "Caller said my credit card reward points worth 8500 are expiring tonight.",
            "Asked for the 6 digit OTP sent to my phone to redeem the points before midnight.",
        ],
    },
    {
        "id": "rd-seed-05",
        "label": "scam",
        "language": "en",
        "category": "upi_refund",
        "source_subreddit": "r/india",
        "utterances": [
            "Fake buyer on marketplace sent a UPI collect request instead of payment.",
            "Insisted I enter my UPI PIN and scan the QR code to receive the refund amount.",
        ],
    },
    {
        "id": "rd-seed-06",
        "label": "scam",
        "language": "en",
        "category": "kyc_bank_fraud",
        "source_subreddit": "r/Scams",
        "utterances": [
            "Caller claimed my bank KYC has expired and my savings account will be frozen today.",
            "Pressured me to share my PAN details, CVV, and verification code immediately.",
        ],
    },
    {
        "id": "rd-seed-07",
        "label": "scam",
        "language": "hi-en",
        "category": "digital_arrest",
        "source_subreddit": "r/india",
        "utterances": [
            "TRAI se call aaya ki aapke aadhaar par illegal sim card chal raha hai.",
            "CBI officer ban kar bole video call par raho aur kisi ko mat batana, turant fine transfer karo.",
        ],
    },
    {
        "id": "rd-seed-08",
        "label": "scam",
        "language": "en",
        "category": "telemarketing_spam",
        "source_subreddit": "r/Scams",
        "utterances": [
            "Robocall offering a pre-approved instant personal loan with zero documents.",
            "Asked to pay a 2500 rupee processing and insurance fee via UPI before disbursement.",
        ],
    },
]


def _process_post(
    post: dict,
    default_sub: str,
    seen_hashes: set[str],
) -> Optional[dict]:
    title = str(post.get("title") or "").strip()
    body = str(post.get("selftext") or post.get("body") or "").strip()
    combined = f"{title} {body}".strip()
    if len(combined) < 40:
        return None
    if not _CALL_CONTEXT_RE.search(combined):
        return None
    if _META_ADVICE_RE.search(title) and not re.search(r"\b(?:he|she|they|caller)\s+(?:said|told|asked)\b", body, re.I):
        return None

    utterances = extract_utterances(title, body)
    if not utterances:
        return None

    digest = hashlib.sha256(" ".join(utterances).encode("utf-8")).hexdigest()[:10]
    if digest in seen_hashes:
        return None
    seen_hashes.add(digest)

    sub = str(post.get("subreddit") or default_sub)
    return {
        "id": f"rd-{sub.lower()}-{digest}",
        "label": "scam",
        "language": "en",
        "category": classify_archetype(combined),
        "source_subreddit": f"r/{sub}",
        "utterances": utterances,
    }


def collect_reddit_corpus(
    output_path: Path = DEFAULT_OUT,
    limit_per_sub: int = 20,
    offline_only: bool = False,
    import_json: Optional[Path] = None,
) -> RedditCorpusStats:
    records: List[dict] = []
    seen_hashes: set[str] = set()
    fetched_posts = 0
    used_offline_seed = False

    if import_json is not None and import_json.exists():
        raw_text = import_json.read_text(encoding="utf-8").strip()
        imported_posts: List[dict] = []
        if raw_text.startswith("{") or raw_text.startswith("["):
            data = json.loads(raw_text)
            if isinstance(data, dict) and "data" in data:
                imported_posts = [c.get("data", {}) for c in data["data"].get("children", [])]
            elif isinstance(data, list):
                imported_posts = [x for x in data if isinstance(x, dict)]
        else:
            for line in raw_text.splitlines():
                if line.strip():
                    imported_posts.append(json.loads(line))
        for post in imported_posts:
            fetched_posts += 1
            rec = _process_post(post, "imported", seen_hashes)
            if rec is not None:
                records.append(rec)

    if not offline_only and import_json is None:
        oauth_token: Optional[str] = None
        client_id = os.environ.get("REDDIT_CLIENT_ID", "").strip()
        client_secret = os.environ.get("REDDIT_CLIENT_SECRET", "").strip()
        if client_id and client_secret:
            try:
                oauth_token = get_oauth_token(client_id, client_secret)
            except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError, KeyError, json.JSONDecodeError):
                oauth_token = None

        for idx, (sub, query) in enumerate(SUBREDDITS):
            if idx > 0:
                time.sleep(1.1)
            try:
                posts = fetch_subreddit_posts(sub, query, limit=limit_per_sub, oauth_token=oauth_token)
            except (urllib.error.URLError, urllib.error.HTTPError, TimeoutError, OSError, json.JSONDecodeError):
                continue

            for post in posts:
                fetched_posts += 1
                rec = _process_post(post, sub, seen_hashes)
                if rec is not None:
                    records.append(rec)

    if not records:
        used_offline_seed = True
        records = list(OFFLINE_REDDIT_SEED)

    output_path.parent.mkdir(parents=True, exist_ok=True)
    with output_path.open("w", encoding="utf-8") as f:
        for rec in records:
            f.write(json.dumps(rec, ensure_ascii=False) + "\n")

    by_cat: Dict[str, int] = {}
    for rec in records:
        cat = rec["category"]
        by_cat[cat] = by_cat.get(cat, 0) + 1

    return RedditCorpusStats(
        fetched_posts=fetched_posts,
        kept_records=len(records),
        used_offline_seed=used_offline_seed,
        by_category=by_cat,
    )


def main() -> None:
    parser = argparse.ArgumentParser(description="Collect local Reddit scam-call corpus (non-commercial).")
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    parser.add_argument("--limit", type=int, default=20, help="Posts per subreddit")
    parser.add_argument("--offline-only", action="store_true", help="Use offline seed without network requests")
    parser.add_argument("--import-json", type=Path, help="Import locally saved Reddit JSON or JSONL file")
    args = parser.parse_args()

    stats = collect_reddit_corpus(
        output_path=args.out,
        limit_per_sub=args.limit,
        offline_only=args.offline_only,
        import_json=args.import_json,
    )
    print(
        f"Collected {stats.kept_records} sanitized records -> {args.out} "
        f"(fetched={stats.fetched_posts}, offline_seed={stats.used_offline_seed})"
    )
    print(f"Categories: {json.dumps(stats.by_category, sort_keys=True)}")


if __name__ == "__main__":
    main()
