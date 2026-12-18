package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scadenze_promemoria_prefs",
)

class ReminderPreferencesStore(
    private val context: Context,
) {
    private object Keys {
        val SENT_NOTIFICATIONS = stringSetPreferencesKey("sent_notifications")
        val PERMISSION_REQUESTED = booleanPreferencesKey("notification_permission_requested")
        val BANNER_DISMISSED = booleanPreferencesKey("notification_banner_dismissed")
        val DEFAULT_CALENDAR_ID = longPreferencesKey("default_calendar_id")
        val CALENDAR_SYNC_NOTICE_SHOWN = booleanPreferencesKey("calendar_sync_notice_shown")
    }

    val permissionRequestedFlow: Flow<Boolean> = context.reminderDataStore.data.map { prefs ->
        prefs[Keys.PERMISSION_REQUESTED] ?: false
    }

    val bannerDismissedFlow: Flow<Boolean> = context.reminderDataStore.data.map { prefs ->
        prefs[Keys.BANNER_DISMISSED] ?: false
    }

    val defaultCalendarIdFlow: Flow<Long?> = context.reminderDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_CALENDAR_ID]
    }

    suspend fun getSentNotificationRecords(): Set<String> =
        context.reminderDataStore.data.first()[Keys.SENT_NOTIFICATIONS] ?: emptySet()

    suspend fun setSentNotificationRecords(records: Set<String>) {
        context.reminderDataStore.edit { prefs ->
            prefs[Keys.SENT_NOTIFICATIONS] = records
        }
    }

    suspend fun isPermissionRequested(): Boolean =
        context.reminderDataStore.data.first()[Keys.PERMISSION_REQUESTED] ?: false

    suspend fun markPermissionRequested() {
        context.reminderDataStore.edit { prefs ->
            prefs[Keys.PERMISSION_REQUESTED] = true
        }
    }

    suspend fun setBannerDismissed(dismissed: Boolean) {
        context.reminderDataStore.edit { prefs ->
            prefs[Keys.BANNER_DISMISSED] = dismissed
        }
    }

    suspend fun getDefaultCalendarId(): Long? =
        context.reminderDataStore.data.first()[Keys.DEFAULT_CALENDAR_ID]

    suspend fun setDefaultCalendarId(calendarId: Long?) {
        context.reminderDataStore.edit { prefs ->
            if (calendarId == null) {
                prefs.remove(Keys.DEFAULT_CALENDAR_ID)
            } else {
                prefs[Keys.DEFAULT_CALENDAR_ID] = calendarId
            }
        }
    }

    suspend fun isCalendarSyncNoticeShown(): Boolean =
        context.reminderDataStore.data.first()[Keys.CALENDAR_SYNC_NOTICE_SHOWN] ?: false

    suspend fun markCalendarSyncNoticeShown() {
        context.reminderDataStore.edit { prefs ->
            prefs[Keys.CALENDAR_SYNC_NOTICE_SHOWN] = true
        }
    }
}
