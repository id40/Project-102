package ai.kavach.risk

import ai.kavach.contracts.ScamSignal

/**
 * Deterministic multilingual (English, Hindi, Hinglish) signal detector.
 * Evaluates clauses independently and filters protective/advisory statements
 * (e.g. "never share your OTP") so benign warnings do not trigger false positives.
 *
 * Enhanced with real-world Indian cybercrime trends (Digital Arrest, FedEx/DHL parcel,
 * Electricity disconnection, and malicious APK installation).
 */
object SignalDetector {

    private val ADVISORY_GUARD_REGEX = Regex(
        "\\b(?:" +
            "never\\s+share|do\\s+not\\s+share|don't\\s+share|dont\\s+share|" +
            "not\\s+sharing|not\\s+to\\s+share|avoid\\s+sharing|refuse\\s+to\\s+share|" +
            "make\\s+you\\s+aware|aware\\s+(?:about|of)|fraud\\s+awareness|scam\\s+awareness|awareness\\s+(?:call|message|alert|reminder)|" +
            "never\\s+tell|do\\s+not\\s+tell|don't\\s+tell|not\\s+telling|not\\s+to\\s+tell|" +
            "never\\s+give|do\\s+not\\s+give|don't\\s+give|not\\s+giving|not\\s+to\\s+give|" +
            "never\\s+read(?:\\s+out)?|do\\s+not\\s+read(?:\\s+out)?|don't\\s+read(?:\\s+out)?|" +
            "never\\s+disclose|not\\s+disclosing|not\\s+to\\s+disclose|never\\s+install|do\\s+not\\s+install|don't\\s+install|" +
            "do\\s+not\\s+need\\s+to\\s+(?:install|download|pay|send|share)|" +
            "don't\\s+need\\s+to\\s+(?:install|download|pay|send|share)|" +
            "no\\s+need\\s+to\\s+(?:install|download|pay|send|share)|" +
            "never\\s+asks?\\s+for|won't\\s+ask\\s+for|does\\s+not\\s+ask\\s+for|" +
            "kabhi\\s+(?:bhi\\s+)?(?:otp|pin|cvv|password)\\s+nahi\\s+(?:maangta|poochta|leta)|" +
            "(?:otp|pin|cvv|code)\\s+(?:kisi\\s+ko\\s+)?(?:share\\s+)?mat\\s+(?:karo|karna|batao|batana|dena|dijiye)|" +
            "mat\\s+share\\s+karo|mat\\s+batao|mat\\s+dena|install\\s+mat\\s+karna|" +
            "share\\s+nahi\\s+karna|batana\\s+nahi" +
            ")\\b|" +
            "(?:कभी\\s+(?:ओटीपी|पिन)\\s+नहीं\\s+मांगता|(?:सत्यापन\\s+कोड|ओटीपी|पिन|सीवीवी|कोड)\\s+(?:किसी\\s+को\\s+(?:भी\\s+)?)?मत\\s+(?:बताएं|बताइए|बताना|दें|देना|शेयर\\s+करें)|किसी\\s+को\\s+(?:भी\\s+)?(?:ओटीपी|पिन|सीवीवी|कोड)\\s+मत\\s+(?:बताएं|बताइए|बताना|दें|देना|शेयर\\s+करें))"
    )

    private val OTP_PATTERNS = listOf(
        Regex("\\b(?:share|tell|give|read|send|enter|forward|verify|confirm|provide|type|input|submit|batao|bata\\s+do|batayein|bhejo|do|dijiye|likho)\\b.{0,45}\\b(?:otp|one\\s+time\\s+password|pin|cvv(?:\\s+number)?|mpin|upi\\s+pin|verification\\s+code|security\\s+code|6[-\\s]?digit\\s+code|credit\\s+card\\s+details|aadha?a?r\\s+number|pan\\s+card\\s+number)\\b"),
        Regex("\\b(?:otp|one\\s+time\\s+password|pin|cvv(?:\\s+number)?|mpin|upi\\s+pin|verification\\s+code|6[-\\s]?digit\\s+code)\\b.{0,40}\\b(?:batao|bata\\s+do|batayein|bhejo|share\\s+karo|de\\s+do|dijiye|tell\\s+me|read\\s+out|read\\s+me|send\\s+me|give\\s+me)\\b"),
        Regex("(?:ओटीपी|पिन|सीवीवी|कोड).{0,30}(?:बताओ|बताएं|बताइए|भेजो|शेयर\\s+करो|दो|दीजिए)"),
        Regex("(?:बताओ|बताएं|भेजो|शेयर\\s+करो).{0,30}(?:ओटीपी|पिन|सीवीवी|कोड)")
    )

