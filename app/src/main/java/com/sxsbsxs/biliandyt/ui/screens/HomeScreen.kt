package com.sxsbsxs.biliandyt.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.data.model.DownloadTask
import com.sxsbsxs.biliandyt.engine.LinkInputParser
import com.sxsbsxs.biliandyt.ui.components.PrimaryButton
import com.sxsbsxs.biliandyt.ui.theme.Dimens
@Composable
fun HomeScreen(url:String,onUrlChange:(String)->Unit,onAdd:()->Unit,recentTasks:List<DownloadTask>,onShowDownloads:()->Unit){
 val clipboard=androidx.compose.ui.platform.LocalClipboardManager.current
 val links=remember(url){runCatching{LinkInputParser.extractUrls(url)}.getOrDefault(emptyList())}
 val recent=remember(recentTasks){recentTasks.sortedByDescending{it.updatedAt}.take(3)}
 LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=Dimens.pageHorizontal,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
  item{Text("添加下载",style=MaterialTheme.typography.headlineMedium)}
  item{
   ElevatedCard(shape=MaterialTheme.shapes.medium,colors=CardDefaults.elevatedCardColors(containerColor=MaterialTheme.colorScheme.surface)){
    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
     OutlinedTextField(value=url,onValueChange=onUrlChange,modifier=Modifier.fillMaxWidth(),placeholder={Text("粘贴视频链接、分享文案或 BV / av 号")},minLines=2,maxLines=4,textStyle=MaterialTheme.typography.bodyMedium.copy(fontFamily=FontFamily.Monospace,lineBreak=LineBreak.Simple),visualTransformation=BreakAnywhereVisualTransformation,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri),shape=MaterialTheme.shapes.medium,trailingIcon={if(url.isNotEmpty())IconButton(onClick={onUrlChange("")}){Icon(Icons.Outlined.Close,contentDescription="清空链接")}})
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
      OutlinedButton(onClick={clipboard.getText()?.text?.let(onUrlChange)?:Unit},modifier=Modifier.weight(1f).height(48.dp),shape=MaterialTheme.shapes.medium){Text("粘贴链接")}
      PrimaryButton("解析并下载",onAdd,modifier=Modifier.weight(1.35f).height(48.dp),enabled=links.isNotEmpty())
     }
     Text(if(links.isEmpty())"支持多条链接、B站分享文案和 YouTube 链接" else "已识别 ${links.size} 条链接，可逐条选择格式",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
   }
  }
  item{
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text("最近下载",style=MaterialTheme.typography.titleMedium);TextButton(onClick=onShowDownloads){Text("全部任务")}}
   if(recent.isEmpty()){
    Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.45f)){
     Column(Modifier.fillMaxWidth().padding(vertical=26.dp,horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
      Text("还没有下载记录",style=MaterialTheme.typography.titleSmall)
      Text("粘贴视频链接，解析后即可开始下载。",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     }
    }
   }else{
    ElevatedCard(shape=MaterialTheme.shapes.medium){Column{recent.forEachIndexed{index,task->
     if(index>0)HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
     TextButton(onClick=onShowDownloads,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),contentPadding=PaddingValues(horizontal=14.dp,vertical=8.dp)){
      Column(Modifier.fillMaxWidth()){
       Text(task.title?:task.sourceUrl,maxLines=1,color=MaterialTheme.colorScheme.onSurface)
       Text((if(task.sourceType.name=="BILIBILI")"B站" else if(task.sourceType.name=="YOUTUBE")"YouTube" else "其他站点")+" · "+task.status.name.lowercase(),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      }
     }
    }}}
   }
  }
 }
}

/**
 * Adds zero-width break opportunities between grapheme code points in the visual
 * representation only. The actual field value remains untouched for URL parsing,
 * paste, and download submission.
 */
private object BreakAnywhereVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val transformed = StringBuilder(source.length * 2)
        val originalToTransformed = IntArray(source.length + 1)
        val transformedToOriginal = ArrayList<Int>(source.length * 2 + 1)
        var sourceIndex = 0

        while (sourceIndex < source.length) {
            val codePoint = source.codePointAt(sourceIndex)
            val width = Character.charCount(codePoint)
            val transformedStart = transformed.length
            repeat(width) { offset ->
                originalToTransformed[sourceIndex + offset] = transformedStart + offset
                transformedToOriginal.add(sourceIndex + offset)
            }
            transformed.appendCodePoint(codePoint)
            sourceIndex += width
            originalToTransformed[sourceIndex] = transformed.length

            if (sourceIndex < source.length &&
                source[sourceIndex] != ' ' &&
                source[sourceIndex] != '\n' &&
                source[sourceIndex] != '\r' &&
                source[sourceIndex] != '\t'
            ) {
                transformed.append('\u200B')
                transformedToOriginal.add(sourceIndex)
            }
        }

        originalToTransformed[source.length] = transformed.length
        transformedToOriginal.add(source.length)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                originalToTransformed[offset.coerceIn(0, source.length)]

            override fun transformedToOriginal(offset: Int): Int =
                transformedToOriginal[offset.coerceIn(0, transformedToOriginal.lastIndex)]
        }
        return TransformedText(AnnotatedString(transformed.toString()), mapping)
    }
}
