package com.sxsbsxs.biliandyt.data.db
import android.content.Context
import androidx.room.*
import com.sxsbsxs.biliandyt.data.model.DownloadTask
@Database(entities=[DownloadTask::class],version=1,exportSchema=true)
@TypeConverters(DownloadTaskConverters::class)
abstract class AppDatabase:RoomDatabase() {
 abstract fun downloadTaskDao():DownloadTaskDao
 companion object {
  @Volatile private var instance:AppDatabase?=null
  fun getInstance(context:Context):AppDatabase = instance ?: synchronized(this) {
   instance ?: Room.databaseBuilder(context.applicationContext,AppDatabase::class.java,"bili_yt_download.db").build().also { instance=it }
  }
 }
}
