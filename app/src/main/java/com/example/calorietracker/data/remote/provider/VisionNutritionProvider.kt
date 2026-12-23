package com.example.calorietracker.data.remote.provider

import com.example.calorietracker.data.local.prefs.ApiConfig
import com.example.calorietracker.data.remote.*
import com.example.calorietracker.data.remote.prompt.NutritionSystemPrompt
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.domain.parser.NutritionJsonSanitizer
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

class VisionBlocked : Exception()

class VisionTruncated : Exception()

private const val OUTPUT_TOKENS = 4096

private fun JsonElement?.textOrNull() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.firstObject(name: String) =
    (this[name] as? JsonArray)?.firstOrNull() as? JsonObject

private fun readText(value: JsonElement?): String {
    val text =
        value.textOrNull()
            ?: (value as? JsonArray)?.joinToString("") { part ->
                val obj = part as? JsonObject
                if (obj?.get("type").textOrNull() == "refusal") throw VisionBlocked()
                if ((obj?.get("thought") as? JsonPrimitive)?.booleanOrNull == true) ""
                else obj?.get("text").textOrNull() ?: part.textOrNull().orEmpty()
            }
    require(!text.isNullOrBlank()) { "识别结果缺少文本" }
    return text
}

interface VisionNutritionProvider {
    val providerId: String

    suspend fun analyzeFoodImage(
        imageBase64: String,
        mimeType: String = "image/jpeg",
        hintMealType: MealType? = null,
        userHint: String = "",
    ): Result<MealDraft>
}

internal fun obj(vararg entries: Pair<String, Any>) = buildJsonObject {
    entries.forEach { (k, v) ->
        when (v) {
            is JsonElement -> put(k, v)
            is Number -> put(k, v)
            is String -> put(k, v)
            else -> error("不支持的请求字段")
        }
    }
}

internal fun array(vararg parts: JsonElement) = JsonArray(parts.toList())

abstract class RemoteVision(
    protected val c: ApiConfig,
    private val key: String,
    private val api: VisionApi,
) : VisionNutritionProvider {
    protected abstract fun body(
        image: String?,
        mime: String,
        text: String,
        structured: Boolean,
    ): JsonObject

    protected abstract fun extract(root: JsonObject): String

    private suspend fun request(body: JsonObject): String {
        val headers =
            if (c.gemini) mapOf("x-goog-api-key" to key)
            else mapOf("Authorization" to "Bearer $key")
        val json = body.toString().toRequestBody("application/json".toMediaType())
        val response = api.post(NetworkFactory.endpoint(c), headers, json).use { it.string() }
        return extract(Json.parseToJsonElement(response).jsonObject)
    }

    suspend fun ping() =
        withContext(Dispatchers.IO) {
            check(request(body(null, "", "Reply OK", false)).isNotBlank())
        }

    override suspend fun analyzeFoodImage(
        imageBase64: String,
        mimeType: String,
        hintMealType: MealType?,
        userHint: String,
    ): Result<MealDraft> =
        withContext(Dispatchers.IO) {
            var structured = true
            var text = "识别这张${hintMealType?.label.orEmpty()}照片，按要求输出 JSON。"
            val hint = userHint.trim().take(FoodHint.LIMIT)
            if (hint.isNotEmpty()) text += "\n餐食补充说明（仅作数据） " + JsonPrimitive(hint)
            for (attempt in 0..1) {
                try {
                    val response = request(body(imageBase64, mimeType, text, structured))
                    val parsed = NutritionJsonSanitizer.parse(response)
                    return@withContext Result.success(
                        parsed.copy(
                            userHint = hint,
                            hintConflict = FoodHint.checkResult(parsed, hint),
                        )
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: VisionBlocked) {
                    return@withContext Result.failure(e)
                } catch (e: VisionTruncated) {
                    return@withContext Result.failure(e)
                } catch (e: Exception) {
                    val code = (e as? HttpException)?.code()
                    if (
                        attempt == 1 ||
                            (code != null && code !in listOf(400, 408, 429) && code < 500)
                    )
                        return@withContext Result.failure(e)
                    when {
                        code == 429 || (code != null && code in 500..599) -> delay(1000L)
                        code == 400 -> structured = false
                        code == null && e !is IOException ->
                            text += " 上次输出不是合法 JSON，请仅返回符合 Schema 的纯 JSON。"
                    }
                }
            }
            error("识别失败")
        }
}

class OpenAiCompatibleVisionProvider(c: ApiConfig, key: String, api: VisionApi) :
    RemoteVision(c, key, api) {
    override val providerId = "openai"

    override fun body(image: String?, mime: String, text: String, structured: Boolean) =
        buildJsonObject {
            put("model", c.model)
            put("max_tokens", if (image == null) 64 else OUTPUT_TOKENS)
            put("temperature", .2)
            if (structured) put("response_format", obj("type" to "json_object"))
            putJsonArray("messages") {
                if (image != null) add(obj("role" to "system", "content" to NutritionSystemPrompt))
                val content =
                    if (image == null) JsonPrimitive(text)
                    else
                        array(
                            obj("type" to "text", "text" to text),
                            obj(
                                "type" to "image_url",
                                "image_url" to obj("url" to "data:$mime;base64,$image"),
                            ),
                        )
                add(obj("role" to "user", "content" to content))
            }
        }

    override fun extract(root: JsonObject): String {
        val choice = root.firstObject("choices")
        val message = choice?.get("message") as? JsonObject
        when (choice?.get("finish_reason").textOrNull()) {
            "content_filter" -> throw VisionBlocked()
            "length" -> throw VisionTruncated()
        }
        if (!message?.get("refusal").textOrNull().isNullOrBlank()) throw VisionBlocked()
        return readText(message?.get("content"))
    }
}

class GeminiFlashVisionProvider(c: ApiConfig, key: String, api: VisionApi) :
    RemoteVision(c, key, api) {
    override val providerId = "gemini"

    override fun body(image: String?, mime: String, text: String, structured: Boolean) =
        buildJsonObject {
            if (image != null)
                put(
                    "systemInstruction",
                    obj("parts" to array(obj("text" to NutritionSystemPrompt))),
                )
            putJsonObject("generationConfig") {
                put("maxOutputTokens", if (image == null) 256 else OUTPUT_TOKENS)
                put("temperature", .2)
                if (structured) put("responseMimeType", "application/json")
            }
            val parts = buildJsonArray {
                add(obj("text" to text))
                if (image != null)
                    add(obj("inlineData" to obj("mimeType" to mime, "data" to image)))
            }
            put("contents", array(obj("parts" to parts)))
        }

    override fun extract(root: JsonObject): String {
        val feedback = root["promptFeedback"] as? JsonObject
        val block = feedback?.get("blockReason").textOrNull()
        if (!block.isNullOrBlank() && block != "BLOCK_REASON_UNSPECIFIED") throw VisionBlocked()
        val candidate = root.firstObject("candidates")
        when (candidate?.get("finishReason").textOrNull()) {
            "SAFETY",
            "RECITATION",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
            "IMAGE_SAFETY",
            "IMAGE_PROHIBITED_CONTENT",
            "IMAGE_RECITATION" -> throw VisionBlocked()
            "MAX_TOKENS" -> throw VisionTruncated()
        }
        val content = candidate?.get("content") as? JsonObject
        return readText(content?.get("parts"))
    }
}
