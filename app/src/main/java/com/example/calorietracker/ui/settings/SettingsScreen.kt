package com.example.calorietracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calorietracker.data.local.prefs.ApiConfig
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.theme.*

@Composable
fun SettingsScreen(
    apiOnly: Boolean,
    back: () -> Unit,
    profile: () -> Unit,
    vm: SettingsViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val kj by vm.kj.collectAsStateWithLifecycle()
    val config = s.config
    var visible by remember { mutableStateOf(false) }
    var clear by rememberSaveable { mutableStateOf(false) }
    val json =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) {
            it?.let { vm.export(it, false) }
        }
    val csv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            it?.let { vm.export(it, true) }
        }
    val context = LocalContext.current
    LaunchedEffect(s.message) {
        if (s.message.isNotBlank())
            android.widget.Toast.makeText(context, s.message, android.widget.Toast.LENGTH_LONG)
                .show()
    }
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (apiOnly) "识别设置" else "设置",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (apiOnly) TextButton(back) { Text("返回") }
        }
        if (!apiOnly)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("我的档案")
                    Spacer(Modifier.weight(1f))
                    TextButton(profile) { Text("修改身体数据与目标  ›") }
                }
                Choices(listOf(false, true), kj, { if (it) "千焦 kJ" else "千卡 kcal" }) {
                    if (!s.busy) vm.unit(it)
                }
            }
        Panel {
            Heading("照片识别")
            Caption("使用你自己的 API Key，服务商可能按用量收费。手动录入无需配置。")
            Choices(
                listOf(false, true),
                config.gemini,
                { if (it) "Gemini Flash" else "OpenAI 兼容" },
            ) {
                if (!s.busy && it != config.gemini) {
                    visible = false
                    vm.change(ApiConfig(it))
                }
            }
            Field("Base URL · HTTPS", config.url) { if (!s.busy) vm.change(config.copy(url = it)) }
            Field("模型名称", config.model) { if (!s.busy) vm.change(config.copy(model = it)) }
            OutlinedTextField(
                s.key,
                { vm.change(config, it) },
                Modifier.fillMaxWidth(),
                enabled = !s.busy,
                singleLine = true,
                label = { Text("API Key") },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation =
                    if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton({ visible = !visible }) { Text(if (visible) "隐藏" else "显示") }
                },
            )
            Caption("密钥在本机加密保存。更换服务地址后请重新填写，留空保存将移除此地址的密钥。")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    { vm.test() },
                    Modifier.weight(1f),
                    enabled = !s.busy && s.key.isNotBlank(),
                ) {
                    Text("测试连接")
                }
                Button({ vm.save() }, Modifier.weight(1f), enabled = !s.busy) { Text("保存配置") }
            }
            if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (s.message.isNotBlank()) Text(s.message, color = Pine, fontSize = 14.sp)
        }
        if (!apiOnly)
            Panel {
                Heading("本机数据")
                Caption("导出含餐食和补充说明，不含配方库、照片或 API 密钥。请妥善保管。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        { json.launch("meals.json") },
                        Modifier.weight(1f),
                        enabled = !s.busy,
                    ) {
                        Text("导出 JSON")
                    }
                    OutlinedButton(
                        { csv.launch("meals.csv") },
                        Modifier.weight(1f),
                        enabled = !s.busy,
                    ) {
                        Text("导出 CSV")
                    }
                }
                TextButton({ clear = true }, enabled = !s.busy) { Text("清空历史记录", color = Coral) }
            }
        Caption("份量、油量和遮挡都会影响估算区间，请以包装标签和实际称重为准。")
        Caption(disclaimer)
    }
    if (clear)
        ConfirmDelete("清空历史记录？", "所有餐食记录和对应照片将永久删除。配方、个人档案和识别设置会保留。", { clear = false }) {
            clear = false
            vm.clear()
        }
}
