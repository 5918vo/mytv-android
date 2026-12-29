package top.yogiczy.mytv.tv

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.tv.material3.Surface
import top.yogiczy.mytv.tv.dlna.DlnaReceiverServer
import top.yogiczy.mytv.tv.ui.App
import top.yogiczy.mytv.tv.ui.theme.MyTVTheme
import top.yogiczy.mytv.tv.ui.utils.Configs
import top.yogiczy.mytv.tv.utlis.HttpServer
import top.yogiczy.mytv.tv.utlis.TvboxProxyServer
import kotlin.system.exitProcess

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, window.decorView).let { insetsController ->
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.hide(WindowInsetsCompat.Type.navigationBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }

            // 屏幕常亮
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            MyTVTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    App(
                        onBackPressed = {
                            finish()
                            exitProcess(0)
                        },
                    )
                }
            }
        }

        HttpServer.remoteKeyDispatcher = { keyCode ->
            runOnUiThread {
                dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
        }
        HttpServer.start(applicationContext)
        TvboxProxyServer.start()
        if (Configs.dlnaCastEnable) {
            DlnaReceiverServer.start(applicationContext)
        }
    }

    override fun onDestroy() {
        DlnaReceiverServer.stop()
        HttpServer.remoteKeyDispatcher = null
        super.onDestroy()
    }
}