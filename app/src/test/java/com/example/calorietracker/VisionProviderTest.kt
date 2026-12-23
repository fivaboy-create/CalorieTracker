package com.example.calorietracker

import com.example.calorietracker.data.local.prefs.ApiConfig
import com.example.calorietracker.data.remote.*
import com.example.calorietracker.data.remote.provider.*
import java.net.SocketTimeoutException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException

class VisionProviderTest {
    private val sample = """{"items":[{"name":"米饭","kcal":220,"estimated_grams":190}]}"""
    private val credential = java.util.UUID.randomUUID().toString()

    private class Fake(val reply: (Int) -> String) : VisionApi {
        val requests = mutableListOf<Triple<String, Map<String, String>, String>>()

        override suspend fun post(
            url: String,
            headers: Map<String, String>,
            body: RequestBody,
        ): ResponseBody {
            val buffer = okio.Buffer()
            body.writeTo(buffer)
            requests.add(Triple(url, headers, buffer.readUtf8()))
            return reply(requests.size).toResponseBody()
        }
    }

    @Test
    fun unsupportedFormatRetriesOnce() = runTest {
        val api = Fake {
            if (it == 1)
                throw HttpException(
                    retrofit2.Response.error<String>(400, "unsupported".toResponseBody())
                )
            """{"choices":[{"message":{"content":${JsonPrimitive(sample)}}}]}"""
        }
        val config = ApiConfig(url = "https://example.org/v1/")
        val d =
            OpenAiCompatibleVisionProvider(config, credential, api)
                .analyzeFoodImage("base64")
                .getOrThrow()
        assertEquals(220, d.raw)
        val (url, headers, body) = api.requests.first()
        assertEquals("https://example.org/v1/chat/completions", url)
        assertEquals("Bearer $credential", headers["Authorization"])
        assertTrue("data:image/jpeg;base64,base64" in body && "response_format" in body)
        assertFalse("response_format" in api.requests.last().third)
        assertEquals(2, api.requests.size)
    }

    @Test
    fun geminiTimeoutThenSuccess() = runTest {
        val api = Fake {
            if (it == 1) throw SocketTimeoutException()
            """{"candidates":[{"content":{"parts":[{"text":${JsonPrimitive(sample)}}]}}]}"""
        }
        val d =
            GeminiFlashVisionProvider(ApiConfig(true), credential, api)
                .analyzeFoodImage("base64")
                .getOrThrow()
        assertEquals("米饭", d.summary)
        val (url, headers, body) = api.requests.last()
        assertFalse(credential in url || credential in body)
        assertTrue(url.endsWith(":generateContent") && "inlineData" in body)
        assertEquals(credential, headers["x-goog-api-key"])
        assertEquals(2, api.requests.size)
    }

    @Test
    fun conflictAndHintSurviveBothProtocolsAndRetry() = runTest {
        val hint = "自制酸奶，\"无糖\"\n吃了150克"
        val result = sample.dropLast(1) + ""","hint_conflict":"图中像米饭，请核对"}"""
        for (gemini in listOf(false, true)) {
            val api = Fake {
                val text = JsonPrimitive(if (it == 1) "bad" else result)
                if (gemini) """{"candidates":[{"content":{"parts":[{"text":$text}]}}]}"""
                else """{"choices":[{"message":{"content":$text}}]}"""
            }
            val provider =
                if (gemini) GeminiFlashVisionProvider(ApiConfig(true), credential, api)
                else OpenAiCompatibleVisionProvider(ApiConfig(), credential, api)
            val d = provider.analyzeFoodImage("data", userHint = hint).getOrThrow()
            assertEquals(hint, d.userHint)
            assertEquals("图中像米饭，请核对", d.hintConflict)
            assertEquals(2, api.requests.size)
            api.requests.forEach { (_, _, body) ->
                val obj = Json.parseToJsonElement(body).jsonObject
                val msg =
                    if (gemini)
                        obj.getValue("contents").jsonArray.single().jsonObject.getValue("parts")
                    else obj.getValue("messages").jsonArray.last().jsonObject.getValue("content")
                val text = msg.jsonArray.first().jsonObject.getValue("text").jsonPrimitive.content
                assertTrue(text.contains(JsonPrimitive(hint).toString()))
            }
        }
    }

    @Test
    fun noDescriptionOmitsHintAndConflict() = runTest {
        val result = sample.dropLast(1) + ""","hint_conflict":true}"""
        val api = Fake { """{"choices":[{"message":{"content":${JsonPrimitive(result)}}}]}""" }
        val d =
            OpenAiCompatibleVisionProvider(ApiConfig(), credential, api)
                .analyzeFoodImage("data", userHint = "  ")
                .getOrThrow()
        assertNull(d.hintConflict)
        assertEquals("", d.userHint)
        assertFalse(api.requests.single().third.contains("餐食补充说明"))
    }

    @Test
    fun unauthorizedDoesNotRetry() = runTest {
        val api = Fake {
            throw HttpException(retrofit2.Response.error<String>(401, "denied".toResponseBody()))
        }
        assertTrue(
            OpenAiCompatibleVisionProvider(ApiConfig(), credential, api)
                .analyzeFoodImage("x")
                .isFailure
        )
        assertEquals(1, api.requests.size)
    }

