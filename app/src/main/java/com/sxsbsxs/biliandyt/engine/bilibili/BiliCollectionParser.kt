package com.sxsbsxs.biliandyt.engine.bilibili
import com.sxsbsxs.biliandyt.engine.bilibili.model.*
import org.json.JSONObject
object BiliCollectionParser {
 fun parseArchives(root:JSONObject,page:Int,pageSize:Int):BiliCollectionPage {
  require(page>=1&&pageSize>0);val data=root.optJSONObject("data")?:root;val list=data.optJSONArray("archives")?:data.optJSONArray("list")?:data.optJSONArray("medias")
  val entries=buildList { if(list!=null)for(i in 0 until list.length()){val x=list.optJSONObject(i)?:continue;val aid=x.optLong("aid",x.optLong("id",0));if(aid<=0)continue;add(BiliCollectionEntry(aid,x.optString("bvid").takeIf{it.isNotBlank()},x.optString("title").ifBlank{"B站视频 $aid"},x.optString("pic").takeIf{it.isNotBlank()},x.optLong("duration",0).coerceAtLeast(0),x.optInt("videos",1).coerceAtLeast(1)))} }
  val p=data.optJSONObject("page");val total=p?.optInt("count",-1)?.takeIf{it>=0}?:data.optInt("total",-1).takeIf{it>=0};return BiliCollectionPage(entries,page,pageSize,total,total?.let{page*pageSize<it}?: (entries.size>=pageSize))
 }
}