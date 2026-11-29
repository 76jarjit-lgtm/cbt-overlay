package com.example.cbtaimod

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlin.concurrent.thread
import kotlin.random.Random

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
            onResult("GAGAL: Layar target tidak ditemukan.")
            return
        }

        val clicked = executeRandomClick(root)
        if (clicked) {
            onResult("SUKSES: Ketukan fisik berhasil dikirim.")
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
                    val clicked = executeRandomClick(root)
                    if (clicked) {
                        count++
                        onUpdate("Auto: Soal $count terjawab", count)
                        
                        // Tunggu jawaban ke-render dulu sebelum klik Next
                        Thread.sleep(currentSpeedMs)
                        clickNextButton(root)
                        Thread.sleep(1500) // Jeda load halaman berikutnya
                    } else {
                        onUpdate("Mencari opsi jawaban...", count)
                        Thread.sleep(1000)
                    }
                } else {
                    Thread.sleep(1000)
                }
            }
            isAutoLoopRunning = false
            onUpdate("Auto selesai/dihentikan.", count)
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

    // Eksekusi Ketukan Fisik (Tap)
    private fun executeRandomClick(node: AccessibilityNodeInfo?): Boolean {
        val listOptions = mutableListOf<AccessibilityNodeInfo>()
        findOptionsDeep(node, listOptions)

        if (listOptions.isNotEmpty()) {
            val randomNode = listOptions[Random.nextInt(listOptions.size)]
            val rect = Rect()
            randomNode.getBoundsInScreen(rect)
            
            // Pastiin ukurannya masuk akal (bukan 0)
            if (rect.width() > 0 && rect.height() > 0) {
                performPhysicalTap(rect.centerX().toFloat(), rect.centerY().toFloat())
                return true
            }
        }
        return false
    }

    private fun findOptionsDeep(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        
        val text = node.text?.toString()?.trim()?.lowercase() ?: ""
        
        // Regex nangkep "a.", "b.", "c.", "d.", "e." atau "a", "b", dll
        val isOption = text.matches(Regex("^[a-e][\\.\\)]?.*$")) || text == "a" || text == "b" || text == "c" || text == "d" || text == "e"
        
        if (isOption) {
            // Cek apakah node ini atau parent-nya bisa diklik
            var current: AccessibilityNodeInfo? = node
            var isClickable = false
            while (current != null) {
                if (current.isClickable) {
                    isClickable = true
                    break
                }
                current = current.parent
            }
            // Kalo nggak clickable pun, asal posisinya di layar, kita tetep tap koordinatnya
            if (!list.contains(node)) {
                list.add(node)
            }
        }
        
        for (i in 0 until node.childCount) {
            findOptionsDeep(node.getChild(i), list)
        }
    }

    // INI KUNCINYA: Nembak layar pake koordinat X Y, bukan ACTION_CLICK
    private fun performPhysicalTap(x: Float, y: Float) {
        val path = Path()
        path.moveTo(x, y)
        val gestureBuilder = GestureDescription.Builder()
        // Stroke duration 50ms (ketukan cepat)
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 50))
        dispatchGesture(gestureBuilder.build(), null, null)
    }

    private fun clickNextButton(root: AccessibilityNodeInfo) {
        val keywords = listOf("Lanjutkan", "Next", "Berikutnya", "Selanjutnya")
        for (kw in keywords) {
            val nodes = root.findAccessibilityNodeInfosByText(kw)
            for (node in nodes) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0) {
                    performPhysicalTap(rect.centerX().toFloat(), rect.centerY().toFloat())
                    return
                }
            }
        }
    }

    companion object {
        var instance: UniversalAccessibilityService? = null
    }
}
