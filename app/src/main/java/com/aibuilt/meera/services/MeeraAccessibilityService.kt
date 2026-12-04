package com.aibuilt.meera.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class MeeraAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: MeeraAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun global(action: Int) = performGlobalAction(action)

    fun pressBack(): Boolean = global(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = global(GLOBAL_ACTION_HOME)
    fun pressRecents(): Boolean = global(GLOBAL_ACTION_RECENTS)
    fun lock(): Boolean = global(GLOBAL_ACTION_LOCK_SCREEN)
    fun screenshot(): Boolean = global(GLOBAL_ACTION_TAKE_SCREENSHOT)

    fun tap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun typeText(text: String): Boolean {
        val root: AccessibilityNodeInfo = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
}
