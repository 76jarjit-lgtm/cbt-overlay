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
            onResult("GAGAL: Target layar tidak ditemukan. Cek izin Aksesibilitas.")
            return
        }

        val foundOptions = mutableListOf<String>()
        findOptionsDeep(root, foundOptions)

        if (foundOptions.isEmpty()) {
            onResult("AI BUTA: WebView mengunci teks. (Teks tidak terbaca)")
        } else {
            onResult("AI SUKSES: Menemukan opsi -> ${foundOptions.joinToString(", ")}")
            clickFirstOption(root)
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
                    val clicked = clickFirstOption(root)
                    if (clicked) {
                        count++
                        onUpdate("Menjawab soal ke-$count...", count)
                        Thread.sleep(currentSpeedMs)
                        
                        // Klik Lanjutkan setelah jawab
                        clickNextButton(root)
                        Thread.sleep(1000) // Jeda load halaman berikutnya
                    } else {
                        onUpdate("Opsi tidak ditemukan. Coba klik Next...", count)
                        clickNextButton(root)
                        Thread.sleep(1000)
                    }
                } else {
                    onUpdate("Layar target hilang...", count)
                    Thread.sleep(1000)
                }
            }
            isAutoLoopRunning = false
            onUpdate("Auto selesai / berhenti.", count)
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
                    if (root != null && root.packageName != packageName) {
                        return root
                    }
                }
            }
        }
        return rootInActiveWindow
    }

    // Deep scan buat nembus WebView (ngecek text & contentDescription)
    private fun findOptionsDeep(node: AccessibilityNodeInfo?, options: MutableList<String>) {
        if (node == null) return
        
        val text = node.text?.toString()?.trim() ?: ""
        val desc = node.contentDescription?.toString()?.trim() ?: ""
        
        val regex = Regex("^[A-Ea-e][\\.\\)]?\\s*.*$")
        if (node.isClickable) {
            if (regex.matches(text) || regex.matches(desc) || 
                node.className.contains("Radio") || node.className.contains("Check")) {
                options.add(text.ifEmpty { desc })
            }
        }
        
        for (i in 0 until node.childCount) {
            findOptionsDeep(node.getChild(i), options)
        }
    }

    private fun clickFirstOption(root: AccessibilityNodeInfo): Boolean {
        // Prioritas 1: Cari text A-E via findAccessibilityNodeInfosByText
        val options = listOf("A", "B", "C", "D", "E")
        for (opt in options) {
            val nodes = root.findAccessibilityNodeInfosByText(opt)
            for (node in nodes) {
                var parent = node.parent
                while (parent != null) {
                    if (parent.isClickable) {
                        parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return true
                    }
                    parent = parent.parent
                }
            }
        }

        // Prioritas 2: Traverse manual kalau findAccessibility gagal (WebView)
        val radioNodes = mutableListOf<AccessibilityNodeInfo>()
        findClickableRadios(root, radioNodes)
        if (radioNodes.isNotEmpty()) {
            radioNodes[0].performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return true
        }

        return false
    }

    private fun findClickableRadios(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        if (node.isClickable && (node.className.contains("Radio") || node.className.contains("Check"))) {
            list.add(node)
        }
        for (i in 0 until node.childCount) {
            findClickableRadios(node.getChild(i), list)
        }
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
