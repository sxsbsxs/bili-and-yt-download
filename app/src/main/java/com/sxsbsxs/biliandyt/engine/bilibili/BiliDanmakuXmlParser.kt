package com.sxsbsxs.biliandyt.engine.bilibili
import com.sxsbsxs.biliandyt.engine.bilibili.model.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
object BiliDanmakuXmlParser {
 fun parse(xml:String,limit:Int=100000):List<BiliDanmakuCue>{require(limit in 1..500000);val p=XmlPullParserFactory.newInstance().newPullParser();p.setInput(StringReader(xml));val out=ArrayList<BiliDanmakuCue>();while(p.eventType!=XmlPullParser.END_DOCUMENT&&out.size<limit){if(p.eventType==XmlPullParser.START_TAG&&p.name=="d"){val a=p.getAttributeValue(null,"p")?.split(',').orEmpty();val text=p.nextText().trim();val sec=a.getOrNull(0)?.toDoubleOrNull();val type=a.getOrNull(1)?.toIntOrNull();val size=a.getOrNull(2)?.toIntOrNull();val color=a.getOrNull(3)?.toIntOrNull();if(sec!=null&&sec>=0&&type!=null&&size!=null&&color!=null&&text.isNotBlank())out+=BiliDanmakuCue(sec,when(type){4->DanmakuMode.BOTTOM;5->DanmakuMode.TOP;else->DanmakuMode.SCROLL},size.coerceIn(12,64),color.coerceIn(0,0xFFFFFF),text.take(300))};p.next()};return out}
}