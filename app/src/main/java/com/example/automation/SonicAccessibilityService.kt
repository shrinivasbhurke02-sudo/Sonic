package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.ScreenElement
import com.example.data.ScreenSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

/**
 * User-authorized AccessibilityService enabling SONIC AI to read visible screen text,
 * identify controls, tap buttons, scroll, type into focused fields, navigate globally,
 * and capture screenshots (Android 11+).
 */
class SonicAccessibilityService : AccessibilityService() {

    private var lastPackage: String = ""
    private var lastTitle: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) lastPackage = pkg
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            lastTitle = event.text.joinToString(" ").trim()
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        _isConnected.value = false
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    fun captureSnapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val elements = mutableListOf<ScreenElement>()
        collectNodes(root, elements, 0)
        return ScreenSnapshot(
            packageName = root.packageName?.toString().orEmpty().ifBlank { lastPackage },
            windowTitle = lastTitle,
            elements = elements
        ).also { _latestSnapshot.value = it }
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        output: MutableList<ScreenElement>,
        depth: Int
    ) {
        if (node == null || depth > 14 || output.size >= 140) return
        val text = node.text?.toString().orEmpty().trim()
        val desc = node.contentDescription?.toString().orEmpty().trim()
        val cls = node.className?.toString().orEmpty()
        val viewId = node.viewIdResourceName.orEmpty()
        if (text.isNotBlank() || desc.isNotBlank() || node.isClickable || node.isEditable) {
            output.add(
                ScreenElement(
                    text = text,
                    contentDescription = desc,
                    className = cls.substringAfterLast('.'),
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    viewId = viewId.substringAfterLast('/')
                )
            )
        }
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), output, depth + 1)
        }
    }

    fun clickByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findMatchingNode(root, query.lowercase()) ?: return false
        var current: AccessibilityNodeInfo? = target
        while (current != null) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
        }
        return false
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo?, lowerQuery: String): AccessibilityNodeInfo? {
        node ?: return null
        val text = node.text?.toString().orEmpty().lowercase()
        val desc = node.contentDescription?.toString().orEmpty().lowercase()
        if ((text.isNotBlank() && lowerQuery in text) || (desc.isNotBlank() && lowerQuery in desc)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findMatchingNode(node.getChild(i), lowerQuery)
            if (found != null) return found
        }
        return null
    }

    fun typeIntoFocusedOrFirstInput(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val input = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findFirstEditable(root)
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        node ?: return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstEditable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findFirstScrollable(root) ?: return performSwipe(forward)
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollable.performAction(action)
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        node ?: return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findFirstScrollable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun performSwipe(scrollDown: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.5f
        val startY = dm.heightPixels * if (scrollDown) 0.72f else 0.30f
        val endY = dm.heightPixels * if (scrollDown) 0.28f else 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performNavHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun performNavBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performLockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun captureScreenshotBitmap(onResult: (Result<Bitmap>) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onResult(Result.failure(UnsupportedOperationException("Accessibility screenshot requires Android 11+.")))
            return
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            Executors.newSingleThreadExecutor(),
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hardwareBuffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    val wrapped = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
                    val copy = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                    hardwareBuffer.close()
                    if (copy != null) {
                        onResult(Result.success(copy))
                    } else {
                        onResult(Result.failure(IllegalStateException("Could not decode captured screenshot.")))
                    }
                }

                override fun onFailure(errorCode: Int) {
                    onResult(Result.failure(IllegalStateException("Screenshot capture failed (code $errorCode).")))
                }
            }
        )
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<SonicAccessibilityService>? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _latestSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
        val latestSnapshot: StateFlow<ScreenSnapshot?> = _latestSnapshot.asStateFlow()

        fun getInstance(): SonicAccessibilityService? = instanceRef?.get()
    }
}
