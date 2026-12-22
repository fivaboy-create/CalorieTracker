package com.example.calorietracker.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.*
import com.example.calorietracker.CalorieTrackerApp
import com.example.calorietracker.core.security.CredentialStoreReset
import com.example.calorietracker.data.local.prefs.ApiConfig
import com.example.calorietracker.ui.capture.visionError
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as CalorieTrackerApp).container

    data class State(
        val config: ApiConfig = ApiConfig(),
        val key: String = "",
        val busy: Boolean = true,
        val message: String = "",
    )

    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    val kj = c.prefs.kj.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private fun runAction(block: suspend (State) -> String) {
        val initial = state.value
        mutable.value = initial.copy(busy = true, message = "")
        viewModelScope.launch {
            val msg =
                try {
                    block(initial)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CredentialStoreReset) {
                    mutable.update { it.copy(key = "") }
                    visionError(e)
                } catch (e: IllegalArgumentException) {
                    "请检查 HTTPS 地址和模型名称，不要在地址里填写密钥或参数。"
                } catch (e: Exception) {
                    visionError(e)
                }
            mutable.update { it.copy(busy = false, message = msg) }
        }
    }

    init {
        runAction {
            val config = c.prefs.config.first()
            mutable.value = State(config = config)
            val key = c.vision.key(config)
            mutable.update { it.copy(key = key) }
            ""
        }
    }

    fun change(config: ApiConfig, key: String = state.value.key) {
        val old = state.value.config
        val switched = config.url != old.url || config.gemini != old.gemini
        mutable.value = State(config, if (switched) "" else key, false)
    }

    fun test() = runAction { s -> "连接成功，耗时 ${c.vision.test(s.config,s.key.trim())} ms" }

    fun save() = runAction { s ->
        val config = s.config.copy(url = s.config.url.trim(), model = s.config.model.trim())
        c.vision.save(config, s.key.trim())
        "已保存，下一次识别即生效"
    }

    fun unit(v: Boolean) = runAction {
        c.prefs.setKj(v)
        "显示单位已更新"
    }

    fun clear() = runAction {
        try {
            c.meals.clear()
            "历史记录和图片已清空"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "清理未完成，请检查本机存储。"
        }
    }

    fun export(uri: Uri, csv: Boolean) = runAction {
        try {
            c.meals.export(uri, csv)
            "已导出餐食记录"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "导出未完成，请重新选择保存位置。"
        }
    }
}
