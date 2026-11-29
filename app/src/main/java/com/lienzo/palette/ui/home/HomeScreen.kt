package com.lienzo.palette.ui.home

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lienzo.palette.data.ColorRepository
import com.lienzo.palette.data.FormatText
import com.lienzo.palette.data.PaletteColor
import com.lienzo.palette.util.findActivity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onAdd: () -> Unit, onOpenColor: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val colors by ColorRepository.colors.collectAsState()

    var menuOpen by remember { mutableStateOf(false) }
    var urlDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PaletteColor?>(null) }
    var renameText by remember { mutableStateOf("") }

    // 视图设置（记忆到 SharedPreferences，重启保留）
    val prefs = remember { ctx.getSharedPreferences("lienzo_ui", 0) }
    var tileView by rememberSaveable { mutableStateOf(prefs.getBoolean("tileView", false)) }
    var columns by rememberSaveable { mutableIntStateOf(prefs.getInt("columns", 2)) }
    var rows by rememberSaveable { mutableIntStateOf(prefs.getInt("rows", 2)) }
    var aboutDialog by remember { mutableStateOf(false) }
    var animDialog by remember { mutableStateOf(false) }
    var animSpeed by rememberSaveable { mutableFloatStateOf(prefs.getFloat("animSpeed", 1f)) }
    var refreshDialog by remember { mutableStateOf(false) }
    var highRefresh by rememberSaveable { mutableStateOf(prefs.getBoolean("highRefresh", true)) }
    var refreshInfo by remember { mutableStateOf<com.lienzo.palette.util.RefreshRateCompat.DisplayInfo?>(null) }
    var lookDialog by remember { mutableStateOf(false) }
    // 列表条目是否用颜色本身作为背景（可选项，默认开启）
    var listColorFill by rememberSaveable { mutableStateOf(prefs.getBoolean("listColorFill", true)) }
    // 磁贴模式下的布局设置面板是否展开
    var layoutOpen by rememberSaveable { mutableStateOf(prefs.getBoolean("layoutOpen", true)) }

    fun persistView() {
        prefs.edit().putBoolean("tileView", tileView).putInt("columns", columns).putInt("rows", rows).apply()
    }

    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { ColorRepository.importFromFile(ctx, uri) }
                .onSuccess { Toast.makeText(ctx, "已导入 $it 个颜色", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "导入失败：${it.message}", Toast.LENGTH_SHORT).show() }
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { ColorRepository.exportTo(ctx, uri) }
                .onSuccess { Toast.makeText(ctx, "已导出", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "导出失败：${it.message}", Toast.LENGTH_SHORT).show() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lienzo", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { tileView = !tileView; persistView() }) {
                        Icon(
                            if (tileView) Icons.Default.ViewList else Icons.Default.GridView,
                            if (tileView) "切换为列表视图" else "切换为磁贴视图"
                        )
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, "更多")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("从文件导入 JSON") },
                            leadingIcon = { Icon(Icons.Default.FileUpload, null) },
                            onClick = { menuOpen = false; importFile.launch(arrayOf("application/json", "text/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("从网页链接导入") },
                            leadingIcon = { Icon(Icons.Default.Public, null) },
                            onClick = { menuOpen = false; urlDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("导出为 JSON") },
                            leadingIcon = { Icon(Icons.Default.FileDownload, null) },
                            onClick = { menuOpen = false; exportFile.launch("lienzo-palette.json") }
                        )
                        DropdownMenuItem(
                            text = { Text("外观") },
                            leadingIcon = { Icon(Icons.Default.Palette, null) },
                            onClick = { menuOpen = false; lookDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("动画速率") },
                            leadingIcon = { Icon(Icons.Default.Speed, null) },
                            onClick = { menuOpen = false; animDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("显示刷新率") },
                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                            onClick = {
                                menuOpen = false
                                refreshInfo = ctx.findActivity()?.let {
                                    com.lienzo.palette.util.RefreshRateCompat.info(it)
                                }
                                refreshDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("关于 Lienzo") },
                            leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = { menuOpen = false; aboutDialog = true }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Default.Add, "添加颜色") }
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            if (colors.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("暂无颜色，点击 + 添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (!tileView) {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(colors, key = { it.id }) { c ->
                        ColorCard(
                            color = c,
                            fillColor = listColorFill,
                            onClick = { onOpenColor(c.id) },
                            onLongClick = {
                                clipboard.setText(AnnotatedString(FormatText.all(c)))
                                Toast.makeText(ctx, "已复制 ${c.name} 的全部色彩定义", Toast.LENGTH_SHORT).show()
                            },
                            onRename = { renameTarget = c; renameText = c.name },
                            onDelete = { scope.launch { ColorRepository.delete(ctx, c.id) } }
                        )
                    }
                }
            } else {
                Column {
                    // 布局设置：可折叠收起
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                layoutOpen = !layoutOpen
                                prefs.edit().putBoolean("layoutOpen", layoutOpen).apply()
                            }
                            .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "布局",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "  $columns 列 × $rows 行",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                layoutOpen = !layoutOpen
                                prefs.edit().putBoolean("layoutOpen", layoutOpen).apply()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                if (layoutOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (layoutOpen) "收起布局设置" else "展开布局设置",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(visible = layoutOpen) {
                        Column {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("列", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = columns.toFloat(),
                                    onValueChange = { columns = it.toInt(); persistView() },
                                    valueRange = 1f..5f,
                                    steps = 3,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("$columns", fontSize = 12.sp, modifier = Modifier.width(18.dp))
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("行", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = rows.toFloat(),
                                    onValueChange = { rows = it.toInt(); persistView() },
                                    valueRange = 1f..4f,
                                    steps = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("$rows", fontSize = 12.sp, modifier = Modifier.width(18.dp))
                            }
                        }
                    }
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(columns),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(colors, key = { it.id }) { c ->
                            ColorTile(
                                color = c,
                                rowUnits = rows,
                                compact = columns >= 4,
                                onClick = { onOpenColor(c.id) },
                                onLongClick = {
                                    clipboard.setText(AnnotatedString(FormatText.all(c)))
                                    Toast.makeText(ctx, "已复制 ${c.name} 的全部色彩定义", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (urlDialog) {
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { urlDialog = false },
            title = { Text("从网页链接导入") },
            text = {
                Column {
                    Text(
                        "输入指向 JSON 颜色文件的 URL",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true,
                        placeholder = { Text("https://example.com/colors.json") })
                }
            },
            confirmButton = {
                TextButton(
                    enabled = url.startsWith("http"),
                    onClick = {
                        urlDialog = false
                        scope.launch {
                            runCatching { ColorRepository.importFromUrl(ctx, url.trim()) }
                                .onSuccess { Toast.makeText(ctx, "已导入 $it 个颜色", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(ctx, "导入失败：${it.message}", Toast.LENGTH_SHORT).show() }
                        }
                    }
                ) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { urlDialog = false }) { Text("取消") } }
        )
    }

    if (lookDialog) {
        AlertDialog(
            onDismissRequest = { lookDialog = false },
            title = { Text("外观") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("列表条目使用颜色作为背景", fontSize = 14.sp)
                            Text(
                                "开启：整条背景为该颜色，文字自动取黑/白高对比色；关闭：使用常规卡片底色",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = listColorFill,
                            onCheckedChange = {
                                listColorFill = it
                                prefs.edit().putBoolean("listColorFill", it).apply()
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { lookDialog = false }) { Text("完成") } }
        )
    }

    if (animDialog) {
        AlertDialog(
            onDismissRequest = { animDialog = false },
            title = { Text("动画速率") },
            text = {
                Column {
                    Text(
                        "%.1fx（0.5x 慢速 ~ 2.0x 快速）".format(animSpeed),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value = animSpeed,
                        onValueChange = {
                            animSpeed = it
                            com.lienzo.palette.UiSettings.animSpeed = it
                            prefs.edit().putFloat("animSpeed", it).apply()
                        },
                        valueRange = 0.5f..2f
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            animSpeed = 1f
                            com.lienzo.palette.UiSettings.animSpeed = 1f
                            prefs.edit().putFloat("animSpeed", 1f).apply()
                        }) { Text("重置 1.0x") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { animDialog = false }) { Text("完成") } }
        )
    }

    if (refreshDialog) {
        val info = refreshInfo
        var measuredFps by remember { mutableStateOf<Float?>(null) }
        val meter = remember { com.lienzo.palette.util.FrameRateMeter() }
        androidx.compose.runtime.DisposableEffect(Unit) {
            meter.start { measuredFps = it }
            onDispose { meter.stop() }
        }
        AlertDialog(
            onDismissRequest = { refreshDialog = false },
            title = { Text("显示刷新率") },
            text = {
                Column {
                    info?.let {
                        Text(
                            "屏幕最高支持 ${"%.0f".format(it.maxHz)} Hz · 共 ${it.modeCount} 个显示模式",
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "当前请求：${it.appliedHz?.let { hz -> "%.0f Hz".format(hz) } ?: "未锁定（可能被系统限制在 60Hz）"}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    // 实测帧率（持续动画保证有帧产生，读数才准）
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                measuredFps?.let { "实测 ${"%.0f".format(it)} fps" } ?: "正在测量…",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "连续 VSync 帧率（界面有动画时读数才准）",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("锁定最高刷新率", fontSize = 14.sp)
                            Text(
                                "向系统声明本窗口按高帧率渲染",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = highRefresh,
                            onCheckedChange = { on ->
                                highRefresh = on
                                com.lienzo.palette.UiSettings.highRefresh = on
                                prefs.edit().putBoolean("highRefresh", on).apply()
                                val act = ctx.findActivity()
                                if (act != null) {
                                    if (on) com.lienzo.palette.util.RefreshRateCompat.apply(act, null)
                                    else com.lienzo.palette.util.RefreshRateCompat.reset(act)
                                    refreshInfo = com.lienzo.palette.util.RefreshRateCompat.info(act)
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "提示：部分厂商系统（MIUI/HyperOS、ColorOS、OriginOS 等）会限制第三方应用帧率，" +
                            "若实测仍为 60fps，请在系统设置中将 Lienzo 加入“高刷新率应用”白名单，" +
                            "或关闭“智能切换刷新率 / 省电模式”。",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ctx.findActivity()?.let {
                        com.lienzo.palette.util.RefreshRateCompat.apply(it, null)
                        refreshInfo = com.lienzo.palette.util.RefreshRateCompat.info(it)
                    }
                }) { Text("重新应用") }
            },
            dismissButton = { TextButton(onClick = { refreshDialog = false }) { Text("关闭") } }
        )
    }

    if (aboutDialog) {
        AlertDialog(
            onDismissRequest = { aboutDialog = false },
            title = { Text("Lienzo") },
            text = {
                Column {
                    Text("调色盘 · 版本 build8", fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("发布者 / 开发者：github.com/Syerain", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("Kotlin + Jetpack Compose · Material 3", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { aboutDialog = false }) { Text("关闭") } }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名颜色") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { ColorRepository.rename(ctx, target.id, renameText.trim().ifBlank { target.hex }) }
                    renameTarget = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColorCard(
    color: PaletteColor,
    fillColor: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val swatch = parse(color.hex)
    // 填充模式：底色即该颜色，文字取黑/白中对比度更高者（WCAG）
    val fg = if (fillColor) readableOn(color.spec) else MaterialTheme.colorScheme.onSurface
    val bg = if (fillColor) swatch else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val secondary = if (fillColor) fg.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
    val tertiary = if (fillColor) fg.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .background(if (fillColor) fg.copy(alpha = 0.14f) else swatch, CircleShape)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    color.name,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(color.hex, fontSize = 13.sp, color = secondary)
                Text(
                    "长按复制全部定义 · 点击查看详情",
                    fontSize = 11.sp,
                    color = tertiary
                )
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Default.Edit, "重命名", Modifier.size(18.dp), tint = fg.copy(alpha = 0.85f))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "删除", Modifier.size(18.dp), tint = fg.copy(alpha = 0.85f))
            }
            IconButton(onClick = {
                clipboard.setText(AnnotatedString(color.hex))
                Toast.makeText(ctx, "已复制 ${color.hex}", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.ContentCopy, "复制 HEX", Modifier.size(18.dp), tint = fg.copy(alpha = 0.85f))
            }
        }
    }
}

internal fun parse(hex: String): Color =
    Color(android.graphics.Color.parseColor(hex))

/** 在该色背景上最易读的文字色：黑或白中对比度更高者 */
private fun readableOn(spec: com.lienzo.palette.data.ColorMath.Spec): Color {
    val lum = com.lienzo.palette.data.ColorMath.relativeLuminance(spec.rgb)
    val whiteContrast = 1.05 / (lum + 0.05)
    val blackContrast = (lum + 0.05) / 0.05
    return if (whiteContrast >= blackContrast) Color.White else Color(0xFF111111)
}

/** 交错磁贴：高度随“行”滑条与颜色属性变化，形成瀑布效果 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColorTile(
    color: PaletteColor,
    rowUnits: Int,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val spec = color.spec
    // 瀑布错落：以 HSV 亮度/饱和度派生高度差，颜色不同 → 磁贴高低不同
    val stagger = ((spec.hsv.v * 0.24 + spec.hsl.s * 0.12) / 100 * 3).toInt() // 0..3
    val swatchH = (72 + rowUnits * 28 + stagger * 14).dp
    val onTile = readableOn(spec)
    val nameColor = MaterialTheme.colorScheme.onSurface

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(swatchH)
                    .background(parse(color.hex)),
                contentAlignment = Alignment.TopEnd
            ) {
                // 列数 ≥ 4 时磁贴过窄，不再显示 HEX 数值预览
                if (!compact) {
                    Text(
                        color.hex,
                        color = onTile.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    color.name,
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = nameColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        "RGB ${spec.rgb.r}, ${spec.rgb.g}, ${spec.rgb.b}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
