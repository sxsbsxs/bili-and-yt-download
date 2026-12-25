package com.sxsbsxs.biliandyt.data.db
import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sxsbsxs.biliandyt.data.model.DownloadTask
@Database(entities=[DownloadTask::class],version=2,exportSchema=true)
@TypeConverters(DownloadTaskConverters::class)
abstract class AppDatabase:RoomDatabase() {
 abstract fun downloadTaskDao():DownloadTaskDao
 companion object {
  val MIGRATION_1_2 = object : Migration(1, 2) {
   override fun migrate(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE download_tasks ADD COLUMN scheduledAt INTEGER")
   }
  }
  @Volatile private var instance:AppDatabase?=null
  fun getInstance(context:Context):AppDatabase = instance ?: synchronized(this) {
   instance ?: Room.databaseBuilder(context.applicationContext,AppDatabase::class.java,"bili_yt_download.db")
    .addMigrations(MIGRATION_1_2)
    .build().also { instance=it }
  }
 }
}
