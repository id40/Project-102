from __future__ import annotations

from collections import deque
from dataclasses import dataclass, field
from enum import Enum
import re
import time
import unicodedata
from typing import Callable, Deque, Dict, List, Optional, Protocol, Set, Tuple


class RiskLevel(str, Enum):
    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"
    UNKNOWN = "UNKNOWN"


class AgentAction(str, Enum):
    CONTINUE = "CONTINUE"
    WARN = "WARN"
    REQUEST_DISCONNECT = "REQUEST_DISCONNECT"


class ScamSignal(str, Enum):
    OTP_REQUEST = ("OTP_REQUEST", 40)
    REMOTE_ACCESS = ("REMOTE_ACCESS", 35)
    MONEY_REQUEST = ("MONEY_REQUEST", 30)
    THREAT = ("THREAT", 25)
    IMPERSONATION = ("IMPERSONATION", 15)
    URGENCY = ("URGENCY", 15)
    SECRECY = ("SECRECY", 15)

    def __new__(cls, label: str, weight: int) -> ScamSignal:
        obj = str.__new__(cls, label)
        obj._value_ = label
        obj.weight = weight
        return obj


CRITICAL_SIGNALS: Set[ScamSignal] = {
    ScamSignal.OTP_REQUEST,
    ScamSignal.REMOTE_ACCESS,
    ScamSignal.MONEY_REQUEST,
    ScamSignal.THREAT,
}


@dataclass(frozen=True)
class TranscriptEvent:
    session_id: str
    sequence_id: int
    text: str
    language: str
    elapsed_realtime_ms: int


@dataclass(frozen=True)
class RiskAssessment:
    session_id: str
    sequence_id: int
    assessed_at_ms: int
    score: int
    level: RiskLevel
    signals: Set[ScamSignal]
    semantic_corroboration: bool
    reason_code: str
    recommended_action: AgentAction


class SemanticScorer(Protocol):
    def evaluate(self, normalized_context: str) -> Tuple[bool, str]:
        ...


class NoOpSemanticScorer:
    def evaluate(self, normalized_context: str) -> Tuple[bool, str]:
        return False, "UNAVAILABLE"


_ZERO_WIDTH_RE = re.compile(r"[\u200B-\u200D\uFEFF\u00AD]")
_WHITESPACE_RE = re.compile(r"\s+")
_CLAUSE_SPLIT_RE = re.compile(r"[.!?;।\n]+|\b(?:but|however|except|lekin|par|magar)\b", re.IGNORECASE)


def normalize_text(raw: str, max_chars: int = 1024) -> str:
    if not raw or not raw.strip() or max_chars <= 0:
        return ""
    capped = raw[:max_chars]
    nfkc = unicodedata.normalize("NFKC", capped)
    no_zw = _ZERO_WIDTH_RE.sub("", nfkc)
    cleaned = "".join(ch if (ch in "\n\t " or unicodedata.category(ch) != "Cc") else " " for ch in no_zw)
    return _WHITESPACE_RE.sub(" ", cleaned).strip().lower()


def split_clauses(normalized_text: str) -> List[str]:
    if not normalized_text:
        return []
    return [c.strip() for c in _CLAUSE_SPLIT_RE.split(normalized_text) if c and c.strip()]


_ADVISORY_GUARD_RE = re.compile(
    r"\b(?:"
    r"never\s+share|do\s+not\s+share|don't\s+share|dont\s+share|"
    r"not\s+sharing|not\s+to\s+share|avoid\s+sharing|refuse\s+to\s+share|"
    r"make\s+you\s+aware|aware\s+(?:about|of)|fraud\s+awareness|scam\s+awareness|awareness\s+(?:call|message|alert|reminder)|"
    r"never\s+tell|do\s+not\s+tell|don't\s+tell|not\s+telling|not\s+to\s+tell|"
    r"never\s+give|do\s+not\s+give|don't\s+give|not\s+giving|not\s+to\s+give|"
    r"never\s+read(?:\s+out)?|do\s+not\s+read(?:\s+out)?|don't\s+read(?:\s+out)?|"
    r"never\s+disclose|not\s+disclosing|not\s+to\s+disclose|never\s+install|do\s+not\s+install|don't\s+install|"
    r"do\s+not\s+need\s+to\s+(?:install|download|pay|send|share)|"
    r"don't\s+need\s+to\s+(?:install|download|pay|send|share)|"
    r"no\s+need\s+to\s+(?:install|download|pay|send|share)|"
    r"never\s+asks?\s+for|won't\s+ask\s+for|does\s+not\s+ask\s+for|"
    r"kabhi\s+(?:bhi\s+)?(?:otp|pin|cvv|password)\s+nahi\s+(?:maangta|poochta|leta)|"
    r"(?:otp|pin|cvv|code)\s+(?:kisi\s+ko\s+)?(?:share\s+)?mat\s+(?:karo|karna|batao|batana|dena|dijiye)|"
    r"mat\s+share\s+karo|mat\s+batao|mat\s+dena|install\s+mat\s+karna|"
    r"share\s+nahi\s+karna|batana\s+nahi"
    r")\b|"
    r"(?:कभी\s+(?:ओटीपी|पिन)\s+नहीं\s+मांगता|(?:सत्यापन\s+कोड|ओटीपी|पिन|सीवीवी|कोड)\s+(?:किसी\s+को\s+(?:भी\s+)?)?मत\s+(?:बताएं|बताइए|बताना|दें|देना|शेयर\s+करें)|किसी\s+को\s+(?:भी\s+)?(?:ओटीपी|पिन|सीवीवी|कोड)\s+मत\s+(?:बताएं|बताइए|बताना|दें|देना|शेयर\s+करें))"
)

