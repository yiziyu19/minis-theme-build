package com.openminis.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.theme.MinisThemeCenter
import com.openminis.app.ui.theme.MinisThemeSpec
import com.openminis.app.ui.theme.ThemeImportResult
import com.openminis.app.ui.theme.decodeThemeBitmap
import kotlinx.coroutines.launch

/**
 * 美化中心 — import Operit / 美化中心 theme packs (zip) and ttf/otf fonts,
 * pick a theme, toggle which parts apply, remove packs.
 */
@Composable
fun ThemeCenterScreen(onBack: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val themes by MinisThemeCenter.themes.collectAsState()
    val active by MinisThemeCenter.active.collectAsState()
    val parts by MinisThemeCenter.parts.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            message = null
            when (val r = MinisThemeCenter.importTheme(uri)) {
                is ThemeImportResult.Success -> message = "已导入主题：${r.spec.name}"
                is ThemeImportResult.Failure -> message = "导入失败：${r.message}"
            }
            busy = false
        }
    }

    SettingsScaffold(title = "美化中心", onBack = onBack) {
        SettingsSection(
            header = "当前主题",
            footer = if (active == null) {
                "还没有应用主题。导入主题包后点「应用」即可。"
            } else {
                "已应用「${active?.name ?: ""}」。下面可以切换哪些部分生效。"
            },
        ) {
            SettingsValueRow(
                title = "已应用",
                value = active?.name ?: "未设置",
                onClick = null,
                showDivider = active != null,
            )
            if (active != null) {
                SettingsValueRow(
                    title = "恢复默认外观",
                    value = "",
                    onClick = { MinisThemeCenter.clearActive(); message = "已恢复默认外观" },
                    showDivider = false,
                )
            }
        }

        if (active != null) {
            SettingsSection(header = "应用范围") {
                SettingsSwitchRow(
                    title = "壁纸",
                    subtitle = "聊天页全屏背景图（可带透明度与模糊）",
                    checked = (parts and MinisThemeCenter.PART_WALLPAPER) != 0,
                    onCheckedChange = { MinisThemeCenter.setPart(MinisThemeCenter.PART_WALLPAPER, it) },
                    showDivider = true,
                )
                SettingsSwitchRow(
                    title = "气泡",
                    subtitle = "用户与 AI 气泡的颜色 / 图片",
                    checked = (parts and MinisThemeCenter.PART_BUBBLES) != 0,
                    onCheckedChange = { MinisThemeCenter.setPart(MinisThemeCenter.PART_BUBBLES, it) },
                    showDivider = true,
                )
                SettingsSwitchRow(
                    title = "字体",
                    subtitle = "主题包内的 ttf / otf 字体",
                    checked = (parts and MinisThemeCenter.PART_FONT) != 0,
                    onCheckedChange = { MinisThemeCenter.setPart(MinisThemeCenter.PART_FONT, it) },
                    showDivider = true,
                )
                SettingsSwitchRow(
                    title = "输入栏",
                    subtitle = "输入栏背景色 / 背景图",
                    checked = (parts and MinisThemeCenter.PART_INPUT) != 0,
                    onCheckedChange = { MinisThemeCenter.setPart(MinisThemeCenter.PART_INPUT, it) },
                    showDivider = false,
                )
            }
        }

        SettingsSection(
            header = "导入",
            footer = "支持美化中心 / Operit 的 theme.json 主题包（zip）、老式皮肤素材包（skin_chat_background 等），以及 ttf / otf 字体。",
        ) {
            SettingsValueRow(
                title = if (busy) "导入中…" else "导入主题包或字体",
                value = "",
                onClick = if (busy) null else ({ picker.launch(arrayOf("*/*")) }),
                showDivider = false,
            )
        }

        if (themes.isNotEmpty()) {
            SettingsSection(header = "已导入主题（${themes.size}）") {
                themes.forEachIndexed { idx, spec ->
                    ThemePackRow(
                        spec = spec,
                        isActive = active?.id == spec.id,
                        onApply = {
                            MinisThemeCenter.applyTheme(spec.id)
                            message = "已应用：${spec.name}"
                        },
                        onDelete = {
                            MinisThemeCenter.deleteTheme(spec.id)
                            message = "已删除：${spec.name}"
                        },
                        showDivider = idx < themes.lastIndex,
                    )
                }
            }
        }

        message?.let { msg ->
            SettingsSection(header = "提示") {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemePackRow(
    spec: MinisThemeSpec,
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit,
    showDivider: Boolean,
) {
    val context = LocalContext.current
    val thumb = remember(spec.id, spec.backgroundImage) {
        spec.backgroundImage?.let { n ->
            MinisThemeCenter.assetPath(spec, n)?.let { decodeThemeBitmap(it, 256) }
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(spec.primaryColor?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                )
                val parts = buildList {
                    if (spec.backgroundImage != null) add("壁纸")
                    if (spec.userBubbleImage != null || spec.userBubbleColor != null || spec.userTextColor != null ||
                        spec.aiBubbleImage != null || spec.aiBubbleColor != null
                    ) add("气泡")
                    if (spec.inputImage != null || spec.inputColor != null) add("输入栏")
                    if (spec.fontFile != null) add("字体")
                }
                if (parts.isNotEmpty()) {
                    Text(
                        text = parts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isActive) {
                Text(
                    text = "使用中",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            } else {
                TextButton(onClick = onApply) { Text("应用") }
            }
            TextButton(onClick = onDelete) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )
        }
    }
}
