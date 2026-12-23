package com.example.calorietracker.ui.capture

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.view.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.*
import coil.compose.AsyncImage
import com.example.calorietracker.domain.model.*
import com.example.calorietracker.ui.components.*
import com.example.calorietracker.ui.recipe.RecipeLibrary
import com.example.calorietracker.ui.theme.*

@Composable
fun CaptureScreen(
    vm: CaptureViewModel,
    back: () -> Unit,
    manual: () -> Unit,
    analyze: () -> Unit,
    settings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    var enabled by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            enabled = it
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { vm.import(it) }
        }
    val path = state.draft?.image
    val controller = remember { LifecycleCameraController(context) }
    var flash by remember { mutableStateOf(false) }
    var available by remember { mutableStateOf(false) }
    val executor = remember { ContextCompat.getMainExecutor(context) }
    if (enabled && path == null)
        DisposableEffect(lifecycle, controller) {
            var active = true
            controller.setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            val future = controller.initializationFuture
            future.addListener(
                {
                    if (active)
                        try {
                            future.get()
                            if (!controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                                controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                            controller.bindToLifecycle(lifecycle)
                            available = true
                        } catch (e: Exception) {
                            vm.failed("相机不可用，请使用相册或手动录入。")
                        }
                },
                executor,
            )
            onDispose {
                active = false
                available = false
                controller.unbind()
            }
        }
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading("${state.draft?.type?.label.orEmpty()} · ${if(path==null) "拍照记录" else "确认照片"}")
            Spacer(Modifier.weight(1f))
            TextButton(back) { Text("返回") }
        }
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(if (path == null) 1f else 1.55f)
                .clip(RoundedCornerShape(26.dp))
                .background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            when {
                path != null -> AsyncImage(path, "照片预览", Modifier.fillMaxSize())
                enabled -> {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                this.controller = controller
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize(.8f)
                            .border(1.dp, Color.White.copy(alpha = .6f), RoundedCornerShape(30.dp))
                    )
                    Text(
                        "轻点画面对焦",
                        Modifier.align(Alignment.BottomCenter).padding(10.dp),
                        color = Color.White,
                    )
                }
                else -> Button({ permission.launch(Manifest.permission.CAMERA) }) { Text("允许使用相机") }
            }
            state.busy?.let {
                Text(it, Modifier.background(Ink).padding(14.dp), color = Color.White)
            }
        }
        state.error?.let { Note(it) }
        if (path == null) {
            Caption("包装食品请对准营养成分表，菜肴尽量拍全盘子。")
            if (available && controller.cameraInfo?.hasFlashUnit() == true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("闪光灯   ")
                    Switch(
                        flash,
                        {
                            flash = it
                            controller.imageCaptureFlashMode =
                                if (it) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                        },
                    )
                }
            Primary("拍照", available && state.busy == null) {
                vm.take { file ->
                    controller.takePicture(
                        ImageCapture.OutputFileOptions.Builder(file).build(),
                        executor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                vm.import(Uri.fromFile(file), file)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                vm.failed("拍照失败，请重试。", file)
                            }
                        },
                    )
                }
            }
            OutlinedButton(
                {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                Modifier.fillMaxWidth(),
                enabled = state.busy == null,
            ) {
                Text("从相册选择")
            }
        } else {
            state.draft?.let { d ->
                val recipes by vm.recipes.collectAsStateWithLifecycle()
                val hint = d.userHint
                val match = remember(recipes, hint) { recipes.firstOrNull { it.matches(hint) } }
                var library by rememberSaveable { mutableStateOf(false) }
                Column {
                    OutlinedTextField(
                        hint,
                        { vm.update(d.copy(userHint = it.take(FoodHint.LIMIT))) },
                        Modifier.fillMaxWidth(),
                        label = { Text("补充说明（选填）") },
                        placeholder = { Text("例如：我做的酸奶，全脂牛奶，没加糖，吃了 150 克") },
                        minLines = 2,
                        maxLines = 4,
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FoodHint.tags.forEach { tag ->
                            FilterChip(
                                FoodHint.selected(hint, tag),
                                { vm.update(d.copy(userHint = FoodHint.toggle(hint, tag))) },
                                { Text(tag) },
                            )
                        }
                    }
                    TextButton({ library = true }) {
                        Text(if (match == null) "我的食物 · 用本地配方计算" else "用「${match.name}」计算 · 无需上传")
                    }
                }
                if (library)
                    RecipeLibrary(vm, hint, dismiss = { library = false }) { food ->
                        library = false
                        vm.update(d.withFoods(listOf(food)))
                        manual()
                    }
            }
            Caption("点「识别」将压缩照片和补充说明发送至 ${config?.url.orEmpty()}。")
            Primary("识别", state.busy == null) { analyze() }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton({ vm.retake() }) { Text("重新拍摄") }
                TextButton(settings) { Text("识别设置") }
            }
        }
        TextButton(manual, Modifier.fillMaxWidth(), enabled = state.busy == null) { Text("手动录入") }
    }
}

@Composable
fun AnalyzingScreen(
    vm: CaptureViewModel,
    back: () -> Unit,
    manual: () -> Unit,
    settings: () -> Unit,
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Page {
        Heading("餐食识别")
        AsyncImage(
            s.draft?.image,
            "待识别照片",
            Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp)),
        )
        if (s.busy != null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(s.busy.orEmpty())
        } else {
            s.error?.let { Note(it) }
            Primary("重试识别") { vm.analyze(manual) }
            OutlinedButton(settings, Modifier.fillMaxWidth()) { Text("前往设置") }
            TextButton(manual, Modifier.fillMaxWidth()) { Text("改用手动录入") }
        }
        TextButton(back) { Text("返回") }
    }
}
