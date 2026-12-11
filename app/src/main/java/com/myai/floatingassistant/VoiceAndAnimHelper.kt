package com.myai.floatingassistant

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.speech.tts.TextToSpeech
import android.view.View
import java.util.Locale

data class VoicePreset(val name: String, val isFemale: Boolean, val pitch: Float, val rate: Float)

object VoiceAndAnimHelper {

    val voicePresets = listOf(
        VoicePreset("1. Aarav (Ladka - Normal)", false, 0.90f, 1.00f),
        VoicePreset("2. Kabir (Ladka - Bhari Awaaz)", false, 0.72f, 0.92f),
        VoicePreset("3. Rohan (Ladka - Fast)", false, 0.95f, 1.22f),
        VoicePreset("4. Veer (Ladka - Shant)", false, 0.80f, 0.85f),
        VoicePreset("5. Chintu (Cartoon Boy)", false, 1.38f, 1.15f),
        VoicePreset("6. Ananya (Ladki - Normal)", true, 1.18f, 1.00f),
        VoicePreset("7. Diya (Ladki - Meethi)", true, 1.32f, 0.95f),
        VoicePreset("8. Meera (Ladki - Fast)", true, 1.20f, 1.22f),
        VoicePreset("9. Kavya (Ladki - Soft)", true, 1.12f, 0.86f),
        VoicePreset("10. Pari (Cute Cartoon Girl)", true, 1.52f, 1.12f)
    )

    val builtInAvatars = listOf("👾 Blue Buddy", "🤖 Robo Boy", "🐱 Cute Cat", "🐼 Panda", "⭐ Star Kid")
    val avatarEmojis = listOf("👾", "🤖", "🐱", "🐼", "⭐")

    private val activeAnimators = HashMap<View, Animator>()

    fun applyVoice(tts: TextToSpeech, index: Int) {
        val preset = voicePresets.getOrElse(index) { voicePresets[0] }
        try {
            tts.language = Locale("hi", "IN")
            val voices = tts.voices
            if (!voices.isNullOrEmpty()) {
                val hiVoices = voices.filter { it.locale.language == "hi" || it.locale.country == "IN" }
                val targetGender = if (preset.isFemale) "female" else "male"
                val matched = hiVoices.firstOrNull { it.name.lowercase().contains(targetGender) }
                    ?: hiVoices.getOrNull(index % hiVoices.size.coerceAtLeast(1))
                if (matched != null) tts.voice = matched
            }
            tts.setPitch(preset.pitch)
            tts.setSpeechRate(preset.rate)
        } catch (_: Exception) {
        }
    }

    fun playEmotion(view: View, emotion: String) {
        activeAnimators[view]?.cancel()
        view.translationX = 0f
        view.translationY = 0f
        view.rotation = 0f
        view.scaleX = 1f
        view.scaleY = 1f

        val anim: Animator = when (emotion.lowercase()) {
            "dance" -> AnimatorSet().apply {
                val rot = ObjectAnimator.ofFloat(view, "rotation", -22f, 22f, -22f, 22f, 0f).apply { duration = 900; repeatCount = 3 }
                val hop = ObjectAnimator.ofFloat(view, "translationY", 0f, -28f, 0f).apply { duration = 300; repeatCount = 8 }
                playTogether(rot, hop)
            }
            "laugh" -> AnimatorSet().apply {
                val jump = ObjectAnimator.ofFloat(view, "translationY", 0f, -18f, 0f).apply { duration = 180; repeatCount = 10 }
                val sx = ObjectAnimator.ofFloat(view, "scaleX", 1f, 1.15f, 1f).apply { duration = 180; repeatCount = 10 }
                val sy = ObjectAnimator.ofFloat(view, "scaleY", 1f, 0.90f, 1f).apply { duration = 180; repeatCount = 10 }
                playTogether(jump, sx, sy)
            }
            "cry" -> AnimatorSet().apply {
                val drop = ObjectAnimator.ofFloat(view, "translationY", 0f, 16f, 12f, 16f).apply { duration = 1400; repeatCount = 2 }
                val shiver = ObjectAnimator.ofFloat(view, "translationX", -4f, 4f, -4f, 4f, 0f).apply { duration = 350; repeatCount = 6 }
                playTogether(drop, shiver)
            }
            "angry" -> AnimatorSet().apply {
                val shake = ObjectAnimator.ofFloat(view, "translationX", -14f, 14f, -12f, 12f, -8f, 8f, 0f).apply { duration = 400; repeatCount = 4 }
                val grow = ObjectAnimator.ofFloat(view, "scaleX", 1f, 1.2f, 1f).apply { duration = 400; repeatCount = 4 }
                playTogether(shake, grow)
            }
            "wave" -> ObjectAnimator.ofFloat(view, "rotation", 0f, 28f, -18f, 28f, -18f, 0f).apply {
                duration = 900
                repeatCount = 2
            }
            else -> ObjectAnimator.ofFloat(view, "translationY", 0f, -10f, 0f).apply {
                duration = 1600
                repeatCount = ValueAnimator.INFINITE
            }
        }

        activeAnimators[view] = anim
        anim.start()
    }

    fun stopAll() {
        activeAnimators.values.forEach { it.cancel() }
        activeAnimators.clear()
    }
}
