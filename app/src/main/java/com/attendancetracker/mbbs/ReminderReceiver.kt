package com.attendancetracker.mbbs

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.app.Notification
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("attendance_tracker", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("enabled", false)) return
        val findings = AttendanceCalculator.lowAttendanceToday(
            prefs.getString("data", "{}") ?: "{}",
            prefs.getString("group", "A") ?: "A",
            Date()
        )
        if (findings.isNotEmpty() &&
            (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "attendance_morning"
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(NotificationChannel(channelId, "Attendance reminders", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, channelId) else android.app.Notification.Builder(context)
            val notification = builder
                .setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle("Attendance is below target")
                .setContentText(findings.take(3).joinToString("; "))
                .setStyle(android.app.Notification.BigTextStyle().bigText(findings.joinToString("\n")))
                .setAutoCancel(true)
                .build()
            manager.notify(701, notification)
        }
        ReminderScheduler.schedule(context)
    }
}

private object AttendanceCalculator {
    private data class Session(val time: String, val label: String, val subject: String, val type: String)
    private data class Count(var present: Int = 0, var working: Int = 0)

    private val weekdays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    private fun sessions(day: String, group: String): List<Session> {
        val raw = when (day) {
            "Monday" -> listOf("08:00–09:00" to "Physiology", "09:00–10:00" to "Physiology", "10:00–11:00" to "Physiology", "11:00–12:00" to "Anatomy", "12:00–13:00" to "Anatomy", "14:00–16:00" to "Anatomy")
            "Tuesday" -> listOf("08:00–09:00" to "Community Medicine", "09:00–10:00" to "Anatomy", "10:00–11:00" to "Anatomy", "11:00–12:00" to "Physiology", "12:00–13:00" to "Physiology", "14:00–16:00" to "Physiology")
            "Wednesday" -> listOf("08:00–09:00" to "Biochemistry", "09:00–10:00" to "Biochemistry", "10:00–11:00" to "Biochemistry", "11:00–12:00" to "Biochemistry", "12:00–13:00" to "Anatomy", "14:00–16:00" to "Anatomy")
            "Thursday" -> listOf("08:00–09:00" to "Anatomy", "09:00–10:00" to "Anatomy", "10:00–12:00" to "Anatomy", "12:00–13:00" to "Biochemistry", "14:00–16:00" to "Biochemistry")
            "Friday" -> listOf("08:00–09:00" to "Physiology", "09:00–10:00" to "Physiology", "10:00–11:00" to "Physiology", "11:00–12:00" to "Anatomy", "12:00–13:00" to "Anatomy", "14:00–16:00" to "Anatomy")
            "Saturday" -> listOf("08:00–09:00" to "Anatomy", "09:00–10:00" to "Anatomy", "10:00–12:00" to "Anatomy", "12:00–13:00" to "Physiology")
            else -> emptyList()
        }
        return raw.map { (time, original) ->
            var label = original
            val twoHour = time == "14:00–16:00" || time == "10:00–12:00"
            if (original == "Anatomy" && twoHour) label = "Anatomy – DH"
            if (original == "Physiology" && time == "14:00–16:00") {
                val experimental = if (group == "A") day == "Monday" || day == "Tuesday" else day == "Friday" || day == "Saturday"
                label = "Physiology – " + if (experimental) "Experimental Physiology" else "Haematology"
            }
            if (original == "Biochemistry" && time == "14:00–16:00") {
                val practical = if (group == "A") day == "Wednesday" else day == "Thursday"
                label = "Biochemistry – " + if (practical) "Practical" else "Seminar hall"
            }
            val subject = when {
                label.startsWith("Anatomy") -> "Anatomy"
                label.startsWith("Physiology") -> "Physiology"
                label.startsWith("Biochemistry") -> "Biochemistry"
                else -> "Community Medicine"
            }
            val lower = label.lowercase(Locale.ROOT)
            val practical = listOf("dh", "seminar hall", "experimental physiology", "haematology", "biochemistry – practical").any { lower.contains(it) }
            Session(time, label, subject, if (practical) "Practical" else "Theory")
        }
    }

    fun lowAttendanceToday(json: String, group: String, now: Date): List<String> {
        val records = try { JSONObject(json) } catch (_: Exception) { JSONObject() }
        val cal = Calendar.getInstance().apply { time = now }
        val day = weekdays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        val todaySessions = sessions(day, group)
        val counts = mutableMapOf<String, Count>()
        val keys = records.keys()
        while (keys.hasNext()) {
            val dateKey = keys.next()
            val dayCal = Calendar.getInstance().apply {
                time = try { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: now } catch (_: Exception) { now }
            }
            val recordDay = weekdays[dayCal.get(Calendar.DAY_OF_WEEK) - 1]
            val daySessions = sessions(recordDay, group)
            val statuses = try { records.getJSONObject(dateKey) } catch (_: Exception) { JSONObject() }
            daySessions.forEachIndexed { index, session ->
                val status = statuses.optString(index.toString(), "unmarked")
                val key = "${session.subject}|${session.type}"
                val count = counts.getOrPut(key) { Count() }
                when (status) {
                    "present" -> { count.present++; count.working++ }
                    "absent" -> count.working++
                    "mass" -> if (session.subject != "Biochemistry") count.working++
                }
            }
        }
        val result = mutableListOf<String>()
        todaySessions.forEach { session ->
            val key = "${session.subject}|${session.type}"
            val count = counts[key] ?: Count()
            if (count.working > 0) {
                val percent = (count.present * 100.0 / count.working).roundToInt()
                val limit = if (session.type == "Theory") 75 else 80
                if (percent < limit) result.add("${session.label}: $percent% (needs $limit%)")
            }
        }
        return result.distinct()
    }
}
