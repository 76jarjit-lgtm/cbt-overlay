package com.example.cbtaimod

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import kotlin.concurrent.thread

class UniversalAccessibilityService : AccessibilityService() {

    private var isAutoLoopRunning = false
    var currentSpeedMs = 300L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Toast.makeText(this, "AI Engine Aktif", Toast.LENGTH_SHORT).show()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    // Fungsi ambil layar yang bener (bukan overlay kita)
    private fun getTargetRootNode(): AccessibilityNodeInfo? {
        val windows = windows
        if (windows != null) {
            for (window in windows) {
                if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val root = window.root
                    if (root != null && root.packageName != packageName) {
                        return root
                    }
                }
            }
        }
        return rootInActiveWindow
    }

    fun scanScreenAndAnswer() {
        val root = getTargetRootNode()
        if (root == null) {
            Toast.makeText(this, "Target layar tidak ditemukan. Buka aplikasi ujian dulu.", Toast.LENGTH_LONG).show()
            return
        }
        executeClick(root)
    }

    fun startAutoAnswerLoop() {
        if (isAutoLoopRunning) return
        isAutoLoopRunning = true
        
        thread {
            while (isAutoLoopRunning) {
                val root = getTargetRootNode()
                if (root != null) {
                    val success = executeClick(root)
                    if (!success) {
                        // Kalau option gak ketemu, coba klik "Lanjutkan" atau tombol Next
                        clickNextButton(root)
                    }
                }
                Thread.sleep(currentSpeedMs)
            }
        }
    }

    fun stopAutoAnswerLoop() {
        isAutoLoopRunning = false
    }

    private fun executeClick(root: AccessibilityNodeInfo): Boolean {
        // Cari opsi A, B, C, D, E yang clickable
        val options = listOf("A", "B", "C", "D", "E")
        for (opt in options) {
            val nodes = root.findAccessibilityNodeInfosByText(opt)
            for (node in nodes) {
                var clickableParent = node.parent
                while (clickableParent != null) {
                    if (clickableParent.isClickable) {
                        clickableParent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        Log.d("CBT_AI", "Memilih opsi: $opt")
                        return true
                    }
                    clickableParent = clickableParent.parent
                }
            }
        }
        return false
    }

    private fun clickNextButton(root: AccessibilityNodeInfo) {
        val nextKeywords = listOf("Lanjutkan", "Next", "Berikutnya", "Selanjutnya")
        for (keyword in nextKeywords) {
            val nodes = root.findAccessibilityNodeInfosByText(keyword)
            for (node in nodes) {
                var clickableParent = node.parent
                while (clickableParent != null) {
                    if (clickableParent.isClickable) {
                        clickableParent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        Log.d("CBT_AI", "Klik tombol: $keyword")
                        return
                    }
                    clickableParent = clickableParent.parent
                }
            }
        }
    }

    companion object {
        var instance: UniversalAccessibilityService? = null
    }
}
