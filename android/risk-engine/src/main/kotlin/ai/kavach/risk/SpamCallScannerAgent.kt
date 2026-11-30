package ai.kavach.risk

import ai.kavach.contracts.RiskAssessment
import ai.kavach.contracts.RiskLevel
import ai.kavach.contracts.ScamSignal
import ai.kavach.contracts.TranscriptEvent
import java.util.concurrent.ConcurrentHashMap

/**
 * Scam call archetype identified by the specialized local scanner agent.
 */
enum class ScamArchetype(
    val displayName: String,
    val guidanceEn: String,
    val guidanceHi: String
) {
    BENIGN(
        displayName = "Normal / Safe Call",
        guidanceEn = "No scam tactics detected. Stay alert if anyone asks for OTP, PIN, or money.",
        guidanceHi = "कोई धोखाधड़ी का संकेत नहीं मिला। फिर भी OTP या पिन साझा न करें।"
    ),
    DIGITAL_ARREST(
        displayName = "Digital Arrest / Law Impersonation",
        guidanceEn = "Police, CBI, or TRAI never conduct digital arrests on video calls. Hang up immediately.",
        guidanceHi = "पुलिस, CBI या TRAI कभी वीडियो कॉल पर 'डिजिटल अरेस्ट' नहीं करते। तुरंत कॉल काटें।"
    ),
    CUSTOMS_PARCEL(
        displayName = "Customs / Courier Seizure Scam",
        guidanceEn = "Courier companies and customs do not demand instant UPI or Aadhaar verification by phone.",
        guidanceHi = "कूरियर या कस्टम विभाग फोन पर तुरंत पैसे या आधार नहीं मांगता। अभी कॉल बंद करें।"
    ),
    REMOTE_SUPPORT(
        displayName = "Remote Screen-Share Takeover",
        guidanceEn = "Never install AnyDesk, TeamViewer, or QuickSupport for an unknown caller.",
        guidanceHi = "किसी अनजान कॉलर के कहने पर AnyDesk या TeamViewer इंस्टॉल न करें।"
    ),
    OTP_HIJACK(
        displayName = "OTP / Verification Code Hijack",
        guidanceEn = "Never share an OTP, PIN, or CVV on a call—even if they claim to be your bank.",
        guidanceHi = "फोन पर किसी को भी OTP, PIN या CVV न बताएं—चाहे वे बैंक अधिकारी ही क्यों न बनें।"
    ),
    UPI_REFUND(
        displayName = "UPI Collect / QR Refund Trap",
        guidanceEn = "You NEVER need to enter your UPI PIN or scan a QR code to receive money or a refund.",
        guidanceHi = "पैसे या रिफंड पाने के लिए कभी भी UPI PIN डालने या QR कोड स्कैन करने की ज़रूरत नहीं होती।"
    ),
    KYC_BANK_FRAUD(
        displayName = "KYC / Bank Account Freeze Threat",
        guidanceEn = "Verify KYC or card status only inside your official banking app or branch.",
        guidanceHi = "KYC या कार्ड की स्थिति केवल अपने आधिकारिक बैंक ऐप या शाखा में जांचें।"
    ),
    TELEMARKETING_SPAM(
        displayName = "Robocall / Advance-Fee Spam",
        guidanceEn = "Legitimate loans, jobs, or prizes never require an upfront processing fee via UPI.",
        guidanceHi = "असली नौकरी, लोन या इनाम के लिए पहले से प्रोसेसिंग फीस नहीं मांगी जाती।"
    ),
    SUSPICIOUS_CALL(
        displayName = "Suspicious Social Engineering",
        guidanceEn = "High-pressure or sensitive request detected. Do not share credentials or transfer funds.",
        guidanceHi = "संदिग्ध कॉल। किसी भी तरह की गोपनीय जानकारी या पैसे न भेजें।"
    )
}

/**
 * Structured output from [SpamCallScannerAgent] for UI/UX presentation and safety evaluation.
 */
data class CallScanResult(
    val assessment: RiskAssessment,
    val archetype: ScamArchetype,
    val tacticEvidence: List<String>,
    val latencyMs: Long
)

/**
 * Specialized local spammer-call scanner agent.
 *
 * Wraps [DeterministicRiskEngine] (which enforces all security invariants, bounded windows,
 * and SHA-256 verified semantic corroboration) and adds real-time scam archetype classification
 * informed by Reddit-documented call-scam patterns.
 */
