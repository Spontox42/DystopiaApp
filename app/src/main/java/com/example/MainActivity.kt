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
import com.example.model.FestivalDay
import com.example.ui.DystopiaScreen
import com.example.ui.theme.DystopiaTheme
import com.example.util.AlertHelper

data class WidgetDeepLinkRequest(
    val nonce: Long,
    val tab: ActiveTab?,
    val day: FestivalDay?,
)

class MainActivity : ComponentActivity() {
    private var widgetDeepLinkRequest by mutableStateOf<WidgetDeepLinkRequest?>(null)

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
                    widgetDeepLinkRequest = widgetDeepLinkRequest,
                    onConsumeWidgetDeepLinkRequest = { widgetDeepLinkRequest = null },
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
        if (intent == null) return
        val tabKey = intent.getStringExtra(EXTRA_TARGET_TAB)
        val dayKey = intent.getStringExtra(EXTRA_TARGET_DAY)
        val tab = tabKey?.let { key -> ActiveTab.entries.firstOrNull { it.key == key } }
        val day = dayKey?.let { key -> FestivalDay.entries.firstOrNull { it.key == key } }
        if (tab == null && day == null) return
        widgetDeepLinkRequest = WidgetDeepLinkRequest(
            nonce = System.nanoTime(),
            tab = tab,
            day = day,
        )
        intent.removeExtra(EXTRA_TARGET_TAB)
        intent.removeExtra(EXTRA_TARGET_DAY)
    }

    companion object {
        const val EXTRA_TARGET_TAB = "com.example.extra.TARGET_TAB"
        const val EXTRA_TARGET_DAY = "com.example.extra.TARGET_DAY"
    }
}
