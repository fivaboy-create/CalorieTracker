package com.example.calorietracker.ui.capture

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.calorietracker.CalorieTrackerApp
import com.example.calorietracker.core.security.CredentialStoreReset
import com.example.calorietracker.core.security.CredentialStoreUnavailable
import com.example.calorietracker.data.remote.provider.VisionBlocked
import com.example.calorietracker.data.remote.provider.VisionTruncated
import com.example.calorietracker.data.repository.MissingKey
import com.example.calorietracker.domain.model.*
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import retrofit2.HttpException

fun visionError(e: Exception) =
    when (e) {
        is CredentialStoreReset -> "本地密钥存储已重置，请重新填写 API Key"
        is CredentialStoreUnavailable -> "暂时无法访问本地密钥存储，请解锁设备后重试。"
        is VisionBlocked -> "识别服务已拦截本次请求，请更换照片或手动录入。"
        is VisionTruncated -> "识别结果超过输出上限，请分开拍摄或手动录入。"
        is MissingKey -> "尚未配置 API Key，请前往设置填写，或改用手动录入。"
        is HttpException -> "服务返回 HTTP ${e.code()}，请检查地址、模型、密钥或额度。"
        is SocketTimeoutException -> "识别超时，请稍后重试。"
        is IOException -> "无法连接服务，请检查网络和服务地址。"
        else -> "未能读取有效的识别结果，请重试或手动录入。"
    }

class CaptureViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CalorieTrackerApp).container

    data class State(
        val draft: MealDraft? = null,
        val busy: String? = null,
        val error: String? = null,
    )

    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    val config = c.prefs.config.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val recipes =
        c.recipes.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun saveRecipe(recipe: Recipe) = c.recipes.save(recipe)

    suspend fun deleteRecipe(id: Long) = c.recipes.delete(id)

    private var work: Job? = null

    fun begin(date: LocalDate, type: MealType?, old: MealDraft? = null) {
        mutable.value = State(old ?: MealDraft(date = date, type = type ?: MealType.at()))
    }

    fun update(d: MealDraft) {
        mutable.value = State(d)
    }

    fun clearError() {
        mutable.update { it.copy(error = null) }
    }

    fun stopAnalysis() {
        work?.cancel()
        mutable.update { it.copy(busy = null, error = null) }
    }

    fun cancel() {
        work?.cancel()
        val d = state.value.draft
        mutable.value = State()
        if (d?.id == 0L) d.image?.let { remove(it) }
    }

    private fun remove(path: String) {
        viewModelScope.launch {
            try {
                c.images.discard(path)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.update { it.copy(error = "临时图片清理失败") }
            }
        }
    }

    fun retake() {
        val d = state.value.draft ?: return
        d.image?.let { remove(it) }
        update(d.copy(image = null))
    }

    fun failed(message: String, file: File? = null) {
        file?.let { remove(it.path) }
        mutable.update { it.copy(busy = null, error = message) }
    }

    fun take(start: (File) -> Unit) {
        mutable.update { it.copy(busy = "正在拍照…", error = null) }
        work =
            viewModelScope.launch {
                try {
                    start(c.images.cameraTarget())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed("拍照失败，可尝试相册导入")
                }
            }
    }

    fun import(uri: Uri, original: File? = null) {
        val draft = state.value.draft
        if (draft == null) {
            original?.let { remove(it.path) }
            return
        }
        mutable.value = State(draft, "正在压缩图片…")
        work =
            viewModelScope.launch {
                try {
                    val path = c.images.compress(uri, original)
                    update(draft.copy(image = path))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed("无法读取图片，请重新拍摄或选择其他照片。")
                }
            }
    }

    fun analyze(done: () -> Unit) {
        val d = state.value.draft ?: return
        if (state.value.busy != null) return
        mutable.value = State(d, "正在识别食物与营养成分…")
        work =
            viewModelScope.launch {
                try {
                    val result = c.vision.analyze(d)
                    if (result.items.isEmpty()) failed("未检测到食物，请重新拍摄或手动录入。")
                    else {
                        update(result)
                        done()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed(visionError(e))
                }
            }
    }

    fun save(done: () -> Unit) {
        val d = state.value.draft ?: return
        if (state.value.busy != null) return
        mutable.value = State(d, "正在保存…")
        work =
            viewModelScope.launch {
                try {
                    c.meals.save(d)
                    mutable.value = State()
                    done()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed("保存未完成，请检查存储空间后重试。")
                }
            }
    }
}