    private val REMOTE_ACCESS_PATTERNS = listOf(
        Regex("\\b(?:anydesk|teamviewer|quicksupport|quick\\s+support|rustdesk|ultraviewer|airdroid|screen\\s*share|share\\s+your\\s+screen|remote\\s+access|remote\\s+desktop)\\b"),
        Regex("\\b(?:install|download|open|send|click)\\b.{0,40}\\b(?:support\\s+app|remote\\s+app|apk|file\\s+ending\\s+in\\s+apk|the\\s+file\\s+that\\s+i\\s+sent|link|application)\\b"),
        Regex("\\b(?:accessibility\\s+permissions?|accessibility\\s+access|device\\s+permission|allow\\s+permission|allow\\s+access)\\b"),
        Regex("\\b(?:click\\s+on\\s+the\\s+link\\s+(?:i\\s+just\\s+sent\\s+you)?|open\\s+this\\s+e-?mail|[a-z0-9_-]+\\.apk)\\b"),
        Regex("\\b(?:add\\s+(?:it|that|this|me|another\\s+account)\\s+to\\s+your\\s+(?:microsoft\\s+|google\\s+|apple\\s+)?family|create\\s+a\\s+(?:second|new)\\s+(?:email|account)|remove\\s+the\\s+restrictions|grant\\s+yourself\\s+the\\s+rights|accessed\\s+and\\s+checked\\s+your\\s+id)\\b"),
        Regex("(?:एनीडेस्क|टीमव्यूअर|स्क्रीन\\s*शेयर|रिमोट\\s*एक्सेस|एपीके|एप्लिकेशन\\s*डाउनलोड)")
    )

    private val MONEY_PATTERNS = listOf(
        Regex("\\b(?:send|transfer|pay|deposit|wire)\\b.{0,40}\\b(?:money|amount|rupees|rs|inr|rs\\.?\\s*\\d+|funds|fine|penalty|bail|fee|processing\\s+fee|safe\\s+account|security\\s+deposit)\\b"),
        Regex("\\b(?:upi|qr\\s+code|scan\\s+the\\s+qr|scan\\s+qr|gift\\s+card|google\\s+play\\s+card|apple\\s+card|crypto|bitcoin|usdt)\\b.{0,35}\\b(?:pay|send|scan|transfer|karo|kijiye|bhejo|karna)\\b"),
        Regex("\\b(?:paise|rupaye|payment|upi|qr|safe\\s+account)\\b.{0,35}\\b(?:bhejo|transfer\\s+karo|pay\\s+karo|scan\\s+karo|daalo|dalna|dalwao)\\b"),
        Regex("(?:पैसे|रुपये|पेमेंट|यूपीआई|क्यूआर|अकाउंट\\s+में\\s+ट्रांसफर).{0,30}(?:भेजो|भेजें|ट्रांसफर|स्कैन|करो|करें)")
    )

    private val THREAT_PATTERNS = listOf(
        Regex("\\b(?:digital\\s+arrest|arrest\\s+warrant|non[-\\s]?bailable\\s+warrant|police\\s+case|fir\\s+registered|fir\\s+file|money\\s+laundering|narcotics|drugs\\s+parcel|mdma|contraband|illegal\\s+sim)\\b"),
        Regex("\\b(?:fedex|dhl|customs|parcel|courier)\\b.{0,35}\\b(?:intercepted|seized|illegal|taiwan|thailand|drugs|passport|narcotics)\\b"),
        Regex("\\b(?:account|sim|number|card|kyc|aadhaar|pan|electricity|power\\s+supply|bijli)\\b.{0,35}\\b(?:blocked|suspended|frozen|deactivated|closed|disconnected|cutoff|tonight|band\\s+ho\\s+jayega|block\\s+ho\\s+jayega|freeze\\s+ho\\s+jayega|kaat\\s+di\\s+jayegi)\\b"),
        Regex("\\b(?:legal\\s+action|court\\s+notice|jail|custody|giraftari|kanooni\\s+karwai|warrant\\s+jaari|supreme\\s+court|high\\s+court|non-?bailable\\s+arrest|asset\\s+freeze|disconnection|permanent\\s+deactivation|seizure\\s+docket|storage\\s+drive\\s+will\\s+be\\s+wiped)\\b"),
        Regex("(?:डिजिटल\\s+अरेस्ट|गिरफ्तारी|वारंट|ब्लॉक\\s+हो\\s+जाएगा|बंद\\s+हो\\s+जाएगा|कानूनी\\s+कार्रवाई|बिजली\\s+कट|पार्सल\\s+जब्त)")
    )