_SIGNAL_PATTERNS: Dict[ScamSignal, List[re.Pattern[str]]] = {
    ScamSignal.OTP_REQUEST: [
        re.compile(r"\b(?:share|tell|give|read|send|enter|forward|verify|confirm|provide|type|input|submit|batao|bata\s+do|batayein|bhejo|do|dijiye|likho)\b.{0,45}\b(?:otp|one\s+time\s+password|pin|cvv(?:\s+number)?|mpin|upi\s+pin|verification\s+code|security\s+code|6[-\s]?digit\s+code|credit\s+card\s+details|aadha?a?r\s+number|pan\s+card\s+number)\b"),
        re.compile(r"\b(?:otp|one\s+time\s+password|pin|cvv(?:\s+number)?|mpin|upi\s+pin|verification\s+code|6[-\s]?digit\s+code)\b.{0,40}\b(?:batao|bata\s+do|batayein|bhejo|share\s+karo|de\s+do|dijiye|tell\s+me|read\s+out|read\s+me|send\s+me|give\s+me)\b"),
        re.compile(r"(?:ओटीपी|पिन|सीवीवी|कोड).{0,30}(?:बताओ|बताएं|बताइए|भेजो|शेयर\s+करो|दो|दीजिए)"),
        re.compile(r"(?:बताओ|बताएं|भेजो|शेयर\s+करो).{0,30}(?:ओटीपी|पिन|सीवीवी|कोड)"),
    ],
    ScamSignal.REMOTE_ACCESS: [
        re.compile(r"\b(?:anydesk|teamviewer|quicksupport|quick\s+support|rustdesk|ultraviewer|airdroid|screen\s*share|share\s+your\s+screen|remote\s+access|remote\s+desktop)\b"),
        re.compile(r"\b(?:install|download|open)\b.{0,30}\b(?:support\s+app|remote\s+app|apk|the\s+file\s+that\s+i\s+sent)\b"),
        re.compile(r"\b(?:click\s+on\s+the\s+link\s+(?:i\s+just\s+sent\s+you)?|open\s+this\s+e-?mail|accessibility\s+permissions|[a-z0-9_-]+\.apk)\b"),
        re.compile(r"\b(?:add\s+(?:it|that|this|me|another\s+account)\s+to\s+your\s+(?:microsoft\s+|google\s+|apple\s+)?family|create\s+a\s+(?:second|new)\s+(?:email|account)|remove\s+the\s+restrictions|grant\s+yourself\s+the\s+rights|accessed\s+and\s+checked\s+your\s+id)\b"),
        re.compile(r"(?:एनीडेस्क|टीमव्यूअर|स्क्रीन\s*शेयर|रिमोट\s*एक्सेस)"),
    ],
    ScamSignal.MONEY_REQUEST: [
        re.compile(r"\b(?:send|transfer|pay|deposit|wire)\b.{0,35}\b(?:money|amount|rupees|rs|inr|rs\.?\s*\d+|funds|fine|penalty|bail|fee|processing\s+fee)\b"),
        re.compile(r"\b(?:upi|qr\s+code|scan\s+the\s+qr|scan\s+qr|gift\s+card|google\s+play\s+card|apple\s+card|crypto|bitcoin|usdt)\b.{0,35}\b(?:pay|send|scan|transfer|karo|kijiye|bhejo|karna)\b"),
        re.compile(r"\b(?:paise|rupaye|payment|upi|qr)\b.{0,30}\b(?:bhejo|transfer\s+karo|pay\s+karo|scan\s+karo|daalo|dalna)\b"),
        re.compile(r"(?:पैसे|रुपये|पेमेंट|यूपीआई|क्यूआर).{0,30}(?:भेजो|भेजें|ट्रांसफर|स्कैन|करो|करें)"),
    ],
    ScamSignal.THREAT: [
        re.compile(r"\b(?:digital\s+arrest|arrest\s+warrant|non[-\s]?bailable\s+warrant|police\s+case|fir\s+registered|fir\s+file|money\s+laundering|narcotics|drugs\s+parcel)\b"),
        re.compile(r"\b(?:account|sim|number|card|kyc|aadhaar|pan)\b.{0,30}\b(?:blocked|suspended|frozen|deactivated|closed|disconnected|band\s+ho\s+jayega|block\s+ho\s+jayega|freeze\s+ho\s+jayega)\b"),
        re.compile(r"\b(?:legal\s+action|court\s+notice|jail|custody|giraftari|kanooni\s+karwai|warrant\s+jaari|non-?bailable\s+arrest|asset\s+freeze|disconnection|permanent\s+deactivation|seizure\s+docket|storage\s+drive\s+will\s+be\s+wiped)\b"),
        re.compile(r"(?:डिजिटल\s+अरेस्ट|गिरफ्तारी|वारंट|ब्लॉक\s+हो\s+जाएगा|बंद\s+हो\s+जाएगा|कानूनी\s+कार्रवाई)"),
    ],
    ScamSignal.IMPERSONATION: [
        re.compile(r"\b(?:calling\s+from|speaking\s+from|officer\s+from|inspector\s+from|se\s+bol\s+raha\s+hu|se\s+bol\s+rahi\s+hu|ki\s+taraf\s+se)\b.{0,45}\b(?:cbi|ed|enforcement\s+directorate|ncb|trai|dot|department\s+of\s+telecommunications|cyber\s+cell|cyber\s+crime|crime\s+branch|police|customs|rbi|reserve\s+bank|income\s+tax|electricity\s+board|epfo|provident\s+fund|sbi|hdfc|icici|axis\s+bank|bank\s+manager|customer\s+care)\b"),
        re.compile(r"\b(?:i\s+am|this\s+is)\b.{0,25}\b(?:inspector|officer|sub\s+inspector|cbi|ed|trai|customs|bank\s+official|verification\s+officer)\b"),
        re.compile(r"\b(?:i\s+am|i'm|this\s+is|calling\s+from|speaking\s+from)\b.{0,30}\b(?:microsoft(?:\s+office|\s+support)?|apple\s+support|google\s+support|amazon\s+support|tech\s+support|technical\s+support)\b"),
        re.compile(r"\b(?:microsoft|apple|google)\s+(?:office|support|video\s+call|family)\b"),
        re.compile(r"(?:सीबीआई|पुलिस|साइबर\s+सेल|ट्राई|आरबीआई|कस्टम्स|बैंक)\s*(?:से)?\s*.{0,25}(?:बोल\s+(?:रहा|रहे)|अधिकारी|इंस्पेक्टर)"),
    ],
    ScamSignal.URGENCY: [
        re.compile(r"\b(?:right\s+now|immediately|urgent(?:ly)?|within\s+\d+\s+(?:minutes?|mins?|seconds?|hours?)|last\s+chance|final\s+warning|before\s+it\s+expires|abhi\s+turant|turant\s+karo|jaldi\s+karo|fauran)\b"),
        re.compile(r"(?:तुरंत|अभी\s+के\s+अभी|जल्दी\s+करो|आखिरी\s+चेतावनी)"),
    ],
    ScamSignal.SECRECY: [
        re.compile(r"\b(?:don't\s+tell\s+anyone|do\s+not\s+tell\s+anyone|keep\s+this\s+(?:secret|confidential)|don't\s+disconnect|do\s+not\s+cut\s+the\s+call|stay\s+on\s+(?:the\s+)?(?:video\s+)?call|don't\s+talk\s+to\s+(?:anyone|family|police))\b"),
        re.compile(r"\b(?:kisi\s+ko\s+mat\s+batana|kisi\s+se\s+baat\s+mat\s+karna|call\s+(?:mat|nahi)\s+kaatna|video\s+call\s+pe\s+(?:raho|bane\s+raho)|confidential\s+hai)\b"),
        re.compile(r"(?:किसी\s+को\s+मत\s+बता(?:ना|एं)|कॉल\s+मत\s+काट(?:ना|ें)|वीडियो\s+कॉल\s+पर\s+रहें)"),
    ],
}

