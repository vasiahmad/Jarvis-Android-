package com.jarvis.assistant

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager

class JarvisAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_RUN_TASK = "com.jarvis.assistant.RUN_TASK"
        const val EXTRA_TASK = "task"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var task = ""
    private var stage = 0
    private var lastActionAt = 0L

    private val taskReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            task = intent?.getStringExtra(EXTRA_TASK).orEmpty()
            stage = 0
            handler.postDelayed({ advanceTask() }, 900)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(ACTION_RUN_TASK)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(taskReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(taskReceiver, filter)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (task.isNotBlank()) handler.postDelayed({ advanceTask() }, 500)
    }

    override fun onInterrupt() { task = "" }

    private fun advanceTask() {
        if (task != "subscribe_mrbeast") return
        val root = rootInActiveWindow ?: return
        val now = System.currentTimeMillis()
        if (now - lastActionAt < 700) return

        when (stage) {
            0 -> {
                val search = findClickable(root, listOf("Search", "Search YouTube", "खोजें", "खोज"))
                if (search != null) {
                    search.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    stage = 1
                    lastActionAt = now
                } else {
                    // Search icon may be exposed by its resource id rather than label.
                    val byId = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/menu_item_1").firstOrNull()
                    if (byId != null) {
                        byId.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        stage = 1
                        lastActionAt = now
                    }
                }
            }
            1 -> {
                val field = findEditText(root)
                if (field != null) {
                    field.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                    val args = android.os.Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "MrBeast")
                    }
                    field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                    field.performAction(AccessibilityNodeInfo.ACTION_IME_ENTER)
                    stage = 2
                    lastActionAt = now
                }
            }
            2 -> {
                val result = findClickable(root, listOf("MrBeast"))
                if (result != null) {
                    result.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    stage = 3
                    lastActionAt = now
                }
            }
            3 -> {
                val subscribe = findClickable(root, listOf("Subscribe", "सब्सक्राइब"))
                if (subscribe != null) {
                    subscribe.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    task = ""
                }
            }
        }
    }

    private fun findEditText(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.className?.toString()?.contains("EditText") == true && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) findEditText(node.getChild(i) ?: continue)?.let { return it }
        return null
    }

    private fun findClickable(root: AccessibilityNodeInfo, labels: List<String>): AccessibilityNodeInfo? {
        for (label in labels) {
            val matches = root.findAccessibilityNodeInfosByText(label)
            val node = matches.firstOrNull { it.isVisibleToUser && (it.isClickable || it.parent?.isClickable == true) }
            if (node != null) return if (node.isClickable) node else node.parent
        }
        return null
    }
}