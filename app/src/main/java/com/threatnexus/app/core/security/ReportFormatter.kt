package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.ReportData
import com.threatnexus.app.domain.model.ScanType
import com.threatnexus.app.domain.model.Verdict
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportFormatter {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US)

    fun csv(report: ReportData): String {
        val sb = StringBuilder()
        fun row(vararg cells: String) {
            sb.append(cells.joinToString(",") { csvCell(it) }).append("\r\n")
        }
        row("ThreatNexus Security Report")
        row("Report ID", report.reportId)
        row("Generated", formatDate(report.generatedAt))
        row("Account", report.userEmail)
        row("Formula version", report.score?.formulaVersion ?: "not assessed")
        sb.append("\r\n")
        row("Scan ID", "Type", "Target preview", "Verdict", "Risk level", "Created", "Explanation")
        report.scans.forEach { scan ->
            row(scan.scanId, scan.type.name, scan.inputPreview, scan.verdict.displayName, scan.riskLevel.name, formatDate(scan.createdAt), scan.explanation)
            scan.findings.forEach { finding ->
                row("", "Finding", finding.indicator, finding.severity.name, finding.category, "", finding.detail)
            }
        }
        sb.append("\r\n")
        row("Incident ID", "Title", "Category", "Severity", "Status", "Created", "Recommended response")
        report.incidents.forEach { incident ->
            row(incident.incidentId, incident.title, incident.category.name, incident.severity.name, incident.status.name, formatDate(incident.createdAt), incident.recommendedResponse)
        }
        sb.append("\r\n")
        row("Cyber Safety Score", report.score?.total?.toString() ?: "not assessed")
        row("Coverage", "${report.score?.coverage ?: 0}%")
        report.score?.categories?.forEach { category ->
            row("Category", category.label, category.score?.toString() ?: "unknown", "weight ${category.weight}", category.evidence)
        }
        sb.append("\r\n")
        row(
            "Limitations",
            "Heuristic results are indicators, not proof. Formula is provisional and not externally validated. " +
                "This report contains no passwords, authentication tokens, OTPs, or service secrets.",
        )
        return sb.toString()
    }

    fun html(report: ReportData): String {
        val score = report.score
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        sb.append("<title>ThreatNexus Report ").append(escape(report.reportId)).append("</title>")
        sb.append("<style>")
        sb.append("body{font-family:system-ui,Segoe UI,Arial,sans-serif;background:#07131f;color:#e6edf3;margin:0;padding:32px;line-height:1.5}")
        sb.append("main{max-width:900px;margin:auto}h1,h2{color:#22d3ee}h1{margin-bottom:0}.muted{color:#9fb3c8}")
        sb.append(".card{background:#0f1c2e;border:1px solid #26405e;border-radius:12px;padding:20px;margin:16px 0}")
        sb.append("table{width:100%;border-collapse:collapse;font-size:14px}th,td{text-align:left;padding:8px;border-bottom:1px solid #26405e;vertical-align:top}")
        sb.append(".high{color:#ef4444}.safe{color:#22c55e}.warn{color:#f59e0b}.badge{display:inline-block;padding:2px 8px;border-radius:999px;border:1px solid #26405e}")
        sb.append("footer{margin-top:32px;font-size:12px;color:#9fb3c8}@media print{body{background:#fff;color:#111}.card{border-color:#ccc}main{max-width:none}}")
        sb.append("</style></head><body><main>")
        sb.append("<h1>ThreatNexus</h1><p class=\"muted\">Detect. Analyze. Defend.</p>")
        sb.append("<div class=\"card\"><h2>Report summary</h2>")
        sb.append("<p><strong>Report ID:</strong> ").append(escape(report.reportId)).append("<br>")
        sb.append("<strong>Generated:</strong> ").append(escape(formatDate(report.generatedAt))).append("<br>")
        sb.append("<strong>Account:</strong> ").append(escape(report.userEmail)).append("<br>")
        sb.append("<strong>Formula:</strong> ").append(escape(score?.formulaVersion ?: "not assessed"))
        sb.append(if (score?.provisional == true) " <span class=\"badge warn\">Provisional</span>" else "").append("</p>")
        sb.append("<p><strong>Cyber Safety Score:</strong> ").append(score?.total?.let { "$it / 100" } ?: "Not assessed")
            .append(" (").append(score?.coverage ?: 0).append("% coverage)</p>")
        if (score != null) {
            sb.append("<p><strong>Coverage note:</strong> ").append(escape(score.explanation)).append("</p>")
            sb.append("<table><tr><th>Category</th><th>Score</th><th>Weight</th><th>Evidence</th></tr>")
            score.categories.forEach { c ->
                sb.append("<tr><td>").append(escape(c.label)).append("</td><td>")
                    .append(c.score?.toString() ?: "Unknown").append("</td><td>").append(c.weight)
                    .append("</td><td>").append(escape(c.evidence)).append("</td></tr>")
            }
            sb.append("</table>")
        }
        sb.append("</div>")

        sb.append("<div class=\"card\"><h2>Scan summaries (").append(report.scans.size).append(")</h2>")
        if (report.scans.isEmpty()) {
            sb.append("<p class=\"muted\">No scans recorded.</p>")
        } else {
            report.scans.forEach { scan ->
                val cls = when (scan.verdict) {
                    Verdict.SAFE -> "safe"; Verdict.SUSPICIOUS -> "warn"; Verdict.MALICIOUS -> "high"; Verdict.UNKNOWN -> "muted"
                }
                sb.append("<h3>").append(escape(scan.inputPreview)).append(" <span class=\"badge ").append(cls).append("\">")
                    .append(escape(scan.verdict.displayName)).append("</span></h3>")
                sb.append("<p class=\"muted\">").append(escape(scan.type.name)).append(" · ").append(escape(formatDate(scan.createdAt)))
                    .append(" · risk ").append(escape(scan.riskLevel.name)).append("</p>")
                sb.append("<p>").append(escape(scan.explanation)).append("</p>")
                if (scan.findings.isNotEmpty()) {
                    sb.append("<ul>")
                    scan.findings.forEach { f ->
                        sb.append("<li><strong>").append(escape(f.indicator)).append("</strong> (")
                            .append(escape(f.severity.name)).append(") — ").append(escape(f.detail)).append("</li>")
                    }
                    sb.append("</ul>")
                }
            }
        }
        sb.append("</div>")

        sb.append("<div class=\"card\"><h2>Incidents (").append(report.incidents.size).append(")</h2>")
        if (report.incidents.isEmpty()) {
            sb.append("<p class=\"muted\">No incidents recorded.</p>")
        } else {
            report.incidents.forEach { incident ->
                sb.append("<h3>").append(escape(incident.title)).append("</h3>")
                sb.append("<p class=\"muted\">").append(escape(incident.category.name)).append(" · ")
                    .append(escape(incident.severity.name)).append(" · ").append(escape(incident.status.name)).append(" · ")
                    .append(escape(formatDate(incident.createdAt))).append("</p>")
                sb.append("<p>").append(escape(incident.description)).append("</p>")
                sb.append("<p><strong>Recommended response:</strong> ").append(escape(incident.recommendedResponse)).append("</p>")
            }
        }
        sb.append("</div>")

        sb.append("<div class=\"card\"><h2>Recommendations</h2><ul>")
        recommendations(report).forEach { rec -> sb.append("<li>").append(escape(rec)).append("</li>") }
        sb.append("</ul></div>")

        sb.append("<footer>Generated locally by ThreatNexus. Heuristic findings are not confirmed threat intelligence. ")
        sb.append("This report contains no passwords, authentication tokens, or service secrets. ")
        sb.append("The Cyber Safety Score formula is provisional and has not been independently validated. ")
        sb.append("Uploaded evidence is not embedded in this export.</footer>")
        sb.append("</main></body></html>")
        return sb.toString()
    }

    fun recommendations(report: ReportData): List<String> {
        val recs = mutableListOf<String>()
        if (report.scans.any { it.verdict == Verdict.MALICIOUS }) {
            recs.add("A scan was classified as potentially malicious. Do not interact with the target; if credentials were entered, change them from a trusted device and enable MFA.")
        }
        if (report.scans.any { it.verdict == Verdict.SUSPICIOUS }) {
            recs.add("Review suspicious findings and verify any unexpected message through an official channel before clicking or paying.")
        }
        if (report.incidents.any { it.status.name == "OPEN" }) {
            recs.add("Open incidents need triage, an owner, and a containment decision. Document status changes in the incident timeline.")
        }
        report.score?.categories?.filter { !it.assessed }?.forEach {
            recs.add("Complete the assessment for ${it.label} so the score is based on evidence rather than assumption.")
        }
        report.score?.categories?.filter { it.assessed && (it.score ?: 0) < 60 }?.forEach {
            recs.add("Improve ${it.label}: ${it.evidence}. Prioritize the missing controls and re-assess.")
        }
        if (recs.isEmpty()) recs.add("Continue running scans, documenting incidents, and reviewing your hardening checklist periodically.")
        return recs.distinct().take(8)
    }

    fun csvCell(value: String): String {
        var v = value.replace("\r", " ").replace("\n", " ")
        if (v.isNotEmpty() && v[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            v = "'" + v
        }
        return "\"" + v.replace("\"", "\"\"") + "\""
    }

    fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun formatDate(epoch: Long): String = dateFormat.format(Date(epoch))
}