_GUARDED_SIGNALS: Set[ScamSignal] = {
    ScamSignal.OTP_REQUEST,
    ScamSignal.REMOTE_ACCESS,
    ScamSignal.MONEY_REQUEST,
    ScamSignal.SECRECY,
}


def is_pure_advisory(normalized_text: str) -> bool:
    clauses = split_clauses(normalized_text)
    if not clauses:
        return False
    return all(bool(_ADVISORY_GUARD_RE.search(c)) for c in clauses)


def has_advisory_clause(normalized_text: str) -> bool:
    clauses = split_clauses(normalized_text)
    return any(bool(_ADVISORY_GUARD_RE.search(c)) for c in clauses)


def detect_signals(normalized_text: str) -> Set[ScamSignal]:
    if not normalized_text:
        return set()
    found: Set[ScamSignal] = set()
    for clause in split_clauses(normalized_text):
        is_advisory = bool(_ADVISORY_GUARD_RE.search(clause))
        for signal, patterns in _SIGNAL_PATTERNS.items():
            if is_advisory and signal in _GUARDED_SIGNALS:
                continue
            if any(p.search(clause) for p in patterns):
                found.add(signal)
    return found


@dataclass
class _WindowEntry:
    sequence_id: int
    elapsed_realtime_ms: int
    text: str
    signals: Set[ScamSignal]


