package com.sxsbsxs.biliandyt.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.components.TonalButton
import com.sxsbsxs.biliandyt.ui.theme.Dimens

@Composable
fun HomeScreen(
    url: String,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val links = remember(url) {
        runCatching { LinkInputParser.extractUrls(url) }.getOrDefault(emptyList())
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.pageHorizontal, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("添加下载", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("粘贴视频链接、分享文案或 BV / av 号")
                        },
                        minLines = 4,
                        maxLines = 7,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = MaterialTheme.shapes.medium,
                        trailingIcon = {
                            if (url.isNotEmpty()) {
                                TextButton(onClick = { onUrlChange("") }) { Text("清空") }
                            }
                        }
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TonalButton(
                            "粘贴",
                            onClick = { clipboard.getText()?.text?.let(onUrlChange) }
                        )
                        Text(
                            if (links.isEmpty()) "支持多条链接和混合文字"
                            else "已识别 ${links.size} 条链接",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PrimaryButton(
                        if (links.size > 1) "解析 ${links.size} 条链接" else "解析视频",
                        onClick = onAdd,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = links.isNotEmpty()
                    )
                }
            }
        }
        item {
            Text(
                "支持 Bilibili、YouTube，以及 yt-dlp 支持的其他公开视频站点。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
