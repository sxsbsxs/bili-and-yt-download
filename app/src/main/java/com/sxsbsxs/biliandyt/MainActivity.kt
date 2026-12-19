package com.sxsbsxs.biliandyt
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.sxsbsxs.biliandyt.data.db.AppDatabase
import com.sxsbsxs.biliandyt.domain.DownloadRepository
import com.sxsbsxs.biliandyt.engine.DownloadManager
import com.sxsbsxs.biliandyt.ui.AppRoot
import com.sxsbsxs.biliandyt.ui.theme.BiliAndYtTheme
import kotlinx.coroutines.launch
class MainActivity:ComponentActivity() {
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  enableEdgeToEdge()
  val db=AppDatabase.getInstance(applicationContext)
  val repository=DownloadRepository(db.downloadTaskDao())
  val manager=DownloadManager(repository)
  lifecycleScope.launch { manager.recoverAfterProcessStart() }
  val sharedUrl=if(intent?.action==Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) else null
  setContent { BiliAndYtTheme(dynamicColor=false) { AppRoot(repository,manager,sharedUrl) } }
 }
}
