package com.threatnexus.app.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateTime = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
private val shortDate = SimpleDateFormat("dd MMM", Locale.US)

fun formatDateTime(epoch: Long): String = dateTime.format(Date(epoch))
fun formatShortDate(epoch: Long): String = shortDate.format(Date(epoch))
fun formatBytes(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
