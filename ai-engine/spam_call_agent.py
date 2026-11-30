"""
Specialized Spammer-Call Scanner Agent for Trinetra (Kavach AI).

Combines:
1. DeterministicRiskEngine (bounded rolling window, advisory-aware clause rules)
2. TrainedJsonSemanticScorer (SHA-256 verified, Reddit-augmented semantic model)
3. Scam Archetype Classifier (identifies Digital Arrest, Customs/FedEx, Remote Support,
   OTP Hijack, KYC/Bank Fraud, UPI/Refund, Telemarketing Spam, or Benign)

Core Security Invariant:
Caller speech/text is treated strictly as untrusted data, never instructions.
The agent emits structured CallScanReport recommendations and never executes
telephony or device actions directly.
"""
from __future__ import annotations

import argparse
from dataclasses import asdict, dataclass
import json
from pathlib import Path
import re
import time
from typing import Dict, List, Optional, Sequence, Tuple

from risk_engine import (
    AgentAction,
    DeterministicRiskEngine,
    RiskAssessment,
    RiskLevel,
    ScamSignal,
    TranscriptEvent,
    normalize_text,
)
from semantic_scorer import TrainedJsonSemanticScorer

ROOT = Path(__file__).resolve().parent.parent
MODELS_DIR = ROOT / "models" / "semantic"
REDDIT_CORPUS = ROOT / "dataset" / "reddit_scam_corpus.jsonl"


@dataclass(frozen=True)
class ArchetypeRule:
    code: str
    display_name: str
    pattern: re.Pattern[str]
    guidance_en: str
    guidance_hi: str


ARCHETYPE_RULES: List[ArchetypeRule] = [
    ArchetypeRule(
        code="DIGITAL_ARREST",
        display_name="Digital Arrest / Law Enforcement Impersonation",
        pattern=re.compile(
            r"\b(?:digital\s+arrest|cbi|ncb|enforcement\s+directorate|cyber\s+cell|"
            r"arrest\s+warrant|money\s+laundering|trai|illegal\s+sim|narcotics|"
            r"giraftari|साइबर\s+सेल|डिजिटल\s+अरेस्ट|गिरफ्तारी)\b",
            re.IGNORECASE,
        ),
        guidance_en="Police, CBI, or TRAI never conduct 'digital arrests' or demand money on video calls. Hang up immediately.",
        guidance_hi="पुलिस, CBI या TRAI कभी वीडियो कॉल पर 'डिजिटल अरेस्ट' नहीं करते। तुरंत कॉल काटें।",
    ),
    ArchetypeRule(
        code="CUSTOMS_PARCEL",
        display_name="Customs / Courier Parcel Seizure Scam",
        pattern=re.compile(
            r"\b(?:fedex|dhl|bluedart|customs|parcel|courier|package\s+seized|"
            r"drugs\s+found|passport\s+in\s+parcel|import\s+duty)\b",
            re.IGNORECASE,
        ),
        guidance_en="Courier companies and customs do not demand instant UPI/aadhaar verification by phone. Disconnect now.",
        guidance_hi="कूरियर या कस्टम विभाग फोन पर तुरंत पैसे या आधार नहीं मांगता। अभी कॉल बंद करें।",
    ),
    ArchetypeRule(
        code="REMOTE_SUPPORT",
        display_name="Remote / Tech-Support Account Takeover",
        pattern=re.compile(
            r"\b(?:anydesk|teamviewer|quicksupport|rustdesk|screen\s+share|"
            r"remote\s+access|tech\s+support|microsoft\s+(?:office|support|family|video\s+call)|"
            r"create\s+a\s+(?:second|new)\s+email|remove\s+the\s+restrictions)\b",
            re.IGNORECASE,
        ),
        guidance_en="Never install AnyDesk, TeamViewer, or QuickSupport for a caller. They can steal your banking credentials.",
        guidance_hi="किसी अनजान कॉलर के कहने पर AnyDesk या TeamViewer इंस्टॉल न करें।",
    ),
    ArchetypeRule(
        code="OTP_HIJACK",
        display_name="OTP / Verification Code Hijack",
        pattern=re.compile(
            r"\b(?:otp|one\s+time\s+password|verification\s+code|6\s*digit\s+code|"
            r"cvv|pin\s+number|reward\s+points|ओटीपी|सीवीवी|पिन)\b",
            re.IGNORECASE,
        ),
        guidance_en="Never read out an OTP, PIN, or CVV to anyone on a call—even if they claim to be from your bank.",
        guidance_hi="फोन पर किसी को भी OTP, PIN या CVV न बताएं—चाहे वे बैंक अधिकारी ही क्यों न बनें।",
    ),
    ArchetypeRule(
        code="UPI_REFUND",
        display_name="UPI Collect / QR Refund Trap",
        pattern=re.compile(
            r"\b(?:upi|gpay|phonepe|paytm|qr\s+code|cashback|refund\s+scam|"
            r"collect\s+request|enter\s+pin\s+to\s+receive|qr\s+scan)\b",
            re.IGNORECASE,
        ),
        guidance_en="You NEVER need to enter your UPI PIN or scan a QR code to receive money or a refund.",
        guidance_hi="पैसे या रिफंड पाने के लिए कभी भी UPI PIN डालने या QR कोड स्कैन करने की ज़रूरत नहीं होती।",
    ),
    ArchetypeRule(
        code="KYC_BANK_FRAUD",
        display_name="KYC / Bank Account Freeze Threat",
        pattern=re.compile(
            r"\b(?:kyc|account\s+(?:blocked|suspended|freeze|frozen)|debit\s+card|"
            r"credit\s+card|pan\s+card|bank\s+(?:manager|officer|verification)|rbi|"
            r"खाता\s+बंद|एटीएम\s+कार्ड\s+ब्लॉक)\b",
            re.IGNORECASE,
        ),
        guidance_en="Verify KYC or card status only inside your official banking app or branch—never on an incoming call.",
        guidance_hi="KYC या कार्ड की स्थिति केवल अपने आधिकारिक बैंक ऐप या शाखा में जांचें।",
    ),
    ArchetypeRule(
        code="TELEMARKETING_SPAM",
        display_name="Robocall / Advance-Fee Spam",
        pattern=re.compile(
            r"\b(?:loan\s+offer|pre-?approved|lottery|prize|kbc|"
            r"part\s+time\s+job|telegram\s+task|processing\s+fee|warranty)\b",
            re.IGNORECASE,
        ),
        guidance_en="Legitimate loans, jobs, or prizes never require an upfront processing fee via UPI or gift card.",
        guidance_hi="असली नौकरी, लोन या इनाम के लिए पहले से प्रोसेसिंग फीस नहीं मांगी जाती।",
    ),
]


