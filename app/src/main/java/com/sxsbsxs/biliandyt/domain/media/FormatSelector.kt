package com.sxsbsxs.biliandyt.domain.media
enum class FormatPreference { BEST_VIDEO,BALANCED,SMALLEST,AUDIO_ONLY }
object FormatSelector {
 fun select(formats:List<FormatInfo>,preference:FormatPreference):FormatInfo? { val all=formats.filter{it.isSelectable};if(all.isEmpty())return null;val eligible=when(preference){FormatPreference.AUDIO_ONLY->all.filter{it.kind==MediaKind.AUDIO_ONLY||it.videoCodec.isNullOrBlank()};else->all.filter{it.kind!=MediaKind.AUDIO_ONLY}};return(eligible.ifEmpty{all}).maxWithOrNull(compareBy<FormatInfo>{score(it,preference)}.thenBy{it.height?:0}.thenBy{it.bitrate?:0L}) }
 private fun score(f:FormatInfo,p:FormatPreference):Long=when(p){FormatPreference.BEST_VIDEO->(f.height?:0)*1_000_000L+(f.bitrate?:0);FormatPreference.BALANCED->(f.height?:0)*10_000L+(f.bitrate?:0)/100;FormatPreference.SMALLEST->-(f.fileSize?:Long.MAX_VALUE/4);FormatPreference.AUDIO_ONLY->f.bitrate?:0}
}