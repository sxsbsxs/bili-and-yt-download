package com.sxsbsxs.biliandyt.engine.bilibili.model
enum class DanmakuMode { SCROLL,TOP,BOTTOM }
data class BiliDanmakuCue(val timeSeconds:Double,val mode:DanmakuMode,val fontSize:Int,val colorRgb:Int,val text:String){init{require(timeSeconds>=0&&fontSize>0&&colorRgb in 0..0xFFFFFF&&text.isNotBlank())}}