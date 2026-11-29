package com.example.cbtaimod

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var mainOverlayView: View
    private lateinit var bubbleView: View
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private lateinit var tvLog: TextView
    private var isHidden = false
    private var isRunningAuto = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        initMainOverlay()
        initBubbleView()
    }

    private fun initMainOverlay() {
        mainOverlayView = LayoutInflater.from(this).inflate(R.layout.overlay_layout, null)
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 50
        params.y = 100

        tvLog = mainOverlayView.findViewById(R.id.tvLog)
        val tvProgress = mainOverlayView.findViewById<TextView>(R.id.tvProgress)
        val progressBar = mainOverlayView.findViewById<ProgressBar>(R.id.progressBar)

        // Drag Logic
        val headerView = mainOverlayView.findViewById<View>(R.id.headerDragArea)
        headerView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                when (event?.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(mainOverlayView, params)
                        return true
                    }
                }
                return false
            }
        })

        mainOverlayView.findViewById<View>(R.id.btnHide).setOnClickListener { hideMainOverlay() }
        mainOverlayView.findViewById<View>(R.id.btnClose).setOnClickListener { stopSelf() }

        // TOMBOL PILIH (1x Scan)
        mainOverlayView.findViewById<Button>(R.id.btnPilih).setOnClickListener {
            val service = UniversalAccessibilityService.instance
            if (service == null) {
                tvLog.text = "ERROR: Izin Aksesibilitas belum ON!"
                return@setOnClickListener
            }
            tvLog.text = "Scanning layar..."
            service.scanScreenAndAnswer { result ->
                runOnUiThread { tvLog.text = result }
            }
        }

        // TOMBOL KECEPATAN
        val btn03 = mainOverlayView.findViewById<Button>(R.id.btnSpeed03)
        val btn1 = mainOverlayView.findViewById<Button>(R.id.btnSpeed1)
        val btn2 = mainOverlayView.findViewById<Button>(R.id.btnSpeed2)

        btn03.setOnClickListener {
            UniversalAccessibilityService.instance?.currentSpeedMs = 300L
            btn03.setBackgroundColor(0xFF00C2FF.toInt())
            btn1.setBackgroundColor(0xFF4A5A73.toInt())
            btn2.setBackgroundColor(0xFF4A5A73.toInt())
            tvLog.text = "Kecepatan: 0.3d (Cepat)"
        }
        btn1.setOnClickListener {
            UniversalAccessibilityService.instance?.currentSpeedMs = 1000L
            btn03.setBackgroundColor(0xFF4A5A73.toInt())
            btn1.setBackgroundColor(0xFF00C2FF.toInt())
            btn2.setBackgroundColor(0xFF4A5A73.toInt())
            tvLog.text = "Kecepatan: 1d (Normal)"
        }
        btn2.setOnClickListener {
            UniversalAccessibilityService.instance?.currentSpeedMs = 2000L
            btn03.setBackgroundColor(0xFF4A5A73.toInt())
            btn1.setBackgroundColor(0xFF4A5A73.toInt())
            btn2.setBackgroundColor(0xFF00C2FF.toInt())
            tvLog.text = "Kecepatan: 2d (Lambat)"
        }

        // TOMBOL MULAI (Auto Loop)
        val btnMulai = mainOverlayView.findViewById<Button>(R.id.btnMulai)
        btnMulai.setOnClickListener {
            val service = UniversalAccessibilityService.instance
            if (service == null) {
                tvLog.text = "ERROR: Izin Aksesibilitas belum ON!"
                return@setOnClickListener
            }

            if (!isRunningAuto) {
                isRunningAuto = true
                btnMulai.text = "STOP"
                btnMulai.setBackgroundColor(0xFFFF5252.toInt())
                progressBar.progress = 0
                tvProgress.text = "0/30"
                
                service.startAutoAnswerLoop { msg, count ->
                    runOnUiThread { 
                        tvLog.text = msg
                        tvProgress.text = "$count/30"
                        progressBar.progress = count
                        if (count >= 30) {
                            isRunningAuto = false
                            btnMulai.text = "MULAI"
                            btnMulai.setBackgroundColor(0xFF00C2FF.toInt())
                        }
                    }
                }
            } else {
                isRunningAuto = false
                btnMulai.text = "MULAI"
                btnMulai.setBackgroundColor(0xFF00C2FF.toInt())
                service.stopAutoAnswerLoop()
                tvLog.text = "Auto dihentikan."
            }
        }

        val seekBar = mainOverlayView.findViewById<SeekBar>(R.id.seekBarOpacity)
        val tvPercent = mainOverlayView.findViewById<TextView>(R.id.tvPercent)
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvPercent.text = "$progress%"
                mainOverlayView.alpha = (progress / 100f)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        windowManager.addView(mainOverlayView, params)
    }

    private fun runOnUiThread(action: () -> Unit) {
        Handler(Looper.getMainLooper()).post(action)
    }

    private fun initBubbleView() {
        bubbleView = LayoutInflater.from(this).inflate(R.layout.overlay_bubble, null)
        bubbleParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        bubbleParams.gravity = Gravity.TOP or Gravity.START
        bubbleParams.x = 50
        bubbleParams.y = 300
        bubbleView.setOnClickListener { showMainOverlay() }
    }

    private fun hideMainOverlay() {
        if (!isHidden) {
            windowManager.removeView(mainOverlayView)
            windowManager.addView(bubbleView, bubbleParams)
            isHidden = true
        }
    }

    private fun showMainOverlay() {
        if (isHidden) {
            windowManager.removeView(bubbleView)
            windowManager.addView(mainOverlayView, params)
            isHidden = false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("overlay_channel", "CBT AI MOD Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, "overlay_channel")
            .setContentTitle("CBT AI MOD Aktif")
            .setContentText("Panel berjalan di latar belakang")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::mainOverlayView.isInitialized && !isHidden) windowManager.removeView(mainOverlayView)
        if (::bubbleView.isInitialized && isHidden) windowManager.removeView(bubbleView)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
