package com.sxsbsxs.biliandyt.engine.bilibili.model
data class BiliQualitySpec(val qn:Int,val label:String,val minHeight:Int,val premium:Boolean=false)
object BiliQualityCatalog {
 val all=listOf(BiliQualitySpec(127,"8K",4320,true),BiliQualitySpec(126,"杜比视界",2160,true),BiliQualitySpec(125,"HDR",1080,true),BiliQualitySpec(120,"4K",2160,true),BiliQualitySpec(116,"1080P 60帧",1080,true),BiliQualitySpec(112,"1080P+",1080,true),BiliQualitySpec(80,"1080P",1080),BiliQualitySpec(74,"720P 60帧",720),BiliQualitySpec(64,"720P",720),BiliQualitySpec(32,"480P",480),BiliQualitySpec(16,"360P",360))
 fun fromQn(qn:Int)=all.firstOrNull{it.qn==qn}
 fun bestAvailable(qns:Collection<Int>,preferred:Int):BiliQualitySpec? { val a=qns.mapNotNull(::fromQn);return a.firstOrNull{it.qn==preferred}?:a.maxByOrNull{it.minHeight*1000+it.qn} }
}