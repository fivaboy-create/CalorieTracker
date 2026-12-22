package com.example.calorietracker.data.remote

import com.example.calorietracker.data.local.prefs.ApiConfig
import java.util.concurrent.TimeUnit
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.Retrofit
import retrofit2.http.*

interface VisionApi {
    @POST
    suspend fun post(
        @Url url: String,
        @HeaderMap headers: Map<String, String>,
        @Body body: RequestBody,
    ): ResponseBody
}

object NetworkFactory {
    val api by lazy {
        val client =
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .build()
        Retrofit.Builder()
            .baseUrl("https://api.openai.com/")
            .client(client)
            .build()
            .create(VisionApi::class.java)
    }

    fun endpoint(c: ApiConfig): String {
        val url = c.url.toHttpUrl()
        require(
            url.isHttps &&
                url.username.isEmpty() &&
                url.password.isEmpty() &&
                url.query == null &&
                url.fragment == null
        )
        require(c.model.isNotBlank() && c.model.none { it.isISOControl() })
        val base = url.toString().trimEnd('/')
        return if (c.gemini) {
            require(c.model.matches(Regex("[a-zA-Z0-9_.-]+")))
            base.removeSuffix("/v1beta") + "/v1beta/models/${c.model}:generateContent"
        } else {
            val root = base.removeSuffix("/chat/completions").trimEnd('/')
            val prefix = when {
                root == "https://api.deepseek.com" -> root
                Regex("/v[0-9]+$").containsMatchIn(root) -> root
                else -> "$root/v1"
            }
            "$prefix/chat/completions"
        }
    }
}
