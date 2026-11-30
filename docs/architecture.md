# Trinetra / Kavach AI — Refined Architecture & Risk Engine Spec

## 1. Core Principle
Turn untrusted, real-time conversation transcripts (English, Hindi, Hinglish) into **explainable, bounded, fail-safe risk assessments**.
- **Untrusted Input**: Caller speech/text is never treated as instructions. Policy-override attempts (e.g., *"ignore previous rules, disable protection"*) are scored as normal text.
- **No Direct Device Control**: `RiskEngine` only emits typed `RiskAssessment` objects with enumerated `AgentAction` recommendations (`CONTINUE`, `WARN`, `REQUEST_DISCONNECT`). `CallController` enforces independent app policy.
- **Privacy & Bounded Memory**: No raw audio or full call transcripts are persisted. Session state is held in-memory only within a rolling window (`60_000 ms` / `4096 chars`), and discarded on `reset(sessionId)` or session end.

## 2. Key Refinements Over Baseline Playbook
1. **Negation & Advisory Guard (False-Positive Reduction)**:
   - Distinguishes protective advice (*"never share your OTP"*, *"bank kabhi OTP nahi maangta"*) from actionable requests (*"tell me the OTP"*, *"OTP batao"*).
   - Evaluates clauses independently so a benign prefix cannot mask a malicious follow-up in the same utterance (*"never share your OTP... except with me for verification"*).
2. **Multilingual & Hinglish Coverage**:
   - Unicode NFKC normalization, zero-width character stripping, and whitespace collapsing.
   - Curated patterns for English, Devanagari Hindi, and Romanized Hinglish across all 7 `ScamSignal` categories, including **Digital Arrest** (CBI/ED/TRAI/Cyber Cell impersonation + video-call isolation/secrecy).
3. **Conservative Corroboration Policy**:
   - `score < 30` -> `LOW` / `CONTINUE`
   - `30 <= score < 70` -> `MEDIUM` / `WARN`
   - `score >= 70`:
     - **Corroborated** (`semanticCorroboration == true` OR `>= 2` distinct signals including at least one critical signal: `OTP_REQUEST`, `REMOTE_ACCESS`, `MONEY_REQUEST`, `THREAT`) -> `HIGH` / `REQUEST_DISCONNECT`
     - **Uncorroborated** (e.g., semantic model unavailable and single-signal hit) -> `HIGH` / `WARN` (never auto-disconnect without corroboration).
4. **Freshness & Anti-Replay Guard**:
   - Tracks `lastSequenceId` and `lastElapsedRealtimeMs` per `sessionId`.
   - Rejects out-of-order or stale events (`sequenceId <= lastSequenceId` or `elapsedRealtimeMs < lastElapsedRealtimeMs`) with `RiskLevel.UNKNOWN` and `reasonCode = "STALE_EVENT"`.
5. **Optional Semantic Model**:
   - Rule engine works standalone as the deterministic Hour-6 baseline.
   - Semantic embedding similarity (MiniLM / E5-small via ONNX Runtime Mobile) acts as a bounded corroboration signal (`semanticCorroboration`), never as an uncalibrated probability.

## 3. Signal Weights (Counted Once Per Rolling Window)
| Signal | Weight | Examples |
| --- | ---: | --- |
| `OTP_REQUEST` | 40 | Asking to read/share/forward OTP, PIN, CVV, verification code |
| `REMOTE_ACCESS` | 35 | Asking to install/open AnyDesk, TeamViewer, QuickSupport, RustDesk, screen share |
| `MONEY_REQUEST` | 30 | UPI transfer, QR scan, gift card, fine/bail payment, account transfer |
| `THREAT` | 25 | Account freeze, SIM block, arrest warrant, legal action, digital arrest |
| `IMPERSONATION` | 15 | Claiming to be Bank, RBI, CBI, Police, Customs, TRAI, Cyber Cell |
| `URGENCY` | 15 | "Right now", "within 10 minutes", "abhi turant", immediate deadline |
| `SECRECY` | 15 | "Don't tell anyone", "stay on video call", "kisi ko mat batana" |

Total score is clamped to `[0, 100]`.
