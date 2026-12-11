package com.myai.floatingassistant

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.abs

class FloatingAssistantService : Service(), TextToSpeech.OnInitListener {

    private lateinit var windowManager: WindowManager
    private val bubbleHolders = mutableListOf<FrameLayout>()
    private lateinit var chatView: LinearLayout
    private lateinit var chatParams: WindowManager.LayoutParams
    private lateinit var answerText: TextView
    private lateinit var questionInput: EditText
    private lateinit var modeBtn: Button

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isChatOpen = false
    private var isTaskMode = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = TextToSpeech(this, this)
        setupChatView()
        setupSpeechRecognizer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refreshBubbles()
        val voiceIdx = getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE).getInt("voice_index", 0)
        tts?.let { VoiceAndAnimHelper.applyVoice(it, voiceIdx) }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val voiceIdx = getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE).getInt("voice_index", 0)
            tts?.let { VoiceAndAnimHelper.applyVoice(it, voiceIdx) }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun startAsForeground() {
        val channelId = "floating_ai_channel"
        val channel = NotificationChannel(channelId, "Floating AI Assistant", NotificationManager.IMPORTANCE_MIN)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("AI Buddy active hai")
            .setContentText("Kisi bhi floating assistant par tap karo")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun refreshBubbles() {
        VoiceAndAnimHelper.stopAll()
        bubbleHolders.forEach { try { windowManager.removeView(it) } catch (_: Exception) {} }
        bubbleHolders.clear()

        val prefs = getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE)
        val count = prefs.getInt("assistant_count", 1).coerceIn(1, 5)
        val sizeDp = prefs.getInt("bubble_size", 60).coerceIn(45, 110)
        val colorHex = prefs.getString("bubble_color", "#6C63FF") ?: "#6C63FF"
        val avatarIdx = prefs.getInt("avatar_index", 0)
        val usePng = prefs.getBoolean("use_custom_png", false)
        val pngFile = File(filesDir, "custom_avatar.png")
        val customBitmap = if (usePng && pngFile.exists()) BitmapFactory.decodeFile(pngFile.absolutePath) else null

        for (i in 0 until count) {
            val holder = FrameLayout(this)
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(colorHex))
                setStroke(dp(2), Color.WHITE)
            }

            val avatarView: View = if (customBitmap != null) {
                ImageView(this).apply {
                    setImageBitmap(customBitmap)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = bg
                    outlineProvider = ViewOutlineProvider.BACKGROUND
                    clipToOutline = true
                }
            } else {
                TextView(this).apply {
                    val emoji = VoiceAndAnimHelper.avatarEmojis.getOrElse((avatarIdx + i) % VoiceAndAnimHelper.avatarEmojis.size) { "👾" }
                    text = emoji
                    textSize = (sizeDp * 0.45f)
                    gravity = Gravity.CENTER
                    background = bg
                }
            }

            holder.addView(avatarView, FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                gravity = Gravity.CENTER
            })

            val params = WindowManager.LayoutParams(
                dp(sizeDp + 24),
                dp(sizeDp + 24),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 30
                y = 200 + i * dp(sizeDp + 16)
            }

            var initX = 0; var initY = 0; var touchX = 0f; var touchY = 0f
            holder.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initX = params.x; initY = params.y
                        touchX = event.rawX; touchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initX + (event.rawX - touchX).toInt()
                        params.y = initY + (event.rawY - touchY).toInt()
                        windowManager.updateViewLayout(holder, params)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (abs(event.rawX - touchX) < 15 && abs(event.rawY - touchY) < 15) {
                            toggleChatWindow()
                        }
                        true
                    }
                    else -> false
                }
            }

            windowManager.addView(holder, params)
            bubbleHolders.add(holder)
            VoiceAndAnimHelper.playEmotion(avatarView, "idle")
        }
    }

    private fun triggerAllEmotion(emotion: String) {
        bubbleHolders.forEach { holder ->
            if (holder.childCount > 0) {
                VoiceAndAnimHelper.playEmotion(holder.getChildAt(0), emotion)
            }
        }
    }

    private fun setupSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { answerText.text = "Sun raha hoon... bolo!" }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { answerText.text = "Awaaz samajh nahi aayi, dobara bolo." }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        questionInput.setText(spoken)
                        sendQuery(spoken)
                    }
                }
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
        }
    }

    private fun setupChatView() {
        val cardBg = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#1E1E2E"))
            setStroke(dp(2), Color.parseColor("#6C63FF"))
        }

        chatView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "👾 AI Buddy"
            setTextColor(Color.WHITE)
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeBtn = Button(this).apply {
            text = "Mode: Chat"
            textSize = 11f
            setOnClickListener {
                isTaskMode = !isTaskMode
                text = if (isTaskMode) "Mode: Task" else "Mode: Chat"
                questionInput.hint = if (isTaskMode) "Task do (alarm, torch, call...)" else "Sawaal likho ya bolo..."
            }
        }
        val closeBtn = Button(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { toggleChatWindow() }
        }
        header.addView(title); header.addView(modeBtn); header.addView(closeBtn)

        val emoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("🕺" to "dance", "😂" to "laugh", "😢" to "cry", "😡" to "angry", "👋" to "wave").forEach { (icon, emo) ->
            emoRow.addView(Button(this).apply {
                text = icon
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                setOnClickListener { triggerAllEmotion(emo) }
            })
        }

        answerText = TextView(this).apply {
            text = "Apna sawaal ya task bolo (jaise: Torch on karo, 6 baje ka alarm lagao, YouTube par search karo)..."
            setTextColor(Color.parseColor("#E8E8F0"))
            textSize = 14f
            setPadding(0, dp(6), 0, dp(6))
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(150))
            addView(answerText)
        }

        val utilRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        utilRow.addView(Button(this).apply {
            text = "Copy"
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            setOnClickListener {
                val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("AI Reply", answerText.text))
                Toast.makeText(this@FloatingAssistantService, "Text copy ho gaya", Toast.LENGTH_SHORT).show()
            }
        })
        utilRow.addView(Button(this).apply {
            text = "🔊 Suno"
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            setOnClickListener {
                tts?.speak(answerText.text.toString(), TextToSpeech.QUEUE_FLUSH, null, "ai_speak")
            }
        })
        utilRow.addView(Button(this).apply {
            text = "🔇 Chup"
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            setOnClickListener { tts?.stop() }
        })

        val inputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val micBtn = Button(this).apply {
            text = "🎤"
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this@FloatingAssistantService, "App khol kar Mic permission allow karo", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                }
                speechRecognizer?.startListening(intent)
            }
        }
        questionInput = EditText(this).apply {
            hint = "Sawaal likho ya bolo..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val sendBtn = Button(this).apply {
            text = "Send"
            setOnClickListener {
                val q = questionInput.text.toString().trim()
                if (q.isNotEmpty()) {
                    questionInput.setText("")
                    sendQuery(q)
                }
            }
        }
        inputRow.addView(micBtn); inputRow.addView(questionInput); inputRow.addView(sendBtn)

        chatView.addView(header)
        chatView.addView(emoRow)
        chatView.addView(scroll)
        chatView.addView(utilRow)
        chatView.addView(inputRow)

        chatParams = WindowManager.LayoutParams(
            dp(320),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            y = -dp(50)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
    }

    private fun sendQuery(query: String) {
        val apiKey = getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE).getString("api_key", "") ?: ""
        answerText.text = "Soch raha hoon..."
        triggerAllEmotion("wave")

        Thread {
            val res = GeminiClient.ask(apiKey, query, isTaskMode)
            mainHandler.post {
                var finalMsg = res.replyText
                if (res.actionTag != null) {
                    val status = ActionExecutor.execute(this, res.actionTag) { emo ->
                        triggerAllEmotion(emo)
                    }
                    if (status != null) finalMsg = "$status\n\n$finalMsg"
                }
                answerText.text = finalMsg
                tts?.speak(finalMsg, TextToSpeech.QUEUE_FLUSH, null, "ai_reply")
            }
        }.start()
    }

    private fun toggleChatWindow() {
        if (isChatOpen) {
            try { windowManager.removeView(chatView) } catch (_: Exception) {}
            isChatOpen = false
        } else {
            windowManager.addView(chatView, chatParams)
            isChatOpen = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        VoiceAndAnimHelper.stopAll()
        tts?.stop(); tts?.shutdown()
        speechRecognizer?.destroy()
        if (isChatOpen) try { windowManager.removeView(chatView) } catch (_: Exception) {}
        bubbleHolders.forEach { try { windowManager.removeView(it) } catch (_: Exception) {} }
    }
}
