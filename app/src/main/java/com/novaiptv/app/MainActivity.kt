package com.novaiptv.app

import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.navigation.AppNavGraph
import com.novaiptv.app.navigation.AppSession
import com.novaiptv.app.navigation.Screen
import com.novaiptv.app.player.VlcEngine
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.nova
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var lastExitPress = 0L

    /** خروج با دو بار زدن پشت سر هم، بدون پنجرهٔ تأیید. */
    internal fun requestExit() {
        val now = SystemClock.elapsedRealtime()
        if (lastExitPress != 0L && now - lastExitPress < 2000L) {
            finish()
        } else {
            lastExitPress = now
            Toast.makeText(
                applicationContext,
                "برای خروج دوباره بزنید  Press again to exit",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val crashPrefs = applicationContext.getSharedPreferences("crash_report", MODE_PRIVATE)
        setContent {
            val session = remember { AppSession(applicationContext) }
            val coroutineScope = rememberCoroutineScope()
            var crashText by remember { mutableStateOf(crashPrefs.getString("last", null)) }

            LaunchedEffect(session) {
                session.playlistRepository.load()
                session.userDataRepository.load()
            }

            var currentScreen by session.currentScreen
            var continueJob by session.continueJob

            // Play live queue and record history
            val playQueue: (Screen, List<com.novaiptv.app.navigation.QueueItem>, Int) -> Unit =
                { fromScreen, queue, index ->
                    val item = session.playQueue(fromScreen, queue, index)
                    if (item != null) {
                        coroutineScope.launch {
                            session.userDataRepository.addToHistory(item.playlistId, item.channel)
                        }
                    }
                }

            continueJob?.let { job ->
                val cancel = {
                    job.cancel()
                    continueJob = null
                }
                NovaChoiceDialog(
                    title = "در حال بارگذاری…  Loading…",
                    options = listOf(ChoiceOption("لغو  Cancel") { cancel() }),
                    onDismiss = { cancel() }
                )
            }

            BackHandler(enabled = currentScreen == Screen.HOME) { requestExit() }

            BackHandler(enabled = currentScreen != Screen.HOME) {
                if (currentScreen == Screen.EDIT_PLAYLIST) {
                    session.editingPlaylistId.value = null
                }
                currentScreen = session.goBackFrom(currentScreen)
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (session.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                NovaIptvTheme {
                    val crash = crashText
                    if (crash != null) {
                        CrashScreen(
                            text = crash,
                            onDismiss = {
                                crashPrefs.edit().remove("last").apply()
                                crashText = null
                            }
                        )
                    } else {
                        AppNavGraph(
                            session = session,
                            coroutineScope = coroutineScope,
                            playQueue = playQueue
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) VlcEngine.release()
    }
}

@Composable
private fun CrashScreen(text: String, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF101418))
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Text(
            text = "CRASH REPORT - screenshot this",
            color = nova(0xFFFF6B6B),
            fontSize = 16.sp
        )
        Button(onClick = onDismiss, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Continue")
        }
        SelectionContainer {
            Text(
                text = text.take(3500),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    }
}
