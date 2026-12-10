package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.ControlStatus
import com.threatnexus.app.domain.model.SafetyScore
import com.threatnexus.app.domain.model.ScoreCategory
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Transparent, versioned Cyber Safety Score.
 *
 * The score is built only from the on-device hardening checklist. Points are
 * awarded inside a category only when at least one control in that category
 * has actually been assessed. Unknown controls are excluded from the category
 * numerator and denominator, and overall coverage is reported.
 *
 * This formula is provisional until it has been validated against external
 * data. It is not a certification, audit, or prediction.
 */
object SafetyScoreCalculator {
    const val FORMULA_VERSION = "TN-CSS-2.0-checklist-provisional"

    const val CREDENTIAL_WEIGHT = 55
    const val HYGIENE_WEIGHT = 45

    val controlLabels: Map<String, String> = linkedMapOf(
        "password_manager" to "I use a reputable password manager",
        "unique_passwords" to "I use a unique password for every important account",
        "mfa" to "I enabled multi-factor authentication on important accounts",
        "screen_lock" to "My devices require a PIN, password, or biometric to unlock",
        "os_updates" to "My devices install security updates promptly",
        "backups" to "I keep tested backups of important data",
        "app_permissions" to "I review app permissions and remove unused apps",
        "privacy_settings" to "I review privacy settings on accounts and devices",
    )

    val credentialControls = listOf("password_manager", "unique_passwords", "mfa", "screen_lock")
    val hygieneControls = listOf("os_updates", "backups", "app_permissions", "privacy_settings")

    fun calculate(
        controls: Map<String, ControlStatus>,
        now: Long = System.currentTimeMillis(),
    ): SafetyScore {
        val credentials = categoryScore(
            key = "credentials",
            label = "Account & password practices",
            weight = CREDENTIAL_WEIGHT,
            controlKeys = credentialControls,
            controls = controls,
        )
        val hygiene = categoryScore(
            key = "hygiene",
            label = "Privacy & device hygiene",
            weight = HYGIENE_WEIGHT,
            controlKeys = hygieneControls,
            controls = controls,
        )

        val categories = listOf(credentials, hygiene)
        val assessed = categories.filter { it.assessed && it.score != null }
        val total = if (assessed.isEmpty()) {
            null
        } else {
            val weighted = assessed.sumOf { (it.weight * (it.score ?: 0)).toDouble() }
            val weightSum = assessed.sumOf { it.weight }.toDouble()
            (weighted / weightSum).roundToInt().coerceIn(0, 100)
        }
        val coverage = assessed.sumOf { it.weight }
        val explanation = if (total == null) {
            "No controls have been assessed yet. Answer the hardening checklist to calculate a score. The formula is provisional."
        } else {
            buildString {
                append("Weighted average of assessed categories only. ")
                append("Coverage: $coverage% of the model's weight. ")
                if (coverage < 100) append("Unassessed categories are shown as unknown and award no points. ")
                append("This formula is provisional and has not been externally validated; it is not a certification.")
            }
        }
        return SafetyScore(
            total = total,
            formulaVersion = FORMULA_VERSION,
            categories = categories,
            coverage = coverage,
            provisional = true,
            calculatedAt = now,
            explanation = explanation,
        )
    }

    private fun categoryScore(
        key: String,
        label: String,
        weight: Int,
        controlKeys: List<String>,
        controls: Map<String, ControlStatus>,
    ): ScoreCategory {
        val assessed = controlKeys.mapNotNull { k -> controls[k]?.takeIf { it != ControlStatus.UNKNOWN } }
        if (assessed.isEmpty()) {
            return ScoreCategory(key, label, weight, assessed = false, score = null, evidence = "Not assessed yet")
        }
        val yes = assessed.count { it == ControlStatus.YES }
        val score = ((yes.toDouble() / assessed.size) * 100).roundToInt()
        return ScoreCategory(
            key = key,
            label = label,
            weight = weight,
            assessed = true,
            score = score,
            evidence = "$yes of ${assessed.size} assessed controls enabled (${controlKeys.size - assessed.size} unknown)",
        )
    }

    fun normalizeStatus(raw: String?): ControlStatus =
        runCatching { ControlStatus.valueOf(raw?.uppercase(Locale.US) ?: "UNKNOWN") }.getOrDefault(ControlStatus.UNKNOWN)
}