    @Test
    fun pingDoesNotSendPhotoOrPrompt() = runTest {
        val api = Fake { """{"choices":[{"message":{"content":"OK"}}]}""" }
        OpenAiCompatibleVisionProvider(ApiConfig(), credential, api).ping()
        assertFalse(
            "image_url" in api.requests.single().third || "nutrition" in api.requests.single().third
        )
    }

    @Test
    fun invalidJsonStopsAtTwo() = runTest {
        val api = Fake { "invalid" }
        assertTrue(
            OpenAiCompatibleVisionProvider(ApiConfig(), credential, api)
                .analyzeFoodImage("x")
                .isFailure
        )
        assertEquals(2, api.requests.size)
        assertTrue("上次输出" in api.requests.last().third)
    }

    @Test
    fun arrayContentIsJoinedAndHasOutputLimit() = runTest {
        val api = Fake {
            """{"choices":[{"message":{"content":[null,{"type":"text","text":${JsonPrimitive(sample.take(12))}},{"type":"text","text":${JsonPrimitive(sample.drop(12))}}]}}]}"""
        }
        val result =
            OpenAiCompatibleVisionProvider(ApiConfig(), credential, api).analyzeFoodImage("x")
        assertEquals("米饭", result.getOrThrow().summary)
        val body = Json.parseToJsonElement(api.requests.single().third).jsonObject
        assertEquals(4096, body.getValue("max_tokens").jsonPrimitive.int)
    }

    @Test
    fun geminiBlocksNeverRetry() = runTest {
        for (blocked in
            listOf(
                """{"promptFeedback":{"blockReason":"SAFETY"}}""",
                """{"candidates":[{"finishReason":"SAFETY"}]}""",
                """{"candidates":[{"finishReason":"PROHIBITED_CONTENT","content":null}]}""",
            )) {
            val api = Fake { blocked }
            val result =
                GeminiFlashVisionProvider(ApiConfig(true), credential, api).analyzeFoodImage("x")
            assertTrue(result.exceptionOrNull() is VisionBlocked)
            val body = Json.parseToJsonElement(api.requests.single().third).jsonObject
            assertEquals(
                4096,
                body
                    .getValue("generationConfig")
                    .jsonObject
                    .getValue("maxOutputTokens")
                    .jsonPrimitive
                    .int,
            )
        }
    }

    @Test
    fun refusalAndTruncationAreTerminal() = runTest {
        for (reason in listOf("content_filter", "length")) {
            val api = Fake {
                """{"choices":[{"finish_reason":"$reason","message":{"content":null}}]}"""
            }
            val result =
                OpenAiCompatibleVisionProvider(ApiConfig(), credential, api).analyzeFoodImage("x")
            if (reason == "length") assertTrue(result.exceptionOrNull() is VisionTruncated)
            else assertTrue(result.exceptionOrNull() is VisionBlocked)
            assertEquals(1, api.requests.size)
        }
    }

    @Test
    fun serverBackoffAndRetryLimit() = runTest {
        for (code in listOf(429, 503)) {
            val times = mutableListOf<Long>()
            val api = Fake {
                times.add(System.nanoTime())
                throw HttpException(retrofit2.Response.error<String>(code, "busy".toResponseBody()))
            }
            val result =
                OpenAiCompatibleVisionProvider(ApiConfig(), credential, api).analyzeFoodImage("x")
            assertEquals(code, (result.exceptionOrNull() as HttpException).code())
            assertEquals(2, times.size)
            assertTrue(times.last() - times.first() >= 800_000_000L)
            assertEquals(api.requests.first().third, api.requests.last().third)
        }
    }

    @Test
    fun cancellationEscapesWithoutRetry() = runTest {
        val api = Fake { throw kotlinx.coroutines.CancellationException() }
        try {
            OpenAiCompatibleVisionProvider(ApiConfig(), credential, api).analyzeFoodImage("x")
            fail("Cancellation was swallowed")
        } catch (e: kotlinx.coroutines.CancellationException) {
            assertEquals(1, api.requests.size)
        }
    }

    @Test
    fun acceptsFullCompletionUrl() {
        for (suffix in listOf("", "/", "/chat/completions", "/v1/", "/v1/chat/completions///")) {
            assertEquals(
                "https://example.org/v1/chat/completions",
                NetworkFactory.endpoint(ApiConfig(url = "https://example.org$suffix")),
            )
        }
        val custom = "https://example.org/api/v4/chat/completions"
        assertEquals(custom, NetworkFactory.endpoint(ApiConfig(url = custom)))
    }

    @Test
    fun officialDeepSeekVisionEndpoint() {
        val root = "https://api.deepseek.com"
        for (url in listOf(root, "$root/chat/completions/")) {
            assertEquals(
                "$root/chat/completions",
                NetworkFactory.endpoint(ApiConfig(url = url, model = "deepseek-flash")),
            )
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun noCleartext() {
        NetworkFactory.endpoint(ApiConfig(url = "http://example.org"))
    }
}
