package com.example.cbtaimod

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlin.concurrent.thread

class UniversalAccessibilityService : AccessibilityService() {

    private var isAutoLoopRunning = false
    var currentSpeedMs = 300L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun scanScreenAndAnswer(onResult: (String) -> Unit) {
        val root = getTargetRootNode()
        if (root == null) {
            onResult("GAGAL: Target tidak ditemukan.")
            return
        }

        val clicked = executeClick(root)
        if (clicked) {
            onResult("SUKSES: Jawaban dipilih.")
        } else {
            onResult("GAGAL: Opsi A/B/C/D tidak ketemu.")
        }
    }

    fun startAutoAnswerLoop(onUpdate: (String, Int) -> Unit) {
        if (isAutoLoopRunning) return
        isAutoLoopRunning = true
        
        thread {
            var count = 0
            while (isAutoLoopRunning && count < 30) {
                val root = getTargetRootNode()
                if (root != null) {
                    val clicked = executeClick(root)
                    if (clicked) {
                        count++
                        onUpdate("Auto: Soal $count", count)
                        Thread.sleep(currentSpeedMs)
                        clickNextButton(root)
                        Thread.sleep(1000)
                    } else {
                        onUpdate("Mencari soal...", count)
                        clickNextButton(root)
                        Thread.sleep(1000)
                    }
                } else {
                    Thread.sleep(1000)
                }
            }
            isAutoLoopRunning = false
            onUpdate("Auto selesai.", count)
        }
    }

    fun stopAutoAnswerLoop() {
        isAutoLoopRunning = false
    }

    private fun getTargetRootNode(): AccessibilityNodeInfo? {
        val windows = windows
        if (windows != null) {
            for (window in windows) {
                if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                    val root = window.root
                    if (root != null && root.packageName != packageName) return root
                }
            }
        }
        return rootInActiveWindow
    }

    // Logika klik langsung tanpa ngejelasin
    private fun executeClick(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        
        val text = node.text?.toString()?.trim()?.lowercase() ?: ""
        
        // Cek apakah teks diawali dengan "a.", "b.", "c.", "d.", "e." atau cuma "a", "b", dll
        val isOption = text.startsWith("a.") || text.startsWith("b.") || text.startsWith("c.") || text.startsWith("d.") || text.startsWith("e.") ||
                       text == "a" || text == "b" || text == "c" || text == "d" || text == "e"

        if (isOption && node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return true
        }

        // Kalau teksnya opsi tapi nggak clickable, cari parent-nya yang clickable
        if (isOption && !node.isClickable) {
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable) {
                    parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    return true
                }
                parent = parent.parent
            }
        }

        // Scan ke bawah (children)
        for (i in 0 until node.childCount) {
            if (executeClick(node.getChild(i))) return true
        }
        
        return false
    }

    private fun clickNextButton(root: AccessibilityNodeInfo) {
        val keywords = listOf("Lanjutkan", "Next", "Berikutnya", "Selanjutnya", "Next Question")
        for (kw in keywords) {
            val nodes = root.findAccessibilityNodeInfosByText(kw)
            for (node in nodes) {
                var parent = node.parent
                while (parent != null) {
                    if (parent.isClickable) {
                        parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return
                    }
                    parent = parent.parent
                }
            }
        }
    }

    companion object {
        var instance: UniversalAccessibilityService? = null
    }
}
