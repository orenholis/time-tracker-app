package cz.trexify.timetracker.ui.tracking

import cz.trexify.timetracker.data.TimeEntry
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

fun formatElapsedTime(elapsedMillis: Long): String {
    val totalSeconds = elapsedMillis.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60

    return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
}

internal fun timerElapsedMillis(entry: TimeEntry, now: Instant = Instant.now()): Long {
    val start = LocalDateTime.parse(entry.startedAt).atZone(ZoneId.of("Europe/Prague")).toInstant()

    return Duration.between(start, now).toMillis().coerceAtLeast(0)
}

internal fun manualDurationMillis(hours: String, minutes: String): Long? {
    val parsedHours = if (hours.isEmpty()) 0 else hours.toIntOrNull() ?: return null
    val parsedMinutes = if (minutes.isEmpty()) 0 else minutes.toIntOrNull() ?: return null

    if (parsedHours !in 0..999 || parsedMinutes !in 0..59) return null

    return ((parsedHours * 60L + parsedMinutes) * 60_000).takeIf { it > 0 }
}
