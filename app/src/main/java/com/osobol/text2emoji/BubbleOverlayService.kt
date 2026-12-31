package com.osobol.text2emoji

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.osobol.text2emoji.translator.CldrDictionaryLoader
import com.osobol.text2emoji.translator.DictionaryTranslator
import com.osobol.text2emoji.translator.EmojiTranslator
import com.osobol.text2emoji.translator.TranslationMode
import com.osobol.text2emoji.translator.TranslationResult
import kotlin.math.abs

/**
 * Foreground service that draws the floating text2emoji bubble over other apps.
 *
 * Step 3 scope:
 * - Quiet persistent notification with a Stop button
 * - Draggable circular bubble that snaps to the left or right screen edge
 * - Quick-input popup card: type -> live emoji preview -> Copy & collapse back to bubble
 */
class BubbleOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var translator: EmojiTranslator
    private lateinit var prefs: AppPreferences

    private var bubbleView: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var snapAnimator: ValueAnimator? = null
    private var popupView: View? = null
    private var dismissView: TextView? = null
    private var dismissCircle: GradientDrawable? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        translator = DictionaryTranslator(CldrDictionaryLoader.load(applicationContext))
        prefs = AppPreferences(applicationContext)

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_APPEARANCE -> updateBubbleAppearance()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        snapAnimator?.cancel()
        snapAnimator = null
        hidePopup()
        hideDismissTarget()
        bubbleView?.let { view ->
            windowManager.removeView(view)
        }
        bubbleView = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showBubble() {
        val sizeDp = prefs.loadBubbleSizeDp()
        val sizePx = dpToPx(sizeDp)
        val marginPx = dpToPx(12f)

        val circle = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#7C5DFA"), Color.parseColor("#4F378B"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dpToPx(2f), Color.WHITE)
        }

        val view = TextView(this).apply {
            text = "😀"
            textSize = 24f * (sizeDp / AppPreferences.DEFAULT_BUBBLE_SIZE_DP)
            alpha = prefs.loadBubbleOpacity()
            gravity = Gravity.CENTER
            background = circle
            elevation = dpToPx(6f).toFloat()
            contentDescription = "Open text2emoji bubble"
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

        attachDragAndTapListener(view, marginPx)
        windowManager.addView(view, bubbleParams)
        bubbleView = view
    }

    private fun updateBubbleAppearance() {
        val view = bubbleView as? TextView ?: return
        val sizeDp = prefs.loadBubbleSizeDp()
        val sizePx = dpToPx(sizeDp)
        val marginPx = dpToPx(12f)

        view.textSize = 24f * (sizeDp / AppPreferences.DEFAULT_BUBBLE_SIZE_DP)
        view.alpha = prefs.loadBubbleOpacity()
        bubbleParams.width = sizePx
        bubbleParams.height = sizePx
        snapToNearestEdge(view, sizePx, marginPx)
    }

    private fun attachDragAndTapListener(view: View, marginPx: Int) {
        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        val tapSlop = dpToPx(8f)

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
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

                    val dx = abs(event.rawX - touchStartX)
                    val dy = abs(event.rawY - touchStartY)
                    if (dx >= tapSlop || dy >= tapSlop) {
                        showDismissTarget()
                        updateDismissHighlight(isOverDismissTarget(bubbleParams.width))
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.rawX - touchStartX)
                    val dy = abs(event.rawY - touchStartY)
                    val shouldDismiss = (dx >= tapSlop || dy >= tapSlop) && isOverDismissTarget(bubbleParams.width)
                    hideDismissTarget()

                    if (dx < tapSlop && dy < tapSlop) {
                        showPopup()
                    } else if (shouldDismiss) {
                        stopSelf()
                    } else {
                        snapToNearestEdge(view, bubbleParams.width, marginPx)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun showPopup() {
        if (popupView != null) return

        bubbleView?.visibility = View.GONE
        var mode = prefs.loadMode()
        var lastInput = ""
        var currentOutput = ""
        val selectedChoices = mutableMapOf<Int, Int>()

        val cardBg = GradientDrawable().apply {
            cornerRadius = dpToPx(16f).toFloat()
            setColor(Color.parseColor("#211F26"))
            setStroke(dpToPx(1f), Color.parseColor("#49454F"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dpToPx(10f).toFloat()
            val pad = dpToPx(16f)
            setPadding(pad, pad, pad, pad)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "text2emoji"
            textSize = 18f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val modeButton = TextView(this).apply {
            text = if (mode == TranslationMode.EMOJI_ONLY) "Emoji only" else "Text + Emoji"
            textSize = 12f
            setTextColor(Color.parseColor("#E8DEF8"))
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setPadding(dpToPx(12f), dpToPx(6f), dpToPx(12f), dpToPx(6f))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(20f).toFloat()
                setColor(Color.parseColor("#332D41"))
                setStroke(dpToPx(1f), Color.parseColor("#49454F"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dpToPx(8f)
            }
        }

        val closeButton = TextView(this).apply {
            text = "✕"
            textSize = 14f
            setTextColor(Color.parseColor("#CAC4D0"))
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            contentDescription = "Close popup"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#332D41"))
            }
            val closeSize = dpToPx(40f)
            layoutParams = LinearLayout.LayoutParams(closeSize, closeSize)
            setOnClickListener { hidePopup() }
        }

        header.addView(title)
        header.addView(modeButton)
        header.addView(closeButton)

        val input = EditText(this).apply {
            hint = "Type something..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#938F99"))
            isSingleLine = false
            maxLines = 3
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(12f).toFloat()
                setColor(Color.parseColor("#2B2930"))
                setStroke(dpToPx(1f), Color.parseColor("#49454F"))
            }
            setPadding(dpToPx(12f), dpToPx(10f), dpToPx(12f), dpToPx(10f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(12f)
            }
        }

        val previewPlaceholder = TextView(this).apply {
            text = "Your emojis will appear here"
            textSize = 16f
            setTextColor(Color.parseColor("#CAC4D0"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(8f)
                bottomMargin = dpToPx(8f)
            }
        }

        val chipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val chipsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(8f)
                bottomMargin = dpToPx(4f)
            }
            addView(chipsRow)
        }

        val swapHint = TextView(this).apply {
            text = "Tap any highlighted emoji to swap"
            textSize = 12f
            setTextColor(Color.parseColor("#938F99"))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(8f)
            }
        }

        val copyButton = TextView(this).apply {
            text = "Copy & Close"
            textSize = 14f
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            isEnabled = false
            setPadding(dpToPx(16f), dpToPx(12f), dpToPx(16f), dpToPx(12f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(4f)
            }
            setOnClickListener {
                if (currentOutput.isNotEmpty()) {
                    copyAndSave(currentOutput)
                    hidePopup()
                }
            }
        }

        fun updateCopyButtonState(enabled: Boolean) {
            copyButton.isEnabled = enabled
            copyButton.background = GradientDrawable().apply {
                cornerRadius = dpToPx(24f).toFloat()
                setColor(Color.parseColor(if (enabled) "#D0BCFF" else "#332D41"))
            }
            copyButton.setTextColor(Color.parseColor(if (enabled) "#381E72" else "#79747E"))
        }
        updateCopyButtonState(false)

        fun renderTokens(rawText: String, rawResult: TranslationResult) {
            chipsRow.removeAllViews()

            val activeTokens = rawResult.tokens.mapIndexed { index, token ->
                val allChoices = listOfNotNull(token.emoji) + token.alternatives
                if (allChoices.size <= 1) {
                    token
                } else {
                    val chosen = selectedChoices[index] ?: 0
                    token.copy(emoji = allChoices[chosen])
                }
            }

            currentOutput = rawResult.copy(tokens = activeTokens).toDisplayString()
            if (currentOutput.isEmpty()) {
                previewPlaceholder.visibility = View.VISIBLE
                chipsScroll.visibility = View.GONE
                swapHint.visibility = View.GONE
                updateCopyButtonState(false)
                return
            }

            previewPlaceholder.visibility = View.GONE
            chipsScroll.visibility = View.VISIBLE
            updateCopyButtonState(true)

            var hasSwappable = false
            activeTokens.forEachIndexed { index, token ->
                val originalToken = rawResult.tokens[index]
                val allChoices = listOfNotNull(originalToken.emoji) + originalToken.alternatives
                val canSwap = allChoices.size > 1
                if (canSwap) hasSwappable = true

                val label = when (mode) {
                    TranslationMode.EMOJI_ONLY -> token.emoji ?: return@forEachIndexed
                    TranslationMode.TEXT_AND_EMOJI -> {
                        val emoji = token.emoji
                        if (emoji != null) {
                            if (token.original.all { !it.isLetterOrDigit() }) emoji
                            else "${token.original} $emoji"
                        } else {
                            token.original
                        }
                    }
                }

                val pill = TextView(this).apply {
                    text = label
                    textSize = if (mode == TranslationMode.EMOJI_ONLY) 26f else 17f
                    setTextColor(Color.WHITE)
                    val hPad = dpToPx(8f)
                    val vPad = dpToPx(4f)
                    setPadding(hPad, vPad, hPad, vPad)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dpToPx(6f)
                    }
                    if (canSwap) {
                        contentDescription = "$label, tap to swap alternative"
                        background = GradientDrawable().apply {
                            cornerRadius = dpToPx(10f).toFloat()
                            setColor(Color.parseColor("#4F378B"))
                        }
                        setOnClickListener {
                            val current = selectedChoices[index] ?: 0
                            val next = if (current + 1 < allChoices.size) current + 1 else 0
                            selectedChoices[index] = next
                            renderTokens(rawText, rawResult)
                        }
                    }
                }
                chipsRow.addView(pill)
            }

            swapHint.visibility = if (hasSwappable) View.VISIBLE else View.GONE
        }

        fun updatePreview(rawText: String) {
            if (rawText != lastInput) {
                selectedChoices.clear()
                lastInput = rawText
            }
            val rawResult = translator.translate(rawText, mode)
            renderTokens(rawText, rawResult)
        }

        modeButton.setOnClickListener {
            mode = if (mode == TranslationMode.EMOJI_ONLY) {
                TranslationMode.TEXT_AND_EMOJI
            } else {
                TranslationMode.EMOJI_ONLY
            }
            modeButton.text = if (mode == TranslationMode.EMOJI_ONLY) "Emoji only" else "Text + Emoji"
            prefs.saveMode(mode)
            updatePreview(input.text.toString())
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                updatePreview(s?.toString().orEmpty())
            }
        })

        root.addView(header)
        root.addView(input)
        root.addView(previewPlaceholder)
        root.addView(chipsScroll)
        root.addView(swapHint)
        root.addView(copyButton)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val popupWidth = (resources.displayMetrics.widthPixels * 0.92f).toInt()
        val popupParams = WindowManager.LayoutParams(
            popupWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            // Allows keyboard focus inside the EditText while touching outside still goes to apps behind.
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dpToPx(80f)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        }

        windowManager.addView(root, popupParams)
        popupView = root

        // Let the user drag the popup window around by its header bar.
        var dragStartX = 0
        var dragStartY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = popupParams.x
                    dragStartY = popupParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    popupParams.x = dragStartX + (event.rawX - touchStartX).toInt()
                    popupParams.y = dragStartY + (event.rawY - touchStartY).toInt()
                    windowManager.updateViewLayout(root, popupParams)
                    true
                }

                else -> false
            }
        }

        input.requestFocus()
        input.postDelayed({
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }, 120L)
    }

    private fun hidePopup() {
        val view = popupView ?: return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
        windowManager.removeView(view)
        popupView = null
        bubbleView?.visibility = View.VISIBLE
    }

    private fun copyAndSave(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("text2emoji", text))

        val updated = prefs.loadHistory().toMutableList()
        updated.remove(text)
        updated.add(0, text)
        if (updated.size > 10) {
            updated.removeAt(updated.lastIndex)
        }
        prefs.saveHistory(updated)

        Toast.makeText(this, "Copied!", Toast.LENGTH_SHORT).show()
    }

    private fun showDismissTarget() {
        if (dismissView != null) return

        val sizePx = dpToPx(64f)
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#CC211F26"))
            setStroke(dpToPx(2f), Color.WHITE)
        }
        dismissCircle = circle

        val target = TextView(this).apply {
            text = "✕"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = circle
            elevation = dpToPx(6f).toFloat()
            contentDescription = "Drop here to stop bubble"
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dpToPx(48f)
        }

        windowManager.addView(target, params)
        dismissView = target
    }

    private fun hideDismissTarget() {
        dismissView?.let { view ->
            windowManager.removeView(view)
        }
        dismissView = null
        dismissCircle = null
    }

    private fun updateDismissHighlight(isHovered: Boolean) {
        dismissCircle?.setColor(
            Color.parseColor(if (isHovered) "#E5B3261E" else "#CC211F26")
        )
    }

    private fun isOverDismissTarget(bubbleSizePx: Int): Boolean {
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val bubbleCenterX = bubbleParams.x + bubbleSizePx / 2f
        val bubbleCenterY = bubbleParams.y + bubbleSizePx / 2f

        val targetCenterX = screenWidth / 2f
        val targetCenterY = screenHeight - dpToPx(80f)

        val dx = bubbleCenterX - targetCenterX
        val dy = bubbleCenterY - targetCenterY
        val hitRadius = dpToPx(72f)
        return (dx * dx + dy * dy) <= (hitRadius * hitRadius)
    }

    private fun snapToNearestEdge(view: View, sizePx: Int, marginPx: Int) {
        val screenWidth = resources.displayMetrics.widthPixels
        val centerX = bubbleParams.x + sizePx / 2
        val targetX = if (centerX < screenWidth / 2) {
            marginPx
        } else {
            screenWidth - sizePx - marginPx
        }
        val startX = bubbleParams.x
        if (startX == targetX) {
            windowManager.updateViewLayout(view, bubbleParams)
            return
        }
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                if (bubbleView !== view) return@addUpdateListener
                bubbleParams.x = anim.animatedValue as Int
                windowManager.updateViewLayout(view, bubbleParams)
            }
            start()
        }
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
            .setSmallIcon(R.drawable.ic_tile_bubble)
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
        const val ACTION_UPDATE_APPEARANCE = "com.osobol.text2emoji.UPDATE_BUBBLE_APPEARANCE"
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

        fun updateAppearance(context: Context) {
            if (!isRunning) return
            context.startService(
                Intent(context, BubbleOverlayService::class.java).apply {
                    action = ACTION_UPDATE_APPEARANCE
                }
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleOverlayService::class.java))
        }
    }
}