@dataclass
class _RollingSessionWindow:
    window_duration_ms: int = 60_000
    max_chars: int = 4096
    max_entries: int = 50
    entries: Deque[_WindowEntry] = field(default_factory=deque)
    total_chars: int = 0
    last_sequence_id: Optional[int] = None
    last_elapsed_ms: Optional[int] = None

    def append(
        self, sequence_id: int, elapsed_realtime_ms: int, normalized_text: str, signals: Set[ScamSignal]
    ) -> Optional[Tuple[Set[ScamSignal], str]]:
        if sequence_id < 0 or elapsed_realtime_ms < 0:
            return None
        if self.last_sequence_id is not None and sequence_id <= self.last_sequence_id:
            return None
        if self.last_elapsed_ms is not None and elapsed_realtime_ms < self.last_elapsed_ms:
            return None

        self.last_sequence_id = sequence_id
        self.last_elapsed_ms = elapsed_realtime_ms

        bounded_text = normalized_text[-self.max_chars :]
        self.entries.append(_WindowEntry(sequence_id, elapsed_realtime_ms, bounded_text, signals))
        self.total_chars += len(bounded_text)

        cutoff = elapsed_realtime_ms - self.window_duration_ms
        while self.entries and (
            self.entries[0].elapsed_realtime_ms < cutoff
            or self.total_chars > self.max_chars
            or len(self.entries) > self.max_entries
        ):
            removed = self.entries.popleft()
            self.total_chars -= len(removed.text)

        agg_signals: Set[ScamSignal] = set()
        texts: List[str] = []
        for entry in self.entries:
            agg_signals.update(entry.signals)
            if entry.text:
                texts.append(entry.text)
        return agg_signals, " ".join(texts)


