package com.lobsterremote.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.os.Build

class LobsterAccessibilityService : AccessibilityService() {

    private var remoteService: RemoteService? = null

    companion object {
        private var instance: LobsterAccessibilityService? = null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Notify RemoteService that we're connected
        RemoteService::class.java.let { clazz ->
            try {
                val field = clazz.getDeclaredField("accessibilityService")
                field.isAccessible = true
                field.set(null, this)
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Could be used for monitoring
    }

    override fun onInterrupt() {
        // Service interrupted
    }

    fun performTap(x: Int, y: Int) {
        val accessibilityNodeInfo = createDummyNode()
        
        // Use gingerbread API for tap simulation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // For Android 7+, use performAction with ACTION_CLICK at coordinates
            // This is limited, so we use a different approach
        }

        // Simulate tap via root node
        val rootNode = rootInActiveWindow
        if (rootNode != null) {
            try {
                // Find clickable element at coordinates and click it
                val nodeAtPoint = findNodeAtPoint(rootNode, x, y)
                if (nodeAtPoint != null && nodeAtPoint.isClickable) {
                    nodeAtPoint.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    nodeAtPoint.recycle()
                } else if (nodeAtPoint != null) {
                    // Try to click parent
                    var parent = nodeAtPoint.parent
                    while (parent != null) {
                        if (parent.isClickable) {
                            parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            parent.recycle()
                            break
                        }
                        parent = parent.parent
                    }
                    nodeAtPoint.recycle()
                }
                rootNode.recycle()
            } catch (e: Exception) {
                // Fallback: dispatch tap via input
                dispatchTap(x, y)
            }
        } else {
            dispatchTap(x, y)
        }
    }

    private fun dispatchTap(x: Int, y: Int) {
        // Use MotionEvent to simulate tap
        val motionEvent = MotionEvent.obtain(
            android.os.SystemClock.uptimeMillis(),
            android.os.SystemClock.uptimeMillis(),
            MotionEvent.ACTION_DOWN,
            x.toFloat(),
            y.toFloat(),
            0
        )
        dispatchMotionEvent(motionEvent)

        val motionEventUp = MotionEvent.obtain(
            android.os.SystemClock.uptimeMillis(),
            android.os.SystemClock.uptimeMillis(),
            MotionEvent.ACTION_UP,
            x.toFloat(),
            y.toFloat(),
            0
        )
        dispatchMotionEvent(motionEventUp)
    }

    private fun dispatchMotionEvent(event: MotionEvent) {
        try {
            val cls = AccessibilityService::class.java
            val method = cls.getMethod("dispatchMotionEvent", MotionEvent::class.java)
            method.invoke(this, event)
        } catch (e: Exception) {
            // API not available, try instrumentation
        }
    }

    fun performType(text: String) {
        // Use input method to type text
        try {
            val inputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            
            // For Android 11+, use setInputMethod
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Try to use clipboard or accessibility node to paste
                val rootNode = rootInActiveWindow
                if (rootNode != null) {
                    val focusedNode = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    if (focusedNode != null) {
                        val arguments = android.os.Bundle()
                        arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                        focusedNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
                        focusedNode.recycle()
                        rootNode.recycle()
                        return
                    }
                    rootNode.recycle()
                }
            }

            // Fallback: use clipboard to paste text
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("input", text)
            clipboard.setPrimaryClip(clip)

            // Paste in focused node
            val rootNode = rootInActiveWindow
            if (rootNode != null) {
                val focusedNode = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focusedNode != null) {
                    focusedNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    focusedNode.recycle()
                }
                rootNode.recycle()
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    fun performScroll(direction: String) {
        val rootNode = rootInActiveWindow ?: return

        try {
            val action = when (direction.lowercase()) {
                "up" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD.getId()
                "down" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()
                "left" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId()
                "right" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId()
                else -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()
            }

            // Find scrollable node and scroll
            val scrollableNodes = findScrollableNodes(rootNode)
            if (scrollableNodes.isNotEmpty()) {
                scrollableNodes[0].performAction(action)
                scrollableNodes[0].recycle()
            } else {
                rootNode.performAction(action)
            }
        } finally {
            rootNode.recycle()
        }
    }

    private fun findNodeAtPoint(root: AccessibilityNodeInfo, x: Int, y: Int): AccessibilityNodeInfo? {
        val win = windows
        for (window in getWindowsCompat()) {
            val bounds = Rect()
            window.getBoundsInScreen(bounds)
            if (bounds.contains(x, y)) {
                // Search in this window
            }
        }
        
        // Search in root node
        return findNodeAtPointRecursive(root, x, y)
    }

    private fun findNodeAtPointRecursive(node: AccessibilityNodeInfo, x: Int, y: Int): AccessibilityNodeInfo? {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        
        if (!bounds.contains(x, y)) return null

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                val result = findNodeAtPointRecursive(child, x, y)
                if (result != null) {
                    node.recycle()
                    return result
                }
                child.recycle()
            }
        }

        node.recycle()
        return AccessibilityNodeInfo.obtain(node)
    }

    private fun findScrollableNodes(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        
        if (node.isScrollable) {
            result.add(AccessibilityNodeInfo.obtain(node))
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                result.addAll(findScrollableNodes(child))
                child.recycle()
            }
        }

        return result
    }

    private fun createDummyNode(): AccessibilityNodeInfo? = null

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun getWindowsCompat(): List<AccessibilityWindowInfo> {
        return windows
    }
}