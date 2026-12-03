package com.jarvis.redesigned.core.screen

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

data class ScreenContextSnapshot(
    val packageName: String = "",
    val extractedText: String = "",
    val capturedAt: Long = 0L
)

object ScreenContextStore {
    private var serviceRef: WeakReference<JarvisAccessibilityService>? = null

    private val _snapshot = MutableStateFlow(ScreenContextSnapshot())
    val snapshot: StateFlow<ScreenContextSnapshot> = _snapshot.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun attach(service: JarvisAccessibilityService) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    fun detach() {
        serviceRef = null
        _isConnected.value = false
    }

    fun updateSnapshot(snapshot: ScreenContextSnapshot) {
        _snapshot.value = snapshot
    }

    fun captureNow(): ScreenContextSnapshot? {
        val service = serviceRef?.get() ?: return null
        val captured = service.extractVisibleScreenText()
        if (captured != null) {
            _snapshot.value = captured
        }
        return captured
    }

    fun clear() {
        _snapshot.value = ScreenContextSnapshot()
    }
}

class JarvisAccessibilityService : AccessibilityService() {

    private var lastExternalPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenContextStore.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            lastExternalPackage = pkg
            // Lightweight passive snapshot only when window changes so switching back to JARVIS retains context
            if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                extractVisibleScreenText()?.let { ScreenContextStore.updateSnapshot(it) }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        ScreenContextStore.detach()
        super.onDestroy()
    }

    fun extractVisibleScreenText(): ScreenContextSnapshot? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString() ?: lastExternalPackage
        if (pkg == packageName) return ScreenContextStore.snapshot.value.takeIf { it.extractedText.isNotBlank() }

        val lines = LinkedHashSet<String>()
        collectSafeNodes(root, lines, depth = 0)
        val joined = lines.joinToString("\n").take(2800)

        return ScreenContextSnapshot(
            packageName = pkg,
            extractedText = joined,
            capturedAt = System.currentTimeMillis()
        )
    }

    private fun collectSafeNodes(node: AccessibilityNodeInfo?, out: MutableSet<String>, depth: Int) {
        if (node == null || depth > 14 || out.size >= 80) return
        if (node.isPassword) return // Strict privacy rule: never read password inputs

        val text = node.text?.toString()?.trim().orEmpty()
        if (text.length >= 2) {
            out.add(text.take(240))
        } else {
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (desc.length >= 3) out.add(desc.take(180))
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectSafeNodes(child, out, depth + 1)
        }
    }
}