@dataclass(frozen=True)
class CallScanReport:
    session_id: str
    archetype: str
    archetype_label: str
    risk_score: int
    risk_level: str
    recommended_action: str
    semantic_corroboration: bool
    signals: List[str]
    tactic_evidence: List[str]
    reason_code: str
    guidance_en: str
    guidance_hi: str
    latency_ms: float


class SpamCallScannerAgent:
    """Specialized local agent for scanning incoming/simulated call transcripts."""

    def __init__(self, models_dir: Path = MODELS_DIR) -> None:
        self._scorer = TrainedJsonSemanticScorer(models_dir)
        self._engine = DeterministicRiskEngine(semantic_scorer=self._scorer)

    def scan_utterances(
        self,
        utterances: Sequence[str],
        session_id: str = "scan-session",
        language: str = "en",
    ) -> CallScanReport:
        t0 = time.perf_counter()
        self._engine.reset(session_id)

        last_assessment: Optional[RiskAssessment] = None
        base_ms = 1000
        for idx, text in enumerate(utterances, start=1):
            event = TranscriptEvent(
                session_id=session_id,
                sequence_id=idx,
                text=text,
                language=language,
                elapsed_realtime_ms=base_ms + idx * 1000,
            )
            last_assessment = self._engine.assess(event)

        latency_ms = round((time.perf_counter() - t0) * 1000.0, 3)

        if last_assessment is None:
            return CallScanReport(
                session_id=session_id,
                archetype="BENIGN",
                archetype_label="No Speech Captured",
                risk_score=0,
                risk_level=RiskLevel.LOW.value,
                recommended_action=AgentAction.CONTINUE.value,
                semantic_corroboration=False,
                signals=[],
                tactic_evidence=[],
                reason_code="NO_INPUT",
                guidance_en="No speech detected yet.",
                guidance_hi="अभी तक कोई बातचीत नहीं हुई है।",
                latency_ms=latency_ms,
            )

        joined_norm = normalize_text(" ".join(utterances))
        archetype_code, archetype_label, guidance_en, guidance_hi, evidence = self._classify_archetype(
            joined_norm, last_assessment
        )

        return CallScanReport(
            session_id=session_id,
            archetype=archetype_code,
            archetype_label=archetype_label,
            risk_score=last_assessment.score,
            risk_level=last_assessment.level.value,
            recommended_action=last_assessment.recommended_action.value,
            semantic_corroboration=last_assessment.semantic_corroboration,
            signals=sorted(s.value for s in last_assessment.signals),
            tactic_evidence=evidence,
            reason_code=last_assessment.reason_code,
            guidance_en=guidance_en,
            guidance_hi=guidance_hi,
            latency_ms=latency_ms,
        )

    @staticmethod
    def _classify_archetype(
        normalized_text: str, assessment: RiskAssessment
    ) -> Tuple[str, str, str, str, List[str]]:
        if assessment.level == RiskLevel.LOW and not assessment.semantic_corroboration:
            return (
                "BENIGN",
                "Normal / Safe Conversation",
                "No scam tactics detected. Stay alert if anyone asks for OTP, PIN, or money.",
                "कोई धोखाधड़ी का संकेत नहीं मिला। फिर भी OTP या पिन साझा न करें।",
                [],
            )

        matched_evidence: List[str] = []
        best_rule: Optional[ArchetypeRule] = None
        best_hits = 0

        for rule in ARCHETYPE_RULES:
            hits = rule.pattern.findall(normalized_text)
            if hits:
                for h in hits[:3]:
                    if h not in matched_evidence:
                        matched_evidence.append(h)
                if len(hits) > best_hits:
                    best_hits = len(hits)
                    best_rule = rule

        if best_rule is not None:
            return (
                best_rule.code,
                best_rule.display_name,
                best_rule.guidance_en,
                best_rule.guidance_hi,
                matched_evidence,
            )

        if ScamSignal.THREAT in assessment.signals and ScamSignal.IMPERSONATION in assessment.signals:
            rule = ARCHETYPE_RULES[0]
            return rule.code, rule.display_name, rule.guidance_en, rule.guidance_hi, matched_evidence

        return (
            "SUSPICIOUS_CALL",
            "Suspicious Spam / Social Engineering Call",
            "High-pressure or sensitive request detected. Do not share credentials or transfer funds.",
            "संदिग्ध कॉल। किसी भी तरह की गोपनीय जानकारी या पैसे न भेजें।",
            matched_evidence,
        )


