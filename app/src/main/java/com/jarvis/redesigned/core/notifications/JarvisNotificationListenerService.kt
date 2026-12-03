package com.jarvis.redesigned.core.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SmartNotificationItem(
    val key: String,
    val appPackage: String,
    val title: String,
    val text: String,
    val timestamp: Long
)

object NotificationStore {
    private val _items = MutableStateFlow<List<SmartNotificationItem>>(emptyList())
    val items: StateFlow<List<SmartNotificationItem>> = _items.asStateFlow()

    fun addOrUpdate(item: SmartNotificationItem) {
        val filtered = _items.value.filterNot { it.key == item.key }
        _items.value = (listOf(item) + filtered).take(25)
    }

    fun remove(key: String) {
        _items.value = _items.value.filterNot { it.key == key }
    }

    fun replaceAll(items: List<SmartNotificationItem>) {
        _items.value = items.take(25)
    }

    fun clear() {
        _items.value = emptyList()
    }

    fun formatSummary(limit: Int = 5): String {
        val current = _items.value
        if (current.isEmpty()) return "No unread smart notifications captured."
        return buildString {
            appendLine("${current.size} recent notification(s):")
            current.take(limit).forEach { n ->
                val shortPkg = n.appPackage.substringAfterLast('.')
                appendLine("• [$shortPkg] ${n.title}: ${n.text.take(90)}")
            }
        }.trim()
    }
}

class JarvisNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val parsed = active.mapNotNull { toSmartItem(it) }
        NotificationStore.replaceAll(parsed)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val item = toSmartItem(sbn) ?: return
        NotificationStore.addOrUpdate(item)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        NotificationStore.remove(sbn.key)
    }

    private fun toSmartItem(sbn: StatusBarNotification): SmartNotificationItem? {
        if (sbn.packageName == packageName) return null
        if (sbn.isOngoing) return null

        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return null

        // Redact likely OTP / verification codes for user privacy
        val lower = "$title $text".lowercase()
        val safeText = if (lower.contains("otp") || lower.contains("verification code") || lower.contains("password")) {
            "[Sensitive code redacted by JARVIS]"
        } else {
            text
        }

        return SmartNotificationItem(
            key = sbn.key,
            appPackage = sbn.packageName,
            title = title.ifEmpty { sbn.packageName.substringAfterLast('.') },
            text = safeText,
            timestamp = sbn.postTime
        )
    }
}
