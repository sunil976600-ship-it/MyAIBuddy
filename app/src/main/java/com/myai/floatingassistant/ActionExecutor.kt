package com.myai.floatingassistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings

object ActionExecutor {

    fun execute(context: Context, actionTag: String, onEmotion: (String) -> Unit): String? {
        val clean = actionTag.removePrefix("[ACTION:").removeSuffix("]").trim()
        val parts = clean.split("|")
        val cmd = parts[0].uppercase()

        return try {
            when (cmd) {
                "TORCH_ON" -> toggleTorch(context, true)
                "TORCH_OFF" -> toggleTorch(context, false)
                "ALARM" -> {
                    val hour = parts.getOrNull(1)?.toIntOrNull() ?: 7
                    val min = parts.getOrNull(2)?.toIntOrNull() ?: 0
                    val label = parts.getOrNull(3) ?: "AI Buddy Alarm"
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, min)
                        putExtra(AlarmClock.EXTRA_MESSAGE, label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Alarm $hour:$min ke liye set kar raha hoon."
                }
                "CALL" -> {
                    val num = parts.getOrNull(1)?.filter { it.isDigit() || it == '+' } ?: ""
                    if (num.isEmpty()) return "Phone number nahi mila."
                    val hasPerm = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
                    val action = if (hasPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                    val intent = Intent(action, Uri.parse("tel:$num")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "$num par call laga raha hoon."
                }
                "SMS" -> {
                    val num = parts.getOrNull(1)?.trim() ?: ""
                    val msg = parts.getOrNull(2)?.trim() ?: ""
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$num")).apply {
                        putExtra("sms_body", msg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Message box khol diya hai."
                }
                "YOUTUBE" -> {
                    val q = Uri.encode(parts.getOrNull(1) ?: "")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "YouTube par search khol raha hoon."
                }
                "GOOGLE" -> {
                    val q = Uri.encode(parts.getOrNull(1) ?: "")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Google par search khol raha hoon."
                }
                "INTERNET_PANEL" -> {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    } else {
                        Intent(Settings.ACTION_WIRELESS_SETTINGS)
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    "Internet panel khol diya hai—1 tap mein on/off kar lo."
                }
                "EMOTION" -> {
                    val emo = parts.getOrNull(1)?.lowercase() ?: "dance"
                    onEmotion(emo)
                    null
                }
                else -> null
            }
        } catch (e: Exception) {
            "Action chalane mein dikkat aayi: ${e.localizedMessage}"
        }
    }

    private fun toggleTorch(context: Context, turnOn: Boolean): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Is phone mein flash nahi mili."
        cm.setTorchMode(camId, turnOn)
        return if (turnOn) "Torch on kar di hai." else "Torch band kar di hai."
    }
}