class SpamCallScannerAgent(
    private val riskEngine: DeterministicRiskEngine
) {
    private val sessionContexts = ConcurrentHashMap<String, StringBuilder>()

    private data class ArchetypeRule(
        val archetype: ScamArchetype,
        val regex: Regex
    )

    private val rules = listOf(
        ArchetypeRule(
            ScamArchetype.DIGITAL_ARREST,
            Regex(
                """\b(?:digital\s+arrest|cbi|ncb|enforcement\s+directorate|cyber\s+cell|arrest\s+warrant|money\s+laundering|trai|illegal\s+sim|narcotics|giraftari)\b|साइबर\s+सेल|डिजिटल\s+अरेस्ट|गिरफ्तारी""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.CUSTOMS_PARCEL,
            Regex(
                """\b(?:fedex|dhl|bluedart|customs|parcel|courier|package\s+seized|drugs\s+found|passport\s+in\s+parcel|import\s+duty)\b""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.REMOTE_SUPPORT,
            Regex(
                """\b(?:anydesk|teamviewer|quicksupport|rustdesk|screen\s+share|remote\s+access|tech\s+support|microsoft\s+(?:office|support|family|video\s+call)|create\s+a\s+(?:second|new)\s+email|remove\s+the\s+restrictions)\b""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.OTP_HIJACK,
            Regex(
                """\b(?:otp|one\s+time\s+password|verification\s+code|6\s*digit\s+code|cvv|pin\s+number|reward\s+points)\b|ओटीपी|सीवीवी|पिन""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.UPI_REFUND,
            Regex(
                """\b(?:upi|gpay|phonepe|paytm|qr\s+code|cashback|refund\s+scam|collect\s+request|enter\s+pin\s+to\s+receive|qr\s+scan)\b""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.KYC_BANK_FRAUD,
            Regex(
                """\b(?:kyc|account\s+(?:blocked|suspended|freeze|frozen)|debit\s+card|credit\s+card|pan\s+card|bank\s+(?:manager|officer|verification)|rbi)\b|खाता\s+बंद|एटीएम\s+कार्ड\s+ब्लॉक""",
                RegexOption.IGNORE_CASE
            )
        ),
        ArchetypeRule(
            ScamArchetype.TELEMARKETING_SPAM,
            Regex(
                """\b(?:loan\s+offer|pre-?approved|lottery|prize|kbc|part\s+time\s+job|telegram\s+task|processing\s+fee|warranty)\b""",
                RegexOption.IGNORE_CASE
            )
        )
    )

    suspend fun scan(event: TranscriptEvent): CallScanResult {
        val startNs = System.nanoTime()
        val assessment = riskEngine.assess(event)
        val normalized = TextNormalizer.normalize(event.text)

        val contextBuilder = sessionContexts.getOrPut(event.sessionId) { StringBuilder() }
        if (normalized.isNotEmpty()) {
            if (contextBuilder.length + normalized.length > 4096) {
                contextBuilder.delete(0, contextBuilder.length / 2)
            }
            if (contextBuilder.isNotEmpty()) contextBuilder.append(' ')
            contextBuilder.append(normalized)
        }

        val (archetype, evidence) = classifyArchetype(contextBuilder.toString(), assessment)
        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)

        return CallScanResult(
            assessment = assessment,
            archetype = archetype,
            tacticEvidence = evidence,
            latencyMs = latencyMs
        )
    }

    suspend fun reset(sessionId: String) {
        sessionContexts.remove(sessionId)
        riskEngine.reset(sessionId)
    }

    private fun classifyArchetype(
        normalizedContext: String,
        assessment: RiskAssessment
    ): Pair<ScamArchetype, List<String>> {
        if (assessment.level == RiskLevel.LOW && !assessment.semanticCorroboration) {
            return ScamArchetype.BENIGN to emptyList()
        }

        val evidence = mutableListOf<String>()
        var bestArchetype: ScamArchetype? = null
        var bestHits = 0

        for (rule in rules) {
            val matches = rule.regex.findAll(normalizedContext).map { it.value }.toList()
            if (matches.isNotEmpty()) {
                for (m in matches.take(3)) {
                    if (m !in evidence) evidence.add(m)
                }
                if (matches.size > bestHits) {
                    bestHits = matches.size
                    bestArchetype = rule.archetype
                }
            }
        }

        if (bestArchetype != null) {
            return bestArchetype to evidence
        }

        if (ScamSignal.THREAT in assessment.signals && ScamSignal.IMPERSONATION in assessment.signals) {
            return ScamArchetype.DIGITAL_ARREST to evidence
        }

        return ScamArchetype.SUSPICIOUS_CALL to evidence
    }
}
