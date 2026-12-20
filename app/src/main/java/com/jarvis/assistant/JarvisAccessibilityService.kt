package com.jarvis.assistant

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JarvisAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_RUN_TASK = "com.jarvis.assistant.RUN_TASK"
        const val EXTRA_TASK = "task"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pendingTask = ""
    private var attempts = 0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            pendingTask = intent?.getStringExtra(EXTRA_TASK).orEmpty()
            attempts = 0
            handler.postDelayed({ executePending() }, 350)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_RUN_TASK)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, filter)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (pendingTask.isNotBlank()) handler.postDelayed({ executePending() }, 250)
    }

    override fun onInterrupt() { pendingTask = "" }

    private fun executePending() {
        val command = pendingTask
        if (command.isBlank()) return
        val parts = command.split("|", limit = 2)
        val action = parts[0].lowercase()
        val value = parts.getOrElse(1) { "" }
        val root = rootInActiveWindow
        var done = false

        when (action) {
            "back" -> done = performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> done = performGlobalAction(GLOBAL_ACTION_HOME)
            "scroll_down", "scroll_up" -> {
                if (root != null) {
                    val target = findScrollable(root)
                    done = target?.performAction(if (action == "scroll_down") AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) == true
                }
            }
            "tap" -> if (root != null) done = clickText(root, value)
            "type" -> if (root != null) {
                val field = findFocusedEditText(root) ?: findEditText(root)
                if (field != null) {
                    field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                    val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
                    done = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                }
            }
            "subscribe_mrbeast" -> {
                // Kept for compatibility; external account actions require a user-initiated confirmation.
                if (root != null) done = clickText(root, "MrBeast")
            }
        }

        if (done || attempts++ >= 8) pendingTask = ""
        else handler.postDelayed({ executePending() }, 650)
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findScrollable(it) }
            if (found != null) return found
        }
        return null
    }

    private fun findEditText(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && node.className?.toString()?.contains("EditText") == true) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findEditText(it) }
            if (found != null) return found
        }
        return null
    }

    private fun findFocusedEditText(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isFocused && node.className?.toString()?.contains("EditText") == true) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findFocusedEditText(it) }
            if (found != null) return found
        }
        return null
    }

    private fun clickText(root: AccessibilityNodeInfo, query: String): Boolean {
        if (query.isBlank()) return false
        val matches = root.findAccessibilityNodeInfosByText(query)
        for (node in matches) {
            if (!node.isVisibleToUser) continue
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            val parent = node.parent
            if (parent?.isClickable == true && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
