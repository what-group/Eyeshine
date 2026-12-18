package app.eyeshine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.eyeshine.ui.EyeshineRoot
import app.eyeshine.ui.theme.Appearance
import app.eyeshine.ui.theme.EyeshineTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val appearance by container.appearance.collectAsState()
            SystemBars(appearance)
            EyeshineTheme(appearance) {
                EyeshineRoot(container)
            }
        }
    }

    @Composable
    private fun SystemBars(appearance: Appearance) {
        val system = isSystemInDarkTheme()
        val dark = appearance == Appearance.DARK || (appearance == Appearance.SYSTEM && system)
        val view = LocalView.current
        SideEffect {
            val bars = WindowCompat.getInsetsController(window, view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
}
