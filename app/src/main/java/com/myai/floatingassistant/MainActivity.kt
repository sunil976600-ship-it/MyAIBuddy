package com.myai.floatingassistant

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    private val PICK_PNG_CODE = 202

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE)
        val dp = resources.displayMetrics.density
        val pad = (18 * dp).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun addHeading(text: String) {
            root.addView(TextView(this).apply {
                this.text = text
                textSize = 15f
                setPadding(0, (12 * dp).toInt(), 0, (4 * dp).toInt())
                setTextColor(Color.parseColor("#333333"))
            })
        }

        root.addView(TextView(this).apply {
            text = "My AI Buddy — Full Customisation"
            textSize = 20f
            setTextColor(Color.parseColor("#5B52E5"))
        })

        addHeading("1. Gemini API Key")
        val apiKeyInput = EditText(this).apply {
            hint = "Apni API key yahan paste karo"
            setText(prefs.getString("api_key", ""))
        }
        root.addView(apiKeyInput)

        // Count 1 to 5
        val countLabel = TextView(this)
        val savedCount = prefs.getInt("assistant_count", 1).coerceIn(1, 5)
        countLabel.text = "2. Screen par Assistants ki sankhya: $savedCount (Max 5)"
        root.addView(countLabel)

        val countSeek = SeekBar(this).apply {
            max = 4
            progress = savedCount - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val c = p + 1
                    countLabel.text = "2. Screen par Assistants ki sankhya: $c (Max 5)"
                    prefs.edit().putInt("assistant_count", c).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(countSeek)

        // Size Slider 45dp to 110dp
        val savedSize = prefs.getInt("bubble_size", 60).coerceIn(45, 110)
        val sizeLabel = TextView(this).apply { text = "3. Assistant ka Size (Chhota - Bada): ${savedSize}dp" }
        root.addView(sizeLabel)

        val sizeSeek = SeekBar(this).apply {
            max = 65
            progress = savedSize - 45
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val s = p + 45
                    sizeLabel.text = "3. Assistant ka Size (Chhota - Bada): ${s}dp"
                    prefs.edit().putInt("bubble_size", s).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(sizeSeek)

        // Colour Picker
        addHeading("4. Colour Chuno")
        val colors = listOf("#6C63FF" to "Blue", "#E53935" to "Red", "#2E7D32" to "Green", "#FB8C00" to "Orange", "#EC407A" to "Pink", "#00ACC1" to "Cyan")
        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        colors.forEach { (hex, name) ->
            colorRow.addView(Button(this).apply {
                text = name
                textSize = 10f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor(hex))
                layoutParams = LinearLayout.LayoutParams(0, (40 * dp).toInt(), 1f).apply {
                    setMargins(4, 4, 4, 4)
                }
                setOnClickListener {
                    prefs.edit().putString("bubble_color", hex).apply()
                    Toast.makeText(this@MainActivity, "$name colour select ho gaya", Toast.LENGTH_SHORT).show()
                }
            })
        }
        root.addView(colorRow)

        // Built-in Cartoon & PNG
        addHeading("5. Cartoon Character ya Apni PNG Photo")
        val avatarSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, VoiceAndAnimHelper.builtInAvatars)
            setSelection(prefs.getInt("avatar_index", 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    prefs.edit().putInt("avatar_index", pos).apply()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        root.addView(avatarSpinner)

        val pngRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pngRow.addView(Button(this).apply {
            text = "Gallery se PNG Lagao"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                @Suppress("DEPRECATION")
                startActivityForResult(intent, PICK_PNG_CODE)
            }
        })
        pngRow.addView(Button(this).apply {
            text = "PNG Hatao"
            setOnClickListener {
                prefs.edit().putBoolean("use_custom_png", false).apply()
                Toast.makeText(this@MainActivity, "Built-in cartoon wapas aa gaya", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(pngRow)

        // 10 Voices
        addHeading("6. Assistant ki Awaaz (10 Ladke / Ladki)")
        val voiceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                VoiceAndAnimHelper.voicePresets.map { it.name }
            )
            setSelection(prefs.getInt("voice_index", 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    prefs.edit().putInt("voice_index", pos).apply()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        root.addView(voiceSpinner)

        // Start & Stop
        val startBtn = Button(this).apply {
            text = "Start / Update Floating Assistants"
            setBackgroundColor(Color.parseColor("#6C63FF"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val key = apiKeyInput.text.toString().trim()
                if (key.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Pehle Gemini API key daalo", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit().putString("api_key", key).apply()

                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    Toast.makeText(this@MainActivity, "Display over other apps allow karo", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }

                val perms = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                if (missing.isNotEmpty()) {
                    requestPermissions(missing.toTypedArray(), 101)
                }

                startForegroundService(Intent(this@MainActivity, FloatingAssistantService::class.java))
                Toast.makeText(this@MainActivity, "Assistants active ho gaye!", Toast.LENGTH_SHORT).show()
            }
        }

        val stopBtn = Button(this).apply {
            text = "Sab Assistants Band Karo"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingAssistantService::class.java))
                Toast.makeText(this@MainActivity, "Assistants band kar diye", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(startBtn)
        root.addView(stopBtn)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_PNG_CODE && resultCode == RESULT_OK && data?.data != null) {
            try {
                val input = contentResolver.openInputStream(data.data!!)
                val bmp = BitmapFactory.decodeStream(input)
                input?.close()
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 256, 256, true)
                    val outFile = File(filesDir, "custom_avatar.png")
                    FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    getSharedPreferences("ai_buddy_prefs", Context.MODE_PRIVATE)
                        .edit().putBoolean("use_custom_png", true).apply()
                    Toast.makeText(this, "PNG save ho gayi! Ab Start/Update dabao.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Photo load nahi hui: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
