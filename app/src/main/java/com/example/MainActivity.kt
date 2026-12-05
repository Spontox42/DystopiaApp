package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.model.ActiveTab
import com.example.ui.DystopiaScreen
import com.example.ui.theme.DystopiaTheme
import com.example.util.AlertHelper

class MainActivity : ComponentActivity() {
    private var widgetTabRequest by mutableStateOf<Pair<Long, ActiveTab>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlertHelper.ensureChannel(this)
        handleWidgetIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            DystopiaTheme {
                DystopiaScreen(
                    widgetTabRequest = widgetTabRequest,
                    onConsumeWidgetTabRequest = { widgetTabRequest = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        val tabKey = intent?.getStringExtra(EXTRA_TARGET_TAB) ?: return
        val tab = ActiveTab.entries.firstOrNull { it.key == tabKey } ?: return
        widgetTabRequest = System.nanoTime() to tab
        intent.removeExtra(EXTRA_TARGET_TAB)
    }

    companion object {
        const val EXTRA_TARGET_TAB = "com.example.extra.TARGET_TAB"
    }
}