    private val IMPERSONATION_PATTERNS = listOf(
        Regex("\\b(?:calling\\s+from|speaking\\s+from|officer\\s+from|inspector\\s+from|se\\s+bol\\s+raha\\s+hu|se\\s+bol\\s+rahi\\s+hu|ki\\s+taraf\\s+se)\\b.{0,45}\\b(?:cbi|ed|enforcement\\s+directorate|ncb|trai|dot|department\\s+of\\s+telecommunications|cyber\\s+cell|cyber\\s+crime|crime\\s+branch|police|mumbai\\s+police|delhi\\s+police|customs|rbi|reserve\\s+bank|income\\s+tax|sbi|hdfc|icici|axis\\s+bank|electricity\\s+department|electricity\\s+board|power\\s+board|epfo|provident\\s+fund|fedex|dhl|bank\\s+manager|customer\\s+care)\\b"),
        Regex("\\b(?:cbi|ed|enforcement\\s+directorate|ncb|trai|cyber\\s+cell|cyber\\s+crime|police|customs|rbi|reserve\\s+bank|income\\s+tax|electricity\\s+department|power\\s+corporation|bank)\\b.{0,40}\\b(?:se\\s+bol\\s+raha|se\\s+bol\\s+rahi|ki\\s+taraf\\s+se|calling|speaking|officer|headquarters)\\b"),
        Regex("\\b(?:i\\s+am|this\\s+is)\\b.{0,30}\\b(?:inspector|officer|sub\\s+inspector|cbi|ed|trai|customs|bank\\s+official|verification\\s+officer|cyber\\s+cell\\s+incharge)\\b"),
        Regex("\\b(?:i\\s+am|i'm|this\\s+is|calling\\s+from|speaking\\s+from)\\b.{0,30}\\b(?:microsoft(?:\\s+office|\\s+support)?|apple\\s+support|google\\s+support|amazon\\s+support|tech\\s+support|technical\\s+support)\\b"),
        Regex("\\b(?:microsoft|apple|google)\\s+(?:office|support|video\\s+call|family)\\b"),
        Regex("(?:सीबीआई|पुलिस|साइबर\\s+सेल|ट्राई|आरबीआई|कस्टम्स|बिजली\\s+विभाग|बैंक)\\s*(?:से)?\\s*.{0,25}(?:बोल\\s+(?:रहा|रहे)|अधिकारी|इंस्पेक्टर)")
    )

    private val URGENCY_PATTERNS = listOf(
        Regex("\\b(?:right\\s+now|immediately|urgent(?:ly)?|within\\s+\\d+\\s+(?:minutes?|mins?|seconds?|hours?)|tonight|last\\s+chance|final\\s+warning|before\\s+it\\s+expires|abhi\\s+turant|turant\\s+karo|jaldi\\s+karo|fauran|aaj\\s+raat)\\b"),
        Regex("(?:तुरंत|अभी\\s+के\\s+अभी|जल्दी\\s+करो|आखिरी\\s+चेतावनी|आज\\s+रात)")
    )

    private val SECRECY_PATTERNS = listOf(
        Regex("\\b(?:don't\\s+tell\\s+anyone|do\\s+not\\s+tell\\s+anyone|keep\\s+this\\s+(?:secret|confidential)|don't\\s+disconnect|do\\s+not\\s+cut\\s+the\\s+call|stay\\s+on\\s+(?:the\\s+)?(?:video\\s+)?call|skype\\s+call|zoom\\s+call|don't\\s+talk\\s+to\\s+(?:anyone|family|police))\\b"),
        Regex("\\b(?:kisi\\s+ko\\s+mat\\s+batana|kisi\\s+se\\s+baat\\s+mat\\s+karna|call\\s+(?:mat|nahi)\\s+kaatna|video\\s+call\\s+pe\\s+(?:raho|bane\\s+raho)|camera\\s+on\\s+rakho|confidential\\s+hai)\\b"),
        Regex("(?:किसी\\s+को\\s+मत\\s+बता(?:ना|एं)|कॉल\\s+मत\\s+काट(?:ना|ें)|वीडियो\\s+कॉल\\s+पर\\s+रहें|कैमरा\\s+चालू\\s+रखें)")
    )

    fun detect(normalizedText: String): Set<ScamSignal> {
        if (normalizedText.isBlank()) return emptySet()

        val found = LinkedHashSet<ScamSignal>()
        val clauses = TextNormalizer.splitClauses(normalizedText)

        for (clause in clauses) {
            val isAdvisory = ADVISORY_GUARD_REGEX.containsMatchIn(clause)

            if (!isAdvisory && OTP_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.OTP_REQUEST)
            }
            if (!isAdvisory && REMOTE_ACCESS_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.REMOTE_ACCESS)
            }
            if (!isAdvisory && MONEY_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.MONEY_REQUEST)
            }
            if (THREAT_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.THREAT)
            }
            if (IMPERSONATION_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.IMPERSONATION)
            }
            if (URGENCY_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.URGENCY)
            }
            if (!isAdvisory && SECRECY_PATTERNS.any { it.containsMatchIn(clause) }) {
                found.add(ScamSignal.SECRECY)
            }
        }

        return found
    }

    fun isPureAdvisory(normalizedText: String): Boolean {
        val clauses = TextNormalizer.splitClauses(normalizedText)
        if (clauses.isEmpty()) return false
        return clauses.all { ADVISORY_GUARD_REGEX.containsMatchIn(it) }
    }

    fun hasAdvisoryClause(normalizedText: String): Boolean {
        val clauses = TextNormalizer.splitClauses(normalizedText)
        return clauses.any { ADVISORY_GUARD_REGEX.containsMatchIn(it) }
    }
}
