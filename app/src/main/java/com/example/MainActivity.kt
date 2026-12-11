package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirebaseAppCheckHelper
import com.example.data.GoogleAuthHelper
import com.example.data.GoogleSignInOutcome
import com.example.model.ActiveTab
import com.example.ui.AuthScreen
import com.example.ui.DystopiaScreen
import com.example.ui.DystopiaViewModel
import com.example.ui.theme.DystopiaTheme
import com.example.util.AlertHelper
import com.example.util.SetAlarmScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

data class WidgetDeepLinkRequest(
    val nonce: Long,
    val tab: ActiveTab?,
    val dayId: String?,
)

class MainActivity : ComponentActivity() {
    private var widgetDeepLinkRequest by mutableStateOf<WidgetDeepLinkRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseAppCheckHelper.configureAppCheck(this, intent)
        AlertHelper.ensureChannel(this)
        handleWidgetIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val authUserFlow = remember {
                callbackFlow {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        trySend(auth.currentUser)
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    awaitClose { Firebase.auth.removeAuthStateListener(listener) }
                }
            }
            val currentUser by authUserFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val activityScope = rememberCoroutineScope()
            var authBusy by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            var autoSignInAttempted by remember { mutableStateOf(false) }

            LaunchedEffect(currentUser) {
                if (currentUser == null && !autoSignInAttempted) {
                    autoSignInAttempted = true
                    authBusy = true
                    GoogleAuthHelper.attemptAutoSignIn(this@MainActivity)
                    authBusy = false
                }
            }

            val signedInUser = currentUser
            if (signedInUser == null) {
                DystopiaTheme {
                    AuthScreen(
                        isLoading = authBusy,
                        errorMessage = authError,
                        onSignInClick = {
                            if (authBusy) return@AuthScreen
                            authError = null
                            authBusy = true
                            activityScope.launch {
                                when (val outcome = GoogleAuthHelper.signInWithGoogle(this@MainActivity)) {
                                    is GoogleSignInOutcome.Success -> {
                                        authError = null
                                    }
                                    GoogleSignInOutcome.Cancelled -> Unit
                                    is GoogleSignInOutcome.Error -> {
                                        authError = outcome.message
                                    }
                                }
                                authBusy = false
                            }
                        },
                    )
                }
            } else {
                key(signedInUser.uid) {
                    val viewModel: DystopiaViewModel = viewModel(
                        key = signedInUser.uid,
                        factory = viewModelFactory {
                            initializer {
                                DystopiaViewModel(application, signedInUser.uid)
                            }
                        },
                    )
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    DystopiaTheme(eventTheme = uiState.activeEvent.theme) {
                        DystopiaScreen(
                            widgetDeepLinkRequest = widgetDeepLinkRequest,
                            onConsumeWidgetDeepLinkRequest = { widgetDeepLinkRequest = null },
                            userDisplayName = signedInUser.displayName ?: signedInUser.email ?: "Utilisateur",
                            userEmail = signedInUser.email,
                            onSignOut = {
                                activityScope.launch {
                                    SetAlarmScheduler.cancelAll(this@MainActivity)
                                    GoogleAuthHelper.signOut(this@MainActivity)
                                }
                            },
                            viewModel = viewModel,
                        )
                    }
                }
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
        val dayId = intent.getStringExtra(EXTRA_TARGET_DAY)
        val tab = tabKey?.let { key -> ActiveTab.entries.firstOrNull { it.key == key } }
        if (tab == null && dayId == null) return
        widgetDeepLinkRequest = WidgetDeepLinkRequest(
            nonce = System.nanoTime(),
            tab = tab,
            dayId = dayId,
        )
        intent.removeExtra(EXTRA_TARGET_TAB)
        intent.removeExtra(EXTRA_TARGET_DAY)
    }

    companion object {
        const val EXTRA_TARGET_TAB = "com.example.extra.TARGET_TAB"
        const val EXTRA_TARGET_DAY = "com.example.extra.TARGET_DAY"
    }
}
