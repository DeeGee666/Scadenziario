package com.example.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.domain.CalendarEventSpec
import com.example.domain.CalendarEventSpecBuilder
import com.example.domain.DeadlineFilterAndSort
import com.example.domain.DeviceCalendar
import com.example.domain.Ricorrenza
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class DeviceCalendarRepository(
    private val context: Context,
) {
    fun hasCalendarPermissions(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_CALENDAR,
            ) == PackageManager.PERMISSION_GRANTED

    suspend fun queryWritableCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) return@withContext emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val result = mutableListOf<DeviceCalendar>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_COLOR)
                val primaryIdx = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val displayName = cursor.getString(nameIdx).orEmpty()
                    val accountName = cursor.getString(accNameIdx).orEmpty()
                    val accountType = cursor.getString(accTypeIdx).orEmpty()
                    val color = if (colorIdx >= 0 && !cursor.isNull(colorIdx)) cursor.getInt(colorIdx) else 0
                    val isPrimary = primaryIdx >= 0 && !cursor.isNull(primaryIdx) && cursor.getInt(primaryIdx) == 1
                    result.add(
                        DeviceCalendar(
                            id = id,
                            displayName = displayName,
                            accountName = accountName,
                            accountType = accountType,
                            color = color,
                            isPrimary = isPrimary,
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        DeviceCalendar.sort(result)
    }

    suspend fun doesEventExist(eventId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasCalendarPermissions()) return@withContext false
        val projection = arrayOf(CalendarContract.Events._ID)
        val selection = "${CalendarContract.Events._ID} = ? AND " +
            "(${CalendarContract.Events.DELETED} IS NULL OR ${CalendarContract.Events.DELETED} = 0)"
        val args = arrayOf(eventId.toString())
        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun createEvent(calendarId: Long, spec: CalendarEventSpec): Result<Long> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermissions()) {
                return@withContext Result.failure(SecurityException("Calendar permissions not granted"))
            }
            try {
                val resolver = context.contentResolver
                val values = buildEventValues(spec = spec, calendarId = calendarId, forUpdate = false)
                val insertedUri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Calendar insert returned null"))
                val eventId = ContentUris.parseId(insertedUri)
                if (eventId <= 0L) {
                    return@withContext Result.failure(IllegalStateException("Invalid event ID: $eventId"))
                }
                replaceReminders(resolver, eventId, spec.reminderMinutes)
                Result.success(eventId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun updateEvent(eventId: Long, spec: CalendarEventSpec): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermissions()) {
                return@withContext Result.failure(SecurityException("Calendar permissions not granted"))
            }
            try {
                val resolver = context.contentResolver
                val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                val values = buildEventValues(spec = spec, calendarId = null, forUpdate = true)
                val updatedRows = resolver.update(eventUri, values, null, null)
                if (updatedRows <= 0) {
                    return@withContext Result.failure(IllegalStateException("Event $eventId not updated"))
                }
                replaceReminders(resolver, eventId, spec.reminderMinutes)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteEvent(eventId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermissions()) {
                return@withContext Result.failure(SecurityException("Calendar permissions not granted"))
            }
            try {
                val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
                context.contentResolver.delete(eventUri, null, null)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun buildEventValues(
        spec: CalendarEventSpec,
        calendarId: Long?,
        forUpdate: Boolean,
    ): ContentValues = ContentValues().apply {
        if (calendarId != null) {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
        }
        put(CalendarContract.Events.TITLE, spec.title)
        put(CalendarContract.Events.DESCRIPTION, spec.description)
        put(CalendarContract.Events.ALL_DAY, if (spec.allDay) 1 else 0)
        put(CalendarContract.Events.EVENT_TIMEZONE, spec.eventTimezone)
        put(CalendarContract.Events.DTSTART, spec.dtStartMillis)
        if (spec.duration != null) {
            put(CalendarContract.Events.DURATION, spec.duration)
            if (spec.rrule != null) {
                put(CalendarContract.Events.RRULE, spec.rrule)
            }
            if (forUpdate) {
                putNull(CalendarContract.Events.DTEND)
            }
        } else {
            put(CalendarContract.Events.DTEND, spec.dtEndMillis ?: spec.dtStartMillis)
            if (forUpdate) {
                putNull(CalendarContract.Events.DURATION)
                putNull(CalendarContract.Events.RRULE)
            }
        }
        put(CalendarContract.Events.HAS_ALARM, if (spec.reminderMinutes.isNotEmpty()) 1 else 0)
    }

    private fun replaceReminders(
        resolver: ContentResolver,
        eventId: Long,
        reminderMinutes: List<Int>,
    ) {
        try {
            resolver.delete(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(eventId.toString()),
            )
        } catch (_: Exception) {
            // Ignore cleanup failure and continue inserting current reminders.
        }

        val insertedMinutes = mutableSetOf<Int>()
        for (minutes in reminderMinutes) {
            if (!insertedMinutes.add(minutes)) continue
            val inserted = tryInsertReminder(resolver, eventId, minutes)
            if (!inserted && minutes < 0) {
                val fallback = CalendarEventSpecBuilder.SAME_DAY_FALLBACK_MINUTES
                if (insertedMinutes.add(fallback)) {
                    tryInsertReminder(resolver, eventId, fallback)
                }
            }
        }
    }

    private fun tryInsertReminder(
        resolver: ContentResolver,
        eventId: Long,
        minutes: Int,
    ): Boolean = try {
        val values = ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, eventId)
            put(CalendarContract.Reminders.MINUTES, minutes)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
        }
        resolver.insert(CalendarContract.Reminders.CONTENT_URI, values) != null
    } catch (_: Exception) {
        false
    }

    companion object {
        fun buildActionInsertIntent(
            rawName: String,
            date: LocalDate?,
            categoryLabel: String,
            rawNote: String,
            ricorrenza: Ricorrenza,
        ): Intent {
            val cleanName = DeadlineFilterAndSort.sanitizeName(rawName)
            val cleanNote = DeadlineFilterAndSort.sanitizeNote(rawNote)
            val title = if (cleanName.isNotEmpty()) {
                CalendarEventSpecBuilder.buildTitle(cleanName)
            } else {
                ""
            }
            val description = CalendarEventSpecBuilder.buildDescription(categoryLabel, cleanNote)

            return Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                if (title.isNotEmpty()) {
                    putExtra(CalendarContract.Events.TITLE, title)
                }
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                putExtra(CalendarContract.Events.ALL_DAY, true)
                putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                if (date != null) {
                    val (startMillis, endMillis) = CalendarEventSpecBuilder.allDayUtcMillis(date)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                }
                CalendarEventSpecBuilder.rruleFor(ricorrenza)?.let { rrule ->
                    putExtra(CalendarContract.Events.RRULE, rrule)
                }
            }
        }
    }
}
