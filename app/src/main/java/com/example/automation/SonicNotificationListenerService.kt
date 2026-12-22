package com.example.automation

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationPreview(
    val packageName: String,
    val title: String,
    val text: String,
    val postedAt: Long
)

/**
 * Optional user-authorized NotificationListenerService so SONIC AI can read incoming
 * WhatsApp or call notification summaries when explicitly requested.
 */
class SonicNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val preview = NotificationPreview(
            packageName = pkg,
            title = title,
            text = text,
            postedAt = sbn.postTime
        )
        val updated = (listOf(preview) + _recentNotifications.value).take(20)
        _recentNotifications.value = updated
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _recentNotifications = MutableStateFlow<List<NotificationPreview>>(emptyList())
        val recentNotifications: StateFlow<List<NotificationPreview>> = _recentNotifications.asStateFlow()

        fun clearPreviews() {
            _recentNotifications.value = emptyList()
        }
    }
}
