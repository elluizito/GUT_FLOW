package com.example.util

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CalendarIntegrationHelper {

    /**
     * Dispatches an Android system Intent to insert an event directly into Google Calendar.
     * This requires zero OAuth approval, zero server credentials, and works natively
     * with any Google Account configured on the user's Android phone.
     */
    fun insertEventIntoCalendar(
        context: Context,
        title: String,
        description: String,
        startDateTime: LocalDateTime = LocalDateTime.now().plusHours(1),
        durationMinutes: Long = 60
    ): Boolean {
        val startMillis = startDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMillis = startDateTime.plusMinutes(durationMinutes).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            putExtra(CalendarContract.Events.TITLE, "[GUTFlow] $title")
            putExtra(CalendarContract.Events.DESCRIPTION, "$description\n\nPriorizado via GUTFlow (Matriz GUT)")
            putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_BUSY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        return try {
            context.startActivity(intent)
            Toast.makeText(context, "Abrindo Google Calendar...", Toast.LENGTH_SHORT).show()
            true
        } catch (e: Exception) {
            Toast.makeText(context, "Aplicativo de Calendário não encontrado.", Toast.LENGTH_LONG).show()
            false
        }
    }
}