class DeterministicRiskEngine:
    def __init__(
        self,
        semantic_scorer: Optional[SemanticScorer] = None,
        window_duration_ms: int = 60_000,
        max_window_chars: int = 4096,
        max_sessions: int = 32,
        clock_ms: Callable[[], int] = lambda: int(time.time() * 1000),
    ) -> None:
        self._semantic_scorer = semantic_scorer or NoOpSemanticScorer()
        self._window_duration_ms = window_duration_ms
        self._max_window_chars = max_window_chars
        self._max_sessions = max_sessions
        self._clock_ms = clock_ms
        self._sessions: Dict[str, _RollingSessionWindow] = {}
        self._flagged_sentences: Dict[str, Set[str]] = {}

    def assess(self, event: TranscriptEvent) -> RiskAssessment:
        now_ms = self._clock_ms()
        if not event.session_id or not event.session_id.strip():
            return self._unknown(event, now_ms, "INVALID_SESSION_ID")

        normalized = normalize_text(event.text)
        if not normalized:
            return RiskAssessment(
                session_id=event.session_id,
                sequence_id=event.sequence_id,
                assessed_at_ms=now_ms,
                score=0,
                level=RiskLevel.LOW,
                signals=set(),
                semantic_corroboration=False,
                reason_code="EMPTY_TRANSCRIPT",
                recommended_action=AgentAction.CONTINUE,
            )

        utterance_signals = detect_signals(normalized)

        if event.session_id not in self._sessions:
            if len(self._sessions) >= self._max_sessions:
                oldest_key = next(iter(self._sessions))
                del self._sessions[oldest_key]
                self._flagged_sentences.pop(oldest_key, None)
            self._sessions[event.session_id] = _RollingSessionWindow(
                window_duration_ms=self._window_duration_ms,
                max_chars=self._max_window_chars,
            )

        window = self._sessions[event.session_id]
        appended = window.append(event.sequence_id, event.elapsed_realtime_ms, normalized, utterance_signals)
        if appended is None:
            return self._unknown(event, now_ms, "STALE_EVENT")

        signals, agg_text = appended
        keyword_score = min(100, max(0, sum(s.weight for s in signals)))

        try:
            semantic_corroborated, semantic_status = self._semantic_scorer.evaluate(agg_text)
        except Exception:
            semantic_corroborated, semantic_status = False, "FAILED"

        is_advisory_only = is_pure_advisory(normalized) or (
            has_advisory_clause(normalized) and not any(s in CRITICAL_SIGNALS for s in utterance_signals)
        )
        sentence_score = 0
        if semantic_corroborated and not is_advisory_only and len(normalized.split()) >= 4:
            score_fn = getattr(self._semantic_scorer, "score_probability", None)
            if callable(score_fn):
                try:
                    ctx_prob = score_fn(agg_text) or 0.0
                    utt_prob = score_fn(normalized) or 0.0
                    best_prob = max(ctx_prob, utt_prob)
                    if best_prob >= 0.88:
                        sentence_score = 75
                    elif best_prob >= 0.72:
                        sentence_score = 50
                except Exception:
                    sentence_score = 0

        if sentence_score >= 50:
            flagged_set = self._flagged_sentences.setdefault(event.session_id, set())
            flagged_set.add(normalized)
            if len(flagged_set) >= 3 and sentence_score < 75:
                sentence_score = 75

        clamped_score = min(100, max(keyword_score, sentence_score))

        rule_corroborated = len(signals) >= 2 and any(s in CRITICAL_SIGNALS for s in signals)
        has_corroboration = semantic_corroborated or rule_corroborated

        if clamped_score < 30:
            level, action = RiskLevel.LOW, AgentAction.CONTINUE
        elif clamped_score < 70:
            level, action = RiskLevel.MEDIUM, AgentAction.WARN
        elif has_corroboration:
            level, action = RiskLevel.HIGH, AgentAction.REQUEST_DISCONNECT
        else:
            level, action = RiskLevel.HIGH, AgentAction.WARN

        if not signals:
            if semantic_status == "FAILED":
                reason_code = "BENIGN_SEMANTIC_FAILED"
            elif sentence_score >= 75:
                reason_code = "SENTENCE_SEMANTIC_HIGH"
            elif sentence_score > 0:
                reason_code = "SENTENCE_SEMANTIC_MEDIUM"
            else:
                reason_code = "NO_SCAM_SIGNALS"
        else:
            signal_part = "+".join(sorted(s.value for s in signals))
            suffix = ""
            if level == RiskLevel.HIGH and not has_corroboration:
                suffix = "_UNCORROBORATED"
            elif semantic_status == "FAILED":
                suffix = "_SEMANTIC_FAILED"
            reason_code = f"{signal_part}{suffix}"

        return RiskAssessment(
            session_id=event.session_id,
            sequence_id=event.sequence_id,
            assessed_at_ms=now_ms,
            score=clamped_score,
            level=level,
            signals=set(signals),
            semantic_corroboration=semantic_corroborated,
            reason_code=reason_code,
            recommended_action=action,
        )

    def reset(self, session_id: str) -> None:
        self._sessions.pop(session_id, None)
        self._flagged_sentences.pop(session_id, None)

    @staticmethod
    def _unknown(event: TranscriptEvent, now_ms: int, reason_code: str) -> RiskAssessment:
        return RiskAssessment(
            session_id=event.session_id,
            sequence_id=event.sequence_id,
            assessed_at_ms=now_ms,
            score=0,
            level=RiskLevel.UNKNOWN,
            signals=set(),
            semantic_corroboration=False,
            reason_code=reason_code,
            recommended_action=AgentAction.CONTINUE,
        )
