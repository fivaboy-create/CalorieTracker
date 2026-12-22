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

    @Test(expected = IllegalArgumentException::class)
    fun noCleartext() {
        NetworkFactory.endpoint(ApiConfig(url = "http://example.org"))
    }
}
