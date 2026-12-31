package com.ubercharged.driverdriver

import java.net.URLEncoder

// Only a fixed stage label crosses from the current screen. Never pass a game, file, error
// string, build fingerprint, preferences or diagnostic log to the report composer.
internal enum class ReportArea(val label: Int, val autopilot: Boolean = true) {
    APP(R.string.app_mode, false),
    REFRESH(R.string.refresh_drivers, false),
    INTRO(R.string.eden_title),
    GAMES(R.string.games),
    IDENTIFY(R.string.eden_new),
    PICK(R.string.review_driver),
    HANDOFF(R.string.report_handoff),
    LAUNCH(R.string.eden_issue_review),
    SAVED(R.string.saved),
}

internal fun limitDraft(text: String, size: Int): String {
    if (size <= 0) return ""
    if (text.length <= size) return text
    return text.take(if (text[size - 1].isHighSurrogate()) size - 1 else size)
}

private val gpuLabel = Regex("""Adreno [0-9]{3}|(?:Mali|Immortalis)-[GT][0-9]{1,4}(?:-(?:PRO|ULTRA|PREMIUM))?""")
private val chipLabel = Regex("""(?:SM|QCS|SDM|MT|GS|MSM|Q-)[0-9]{3,5}|QCM6490|Tensor(?: G[34])?""")

private val androidRelease = Regex("""[0-9]{1,2}(?:\.[0-9]{1,2}){0,2}""")

internal fun reportHardware(api: Int, gpu: String?, chip: String?, release: String? = null): String = listOfNotNull(
    release?.takeIf(androidRelease::matches)?.let { "Android $it (API $api)" } ?: "Android API $api",
    gpu?.takeIf(gpuLabel::matches), chip?.takeIf(chipLabel::matches)
).joinToString(" · ")

internal const val REPORT_EMAIL = "hello@chosenman.studio"

// The two external composers receive the exact same review, with no write permission
// requested from GitHub. Use percent escapes for spaces in mailto links as well as HTTPS.
internal class ProblemReport private constructor(val title: String, val body: String) {
    val plainText get() = "$title\n\n$body"
    private val subject = encode(title)
    private val message = encode(body)
    val githubTitleOnly = "$DRIVER_DRIVER_GITHUB/issues/new?title=$subject"
    val github = "$githubTitleOnly&body=$message"
    val emailTitleOnly = "mailto:$REPORT_EMAIL?subject=$subject"
    val email = "$emailTitleOnly&body=$message"
    val needsPaste = maxOf(github.length, email.length) > LINK_LIMIT

    companion object {
        // Some browsers, email clients and issue trackers reject long URLs. Offer copy
        // and paste instead of silently truncating a report, including non-Latin text.
        const val LINK_LIMIT = 1900
        const val FIELD_LIMIT = 2000
        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        fun create(area: ReportArea, problem: String, steps: String, contextLine: String): ProblemReport {
            val text = problem.trim()
            require(text.isNotBlank())
            val prefix = if (area.autopilot) "[Autopilot beta]" else "[Driver Driver]"
            val summary = limitDraft(text.lineSequence().first().filterNot { it.isISOControl() }, 88).trim()
            val body = listOf(text, steps.trim(), contextLine).filter { it.isNotBlank() }.joinToString("\n\n")
            return ProblemReport("$prefix $summary", body)
        }
    }
}
