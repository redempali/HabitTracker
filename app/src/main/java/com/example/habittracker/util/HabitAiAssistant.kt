package com.example.habittracker.util

import com.example.habittracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * AI 助手封装，通过阿里云百炼 OpenAI 兼容接口调用 DeepSeek 模型。
 *
 * 提供两个能力：
 * 1. [fetchEncouragement] — 打卡后生成个性化鼓励语
 * 2. [decomposeGoal] — 将大目标拆解为可执行的微习惯列表
 *
 * API Key 从 [BuildConfig.ALIYUN_KEY] 读取，网络请求在 IO 线程执行。
 */
object HabitAiAssistant {
    /** 阿里云百炼 OpenAI 兼容 Chat Completions 端点 */
    private const val BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
    private val client = OkHttpClient()

    /**
     * 根据习惯名称和当前连胜天数，请求 AI 生成一句简短鼓励语。
     *
     * 网络失败或 API 异常时返回本地兜底文案，不向上抛出异常。
     */
    suspend fun fetchEncouragement(habitName: String, streak: Int): String =
        withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.ALIYUN_KEY

        val json = JSONObject().apply {
            put("model", "deepseek-v3")
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "你是一个自律导师，说话简短、幽默且富有哲理。")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", "我的习惯是'${habitName}'，已连胜${streak}天，来句狠的鼓励我，鼓励语中不涉及性别。")
                })
            })
        }

        val request = Request.Builder()
            .url(BASE_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(json.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return@withContext try {
            val response = client.newCall(request).execute()
            val body = response.body?.string()
            if (response.isSuccessful && body != null) {
                val jsonRes = JSONObject(body)
                jsonRes.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            } else {
                "稳定发挥，你是最棒的！"
            }
        } catch (_: Exception) {
            "坚持就是胜利！"
        }
    }

    /**
     * 将用户输入的大目标拆解为 2~5 个微习惯。
     *
     * 要求模型仅返回 JSON 字符串数组；响应中会清洗 Markdown 代码块标记。
     * 解析失败时返回空列表。
     */
    suspend fun decomposeGoal(goal: String): List<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.ALIYUN_KEY

        val prompt = """
            你是一个专业的习惯规划专家。
            用户目标：“$goal”
            请将该目标拆解为2-5个具体的、可量化的、每日可执行的微小习惯，不要有每天这种词。
            注意：仅返回一个纯JSON字符串数组，不要有任何多余的解释文字。
            示例输出：["习惯1", "习惯2", "习惯3"]
        """.trimIndent()

        val json = JSONObject().apply {
            put("model", "deepseek-v3")
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "你是一个只输出JSON数组的助手。")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }

        val request = Request.Builder()
            .url(BASE_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(json.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return@withContext try {
            val response = client.newCall(request).execute()
            val body = response.body?.string()
            if (response.isSuccessful && body != null) {
                val jsonRes = JSONObject(body)
                val content = jsonRes.getJSONArray("choices")
                    .getJSONObject(0).getJSONObject("message").getString("content")

                // 清洗 AI 可能包裹的 ```json ... ``` Markdown 代码块
                val cleanJson = content.replace("```json", "").replace("```", "").trim()
                val jsonArray = JSONArray(cleanJson)
                List(jsonArray.length()) { jsonArray.getString(it) }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

}
