package app.kivo.pass

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import app.kivo.pass.ui.KivoRoot
import app.kivo.pass.ui.KivoTheme

class MainActivity : AppCompatActivity() {
    private val vm: AppViewModel by viewModels()
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            KivoTheme {
                val secure = vm.settings.secureScreen
                SideEffect {
                    if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                KivoRoot(vm)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt != 0L) {
            val away = SystemClock.elapsedRealtime() - stoppedAt
            if (!vm.suppressLock && vm.unlocked && away >= vm.settings.autoLockSec * 1000L) vm.lock()
            stoppedAt = 0L
        }
        vm.suppressLock = false
    }
}
