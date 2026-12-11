package com.myai.floatingassistant

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiResponse(val actionTag: String?, val replyText: String)

object GeminiClient {

    fun ask(apiKey: String, question: String, isTaskMode: Boolean): AiResponse {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent?key=$apiKey")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.doOutput = true

            val modeHint = if (isTaskMode) {
                "User ne ek TASK diya hai. Agar phone action lag sakta hai toh pehli line mein exact ACTION tag do, warna chhote step-by-step plan do."
            } else {
                "Chhota, friendly aur seedha jawab do."
            }

            val systemRules = """
                Tum ek friendly floating AI assistant ho. $modeHint
                Agar user koi phone action ya animation bole, toh bilkul pehli line mein inmein se sirf ek tag likho aur agli line mein apna jawab:
                [ACTION:TORCH_ON]
                [ACTION:TORCH_OFF]
                [ACTION:ALARM|HH|MM|Label] (24-hour format)
                [ACTION:CALL|phone_number]
                [ACTION:SMS|phone_number|message]
                [ACTION:YOUTUBE|search_query]
                [ACTION:GOOGLE|search_query]
                [ACTION:INTERNET_PANEL] (internet/wifi/data on ya off bolne par)
                [ACTION:EMOTION|dance] (dance, laugh, cry, angry, wave mein se koi ek)
                User input: $question
            """.trimIndent()

            val part = JSONObject().put("text", systemRules)
            val content = JSONObject().put("parts", JSONArray().put(part))
            val body = JSONObject().put("contents", JSONArray().put(content))

            OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }

            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val responseText = BufferedReader(InputStreamReader(stream)).use { it.readText() }

            if (conn.responseCode !in 200..299) {
                return AiResponse(null, "API Error (${conn.responseCode}): Apni API key check karo.")
            }

            val raw = JSONObject(responseText)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()

            val lines = raw.lines()
            if (lines.isNotEmpty() && lines[0].trim().startsWith("[ACTION:")) {
                val tag = lines[0].trim()
                val rest = lines.drop(1).joinToString("\n").trim()
                AiResponse(tag, rest.ifEmpty { "Kaam ho gaya!" })
            } else {
                AiResponse(null, raw)
            }
        } catch (e: Exception) {
            AiResponse(null, "Error: ${e.localizedMessage ?: "Internet check karo."}")
        }
    }
}
