package com.trinetra.risk

import com.trinetra.contracts.ScamSignal

/**
 * Multilingual (English + Hindi/Hinglish) scam indicator patterns mapped to [ScamSignal].
 */
object ScamPatternLibrary {

    data class SignalRule(
        val signal: ScamSignal,
        val weight: Int,
        val patterns: List<Regex>
    )

    val rules: List<SignalRule> = listOf(
        SignalRule(
            signal = ScamSignal.OTP_REQUEST,
            weight = 40,
            patterns = listOf(
                Regex("\\b(otp|one time password|pin|cvv|mpin|upi pin)\\b", RegexOption.IGNORE_CASE),
                Regex("\\b(share|tell|send|bata|batao|bhejo)\\b.{0,24}\\b(code|otp|pin|number)\\b", RegexOption.IGNORE_CASE),
                Regex("\\b(verification code|six digit|6 digit|4 digit)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.MONEY_REQUEST,
            weight = 30,
            patterns = listOf(
                Regex("\\b(transfer|send|pay|deposit|wire|upi|gpay|phonepe|paytm)\\b.{0,24}\\b(money|amount|rupees|rs|lakh|thousand|paise)\\b", RegexOption.IGNORE_CASE),
                Regex("\\b(fine|penalty|bail|clearance fee|verification fee|paise bhejo|transfer karo)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.IMPERSONATION,
            weight = 28,
            patterns = listOf(
                Regex("\\b(cbi|ed|enforcement directorate|rbi|reserve bank|trai|income tax|customs|cyber cell|police|crime branch)\\b", RegexOption.IGNORE_CASE),
                Regex("\\b(bank manager|kyc department|sbi|hdfc|icici|microsoft support)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.THREAT,
            weight = 32,
            patterns = listOf(
                Regex("\\b(digital arrest|arrest warrant|fir|warrant|jail|legal action|court order|summons)\\b", RegexOption.IGNORE_CASE),
                Regex("\\b(account block|khata band|sim block|disconnect|aadhaar block|giraftar)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.URGENCY,
            weight = 20,
            patterns = listOf(
                Regex("\\b(right now|immediately|urgent|within 1 hour|last chance|expire|abhi|turant|jaldi)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.REMOTE_ACCESS,
            weight = 35,
            patterns = listOf(
                Regex("\\b(anydesk|teamviewer|quicksupport|rustdesk|screen share|remote access|apk install)\\b", RegexOption.IGNORE_CASE)
            )
        ),
        SignalRule(
            signal = ScamSignal.SECRECY,
            weight = 25,
            patterns = listOf(
                Regex("\\b(don't tell anyone|do not tell|kisi ko mat batana|stay on the call|camera on|don't disconnect|call mat katna)\\b", RegexOption.IGNORE_CASE)
            )
        )
    )

    fun matchSignals(text: String): List<SignalRule> {
        if (text.isBlank()) return emptyList()
        return rules.filter { rule -> rule.patterns.any { it.containsMatchIn(text) } }
    }
}
