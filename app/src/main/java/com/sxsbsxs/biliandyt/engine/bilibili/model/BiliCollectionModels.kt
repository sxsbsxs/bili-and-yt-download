package com.sxsbsxs.biliandyt.engine.bilibili.model
enum class BiliCollectionKind { SEASON,SERIES,FAVORITE,USER_UPLOADS,WATCH_LATER }
data class BiliCollectionEntry(val aid:Long,val bvid:String?,val title:String,val cover:String?,val durationSeconds:Long,val pageCount:Int=1) { init { require(aid>0&&title.isNotBlank()&&durationSeconds>=0&&pageCount>0) } }
data class BiliCollectionPage(val entries:List<BiliCollectionEntry>,val page:Int,val pageSize:Int,val total:Int?,val hasMore:Boolean) { init { require(page>=1&&pageSize>0&&(total==null||total>=0)) } }