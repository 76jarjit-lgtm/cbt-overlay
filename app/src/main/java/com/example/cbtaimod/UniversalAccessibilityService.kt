package com.example.cbtaimod

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

class UniversalAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("CBT_AI", "Accessibility Service Connected")
        Toast.makeText(this, "AI Engine Aktif", Toast.LENGTH_SHORT).show()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Logic auto-scan background bisa ditaruh di sini
    }

    override fun onInterrupt() {}

    fun scanScreenAndAnswer() {
        val rootNode = rootInActiveWindow
        if (rootNode == null) {
            Toast.makeText(this, "Gagal baca layar", Toast.LENGTH_SHORT).show()
            return
        }

        val allText = mutableListOf<String>()
        extractText(rootNode, allText)

        var isQuestionFound = false
        for (text in allText) {
            if (text.contains("Soal", ignoreCase = true) || text.contains("Pertanyaan", ignoreCase = true)) {
                isQuestionFound = true
                break
            }
        }

        if (isQuestionFound) {
            Toast.makeText(this, "Soal Terdeteksi! Mencari Opsi Jawaban...", Toast.LENGTH_SHORT).show()
            autoSelectOption(rootNode)
        } else {
            Toast.makeText(this, "Teks soal tidak dikenali", Toast.LENGTH_SHORT).show()
        }
    }

    private fun extractText(node: AccessibilityNodeInfo?, textList: MutableList<String>) {
        if (node == null) return
        if (node.text != null) textList.add(node.text.toString())
        if (node.contentDescription != null) textList.add(node.contentDescription.toString())
        
        for (i in 0 until node.childCount) {
            extractText(node.getChild(i), textList)
        }
    }

    private fun autoSelectOption(root: AccessibilityNodeInfo) {
        // Scan opsi A sampai E, klik yang pertama ketemu
        val options = listOf("A", "B", "C", "D", "E")
        
        for (opt in options) {
            val nodes = root.findAccessibilityNodeInfosByText(opt)
            for (node in nodes) {
                var clickableParent = node.parent
                while (clickableParent != null) {
                    if (clickableParent.isClickable) {
                        clickableParent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        Toast.makeText(this, "Opsi $opt berhasil dipilih!", Toast.LENGTH_SHORT).show()
                        return
                    }
                    clickableParent = clickableParent.parent
                }
            }
        }
        Toast.makeText(this, "Tombol opsi tidak ditemukan", Toast.LENGTH_SHORT).show()
    }

    companion object {
        var instance: UniversalAccessibilityService? = null
    }
}
