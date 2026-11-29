package com.example.cbtaimod

import android.accessibilityservice.AccessibilityService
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
            onResult("SUKSES: Jawaban berhasil dipilih.")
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
                        Thread.sleep(currentSpeedMs)
                        
                        // Coba klik Next/Lanjutkan
                        clickNextButton(root)
                        Thread.sleep(800) // Jeda nunggu loading soal baru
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

    // NGACAK PILIHAN (Biar gak selalu A)
    private fun executeRandomClick(node: AccessibilityNodeInfo?): Boolean {
        val listOptions = mutableListOf<AccessibilityNodeInfo>()
        findOptionsDeep(node, listOptions)

        if (listOptions.isNotEmpty()) {
            // Ambil salah satu secara acak dari list opsi yang ada
            val randomNode = listOptions[Random.nextInt(listOptions.size)]
            
            // Klik parent-nya kalau dia nggak clickable
            if (randomNode.isClickable) {
                randomNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return true
            } else {
                var parent = randomNode.parent
                while (parent != null) {
                    if (parent.isClickable) {
                        parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return true
                    }
                    parent = parent.parent
                }
            }
        }
        return false
    }

    private fun findOptionsDeep(node: AccessibilityNodeInfo?, list: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        
        val text = node.text?.toString()?.trim()?.lowercase() ?: ""
        
        // Cek apakah teks diawali A., B., C., D., E. atau persis A, B, C
        val isOption = text.matches(Regex("^[a-e][\\.\\)]?.*$")) || text == "a" || text == "b" || text == "c" || text == "d" || text == "e"
        
        if (isOption) {
            // Cek apakah node ini clickable ATAU punya parent clickable
            var current: AccessibilityNodeInfo? = node
            var isClickable = false
            while (current != null) {
                if (current.isClickable) {
                    isClickable = true
                    break
                }
                current = current.parent
            }
            if (isClickable && !list.contains(node)) {
                list.add(node)
            }
        }
        
        for (i in 0 until node.childCount) {
            findOptionsDeep(node.getChild(i), list)
        }
    }

    private fun clickNextButton(root: AccessibilityNodeInfo) {
        val keywords = listOf("Lanjutkan", "Next", "Berikutnya", "Selanjutnya")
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
