package com.nongyu.appplus.island.ui

import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import com.nongyu.appplus.island.logic.IslandSceneMath
import com.nongyu.appplus.island.model.IslandCameraMode
import com.nongyu.appplus.island.model.IslandPoi
import com.nongyu.appplus.island.model.IslandPoiCatalog
import java.nio.ByteBuffer

/**
 * 农屿迷你生态星球（Google Filament 1.71.6 原生 3D 框架，路线 A：glTF/GLB）。
 *
 * - 使用包内预埋的 `filament-android` + `filament-utils-android` + `gltfio-android` 原生渲染。
 * - 自动扫描 `assets/island/` 下的 `.glb` 模型资产（如 `island.glb`）并通过 `AssetLoader` 加载；
 *   未放置模型文件前仍可稳定运行 Filament 3D 场景与 Compose HUD。
 */
@Composable
fun IslandScreen(
    visible: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onNavigateTo: (String) -> Unit,
) {
    if (!visible) return

    val context = LocalContext.current
    var cameraMode by remember { mutableStateOf(IslandCameraMode.GOD_VIEW) }
    var selectedPoi by remember { mutableStateOf<IslandPoi?>(IslandPoiCatalog.entries.first()) }
    var godYaw by remember { mutableFloatStateOf(0.45f) }
    var godPitch by remember { mutableFloatStateOf(0.32f) }
    var loadedGlbName by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = visible, onBack = onDismiss)

    val host = remember {
        Utils.init()
        FilamentIslandHost()
    }

    DisposableEffect(Unit) {
        val assetFiles = runCatching { context.assets.list("island").orEmpty() }.getOrDefault(emptyArray())
        val firstGlb = assetFiles.firstOrNull { it.endsWith(".glb", ignoreCase = true) }
        if (firstGlb != null) {
            runCatching {
                val bytes = context.assets.open("island/$firstGlb").use { it.readBytes() }
                val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    rewind()
                }
                if (host.loadGlb(buffer)) {
                    loadedGlbName = firstGlb
                }
            }
        }
        host.start()
        onDispose {
            host.destroy()
        }
    }

    // 把最新相机参数同步给 Filament 渲染循环
    host.updateCameraParams(
        mode = cameraMode,
        yaw = godYaw,
        pitch = godPitch,
    )

    val emerald = Color(0xFF1E6B4B)
    val glassBg = Color(0xD9FFFDF7)
    val glassBorder = Color(0x281E6B4B)
    val ink = Color(0xFF1C3126)
    val subInk = Color(0xFF4A6B5A)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(cameraMode) {
                detectDragGestures { _, dragAmount ->
                    godYaw -= dragAmount.x * 0.0055f
                    if (cameraMode == IslandCameraMode.GOD_VIEW) {
                        godPitch = IslandSceneMath.clampPitch(godPitch + dragAmount.y * 0.003f)
                    }
                }
            },
    ) {
        // 1. 原生 Google Filament 3D Surface
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).also { sv ->
                    host.attachSurface(sv)
                }
            },
        )

        // 2. 原生 Compose HUD（零 WebView）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部状态栏与模式切换
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(glassBg)
                            .border(1.dp, glassBorder, CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "‹",
                            color = ink,
                            fontSize = (20f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(glassBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF143A29), emerald),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "N",
                                color = Color(0xFFF2C14E),
                                fontSize = (15f * uiScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "农屿 · 迷你生态星球",
                                color = ink,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (loadedGlbName != null) {
                                    "Filament 3D 已加载：$loadedGlbName"
                                } else {
                                    "Filament 3D 引擎就绪 · 待放入 assets/island/*.glb"
                                },
                                color = subInk,
                                fontSize = (10.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(glassBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (cameraMode == IslandCameraMode.GOD_VIEW) {
                                "状态 1 · 上帝视角"
                            } else {
                                "状态 2 · 岛内漫游"
                            },
                            color = emerald,
                            fontSize = (11.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(emerald, Color(0xFF2E9B6B)),
                                ),
                            )
                            .clickable {
                                cameraMode = if (cameraMode == IslandCameraMode.GOD_VIEW) {
                                    IslandCameraMode.THIRD_PERSON
                                } else {
                                    IslandCameraMode.GOD_VIEW
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = if (cameraMode == IslandCameraMode.GOD_VIEW) {
                                "直接上岛（第三人称）"
                            } else {
                                "回到上帝视角"
                            },
                            color = Color.White,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 底部 POI 浮卡与 Dock
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val poi = selectedPoi
                if (poi != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(glassBg)
                            .border(1.dp, glassBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = poi.fullLabel,
                                color = ink,
                                fontSize = (14f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "点击右侧即可直达原生功能页",
                                color = subInk,
                                fontSize = (11.5f * uiScale).sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(emerald)
                                .clickable { onNavigateTo(poi.targetPage) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "进入 ›",
                                color = Color.White,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(glassBg)
                        .border(1.dp, glassBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IslandPoiCatalog.entries.forEach { item ->
                        val active = selectedPoi?.id == item.id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) emerald.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { selectedPoi = item }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (active) emerald else Color(0xFFE0EFE7)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.badge,
                                    color = if (active) Color.White else emerald,
                                    fontSize = (11.5f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = item.label,
                                color = if (active) emerald else subInk,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 封装 Google Filament 1.71.6 引擎、glTF 加载器与 Choreographer 渲染循环。
 */
private class FilamentIslandHost : Choreographer.FrameCallback {
    private val engine: Engine = Engine.create()
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val sunEntity: Int = EntityManager.get().create()
    private val skybox: Skybox = Skybox.Builder().color(0.75f, 0.91f, 0.95f, 1.0f).build(engine)
    private val indirectLight: IndirectLight

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private var loadedAsset: FilamentAsset? = null

    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private val choreographer = Choreographer.getInstance()
    private var running = false

    private var cameraMode = IslandCameraMode.GOD_VIEW
    private var yaw = 0.45f
    private var pitch = 0.32f

    init {
        view.scene = scene
        view.camera = camera
        scene.skybox = skybox

        // 暖色太阳主光
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.90f)
            .intensity(95_000.0f)
            .direction(-0.4f, -0.85f, -0.45f)
            .castShadows(true)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        // 3 阶球谐天空环境光（无需外部 .ktx 即可照亮 glTF 材质）
        val sh = floatArrayOf(
            0.55f, 0.62f, 0.64f,
            0.12f, 0.16f, 0.18f,
            0.00f, 0.00f, 0.00f,
            0.00f, 0.00f, 0.00f,
            0.04f, 0.04f, 0.05f,
            0.00f, 0.00f, 0.00f,
            0.05f, 0.05f, 0.04f,
            0.00f, 0.00f, 0.00f,
            0.02f, 0.02f, 0.02f,
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, sh)
            .intensity(32_000.0f)
            .build(engine)
        scene.indirectLight = indirectLight

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.coerceAtLeast(1).toDouble()
                camera.setProjection(44.0, aspect, 0.1, 200.0, Camera.Fov.VERTICAL)
            }
        }
    }

    fun attachSurface(surfaceView: SurfaceView) {
        uiHelper.attachTo(surfaceView)
    }

    fun loadGlb(buffer: ByteBuffer): Boolean {
        val asset = assetLoader.createAsset(buffer) ?: return false
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)
        loadedAsset = asset
        return true
    }

    fun updateCameraParams(mode: IslandCameraMode, yaw: Float, pitch: Float) {
        this.cameraMode = mode
        this.yaw = yaw
        this.pitch = pitch
    }

    fun start() {
        if (running) return
        running = true
        choreographer.postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)

        val dist = if (cameraMode == IslandCameraMode.GOD_VIEW) 14.0f else 6.5f
        val eye = IslandSceneMath.computeGodEye(yaw, pitch, dist, targetY = 0.2f)
        camera.lookAt(
            eye[0].toDouble(), eye[1].toDouble(), eye[2].toDouble(),
            0.0, 0.0, 0.0,
            0.0, 1.0, 0.0,
        )

        val sc = swapChain ?: return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    fun destroy() {
        running = false
        choreographer.removeFrameCallback(this)
        uiHelper.detach()
        loadedAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
            loadedAsset = null
        }
        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroyMaterials()
        materialProvider.destroy()
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroyEntity(sunEntity)
        EntityManager.get().destroy(sunEntity)
        engine.destroySkybox(skybox)
        engine.destroyIndirectLight(indirectLight)
        engine.destroy()
    }
}
