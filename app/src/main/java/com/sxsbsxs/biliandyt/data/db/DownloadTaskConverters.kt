package com.sxsbsxs.biliandyt.data.db
import androidx.room.TypeConverter
import com.sxsbsxs.biliandyt.data.model.*
class DownloadTaskConverters {
 @TypeConverter fun statusToString(v:DownloadStatus)=v.name
 @TypeConverter fun stringToStatus(v:String)=DownloadStatus.valueOf(v)
 @TypeConverter fun sourceToString(v:SourceType)=v.name
 @TypeConverter fun stringToSource(v:String)=SourceType.valueOf(v)
 @TypeConverter fun engineToString(v:EngineType)=v.name
 @TypeConverter fun stringToEngine(v:String)=EngineType.valueOf(v)
}
