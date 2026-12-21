package com.example.adskipper

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class SkipNavService : AccessibilityService() {

    private var lastClickMs = 0L
    private val clickCooldownMs = 1500L

    private val skipPhrases = listOf(
        "skip ad",
        "skip ads",
        "skip"
    )

    private val allowedPackages = setOf(
        "com.google.android.apps.youtube.music",
        "com.google.android.youtube"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg !in allowedPackages) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastClickMs < clickCooldownMs) return

        val root = rootInActiveWindow ?: return
        val target = findClickableSkipNode(root) ?: return

        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            lastClickMs = now
            incrementSkipCount()
            Log.d("SkipNavService", "Clicked skip button in $pkg")
        }
    }


    private fun findClickableSkipNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it) }
        }.trim().lowercase()

        val matchesSkip = skipPhrases.any { phrase ->
            label == phrase || label.startsWith("$phrase ")
        }

        if (matchesSkip) {
            return ascendToClickable(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findClickableSkipNode(child)
            if (match != null) return match
        }
        return null
    }

    private fun ascendToClickable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 4) {
            if (current.isClickable && current.isEnabled) return current
            current = current.parent
            hops++
        }
        return null
    }

    private fun incrementSkipCount() {
        val prefs = getSharedPreferences("skip_prefs", Context.MODE_PRIVATE)
        val count = prefs.getInt("skip_count", 0) + 1
        prefs.edit().putInt("skip_count", count).apply()
    }

    override fun onInterrupt() = Unit
}