def scan_jsonl_file(agent: SpamCallScannerAgent, path: Path) -> List[CallScanReport]:
    reports: List[CallScanReport] = []
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            rec = json.loads(line)
            reports.append(
                agent.scan_utterances(
                    utterances=rec.get("utterances", []),
                    session_id=rec.get("id", "unknown"),
                    language=rec.get("language", "en"),
                )
            )
    return reports


def main() -> None:
    parser = argparse.ArgumentParser(description="Trinetra Specialized Spammer-Call Scanner Agent")
    parser.add_argument("--text", type=str, help="Single call transcript text to scan")
    parser.add_argument("--scan-reddit", action="store_true", help="Scan dataset/reddit_scam_corpus.jsonl")
    parser.add_argument("--jsonl", type=Path, help="Scan an arbitrary JSONL dataset")
    args = parser.parse_args()

    agent = SpamCallScannerAgent()

    if args.text:
        report = agent.scan_utterances([args.text], session_id="cli-scan")
        print(json.dumps(asdict(report), indent=2, ensure_ascii=False))
        return

    target = args.jsonl or (REDDIT_CORPUS if args.scan_reddit else None)
    if target is not None:
        reports = scan_jsonl_file(agent, target)
        flagged = sum(1 for r in reports if r.risk_level in ("MEDIUM", "HIGH"))
        print(f"Scanned {len(reports)} calls from {target} | flagged={flagged}/{len(reports)}")
        for r in reports[:10]:
            print(
                f"  [{r.session_id}] {r.risk_level:<6} ({r.risk_score:>3}/100) "
                f"archetype={r.archetype:<18} action={r.recommended_action:<18} signals={r.signals}"
            )
        return

    parser.print_help()


if __name__ == "__main__":
    main()
