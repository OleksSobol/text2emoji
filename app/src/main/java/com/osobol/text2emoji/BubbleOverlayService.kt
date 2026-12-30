package com.osobol.text2emoji

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

/**
 * Foreground service that draws the floating text2emoji bubble over other apps.
 *
 * Step 2 scope:
 * - Quiet persistent notification with a Stop button
 * - Draggable circular bubble that snaps to the left or right screen edge
 * - Tap detection (quick-input popup card comes next in Step 3)
 */
class BubbleOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        bubbleView?.let { view ->
            windowManager.removeView(view)
        }
        bubbleView = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showBubble() {
        val sizePx = dpToPx(56f)
        val marginPx = dpToPx(12f)

        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#6750A4"))
            setStroke(dpToPx(2f), Color.WHITE)
        }

        val view = TextView(this).apply {
            text = "😀"
            textSize = 24f
            gravity = Gravity.CENTER
            background = circle
            elevation = dpToPx(6f).toFloat()
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        bubbleParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = marginPx
            y = dpToPx(220f)
        }

        attachDragAndTapListener(view, sizePx, marginPx)
        windowManager.addView(view, bubbleParams)
        bubbleView = view
    }

    private fun attachDragAndTapListener(view: View, sizePx: Int, marginPx: Int) {
        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        val tapSlop = dpToPx(8f)

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = bubbleParams.x
                    startY = bubbleParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    bubbleParams.x = startX + (event.rawX - touchStartX).toInt()
                    bubbleParams.y = startY + (event.rawY - touchStartY).toInt()
                    windowManager.updateViewLayout(view, bubbleParams)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.rawX - touchStartX)
                    val dy = abs(event.rawY - touchStartY)
                    if (dx < tapSlop && dy < tapSlop) {
                        Toast.makeText(
                            this,
                            "Bubble tapped! Popup coming in Step 3.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        snapToNearestEdge(view, sizePx, marginPx)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun snapToNearestEdge(view: View, sizePx: Int, marginPx: Int) {
        val screenWidth = resources.displayMetrics.widthPixels
        val centerX = bubbleParams.x + sizePx / 2
        bubbleParams.x = if (centerX < screenWidth / 2) {
            marginPx
        } else {
            screenWidth - sizePx - marginPx
        }
        windowManager.updateViewLayout(view, bubbleParams)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Bubble",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BubbleOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("text2emoji bubble is active")
            .setContentText("Tap to open app or stop the bubble")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun dpToPx(dp: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp,
        resources.displayMetrics
    ).toInt()

    companion object {
        const val ACTION_STOP = "com.osobol.text2emoji.STOP_BUBBLE"
        private const val CHANNEL_ID = "text2emoji_bubble"
        private const val NOTIFICATION_ID = 1001

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, BubbleOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleOverlayService::class.java))
        }
    }
}
