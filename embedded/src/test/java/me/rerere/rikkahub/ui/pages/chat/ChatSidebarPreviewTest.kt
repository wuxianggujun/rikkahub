package me.rerere.rikkahub.ui.pages.chat

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.dokar.sonner.rememberToasterState
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import me.rerere.asr.ASRState
import me.rerere.rikkahub.AppScope
import me.rerere.rikkahub.R
import me.rerere.rikkahub.Screen
import me.rerere.rikkahub.data.datastore.Settings
import me.rerere.rikkahub.data.datastore.getCurrentAssistant
import me.rerere.rikkahub.data.db.AppDatabase
import me.rerere.rikkahub.data.files.FilesManager
import me.rerere.rikkahub.data.model.Conversation
import me.rerere.rikkahub.data.repository.FilesRepository
import me.rerere.rikkahub.ui.components.ai.ChatInput
import me.rerere.rikkahub.ui.context.LocalASRState
import me.rerere.rikkahub.ui.context.LocalEmbeddedHost
import me.rerere.rikkahub.ui.context.LocalNavController
import me.rerere.rikkahub.ui.context.LocalSettings
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.rikkahub.ui.context.Navigator
import me.rerere.rikkahub.ui.hooks.ChatInputState
import me.rerere.rikkahub.ui.hooks.CustomAsrState
import me.rerere.rikkahub.ui.theme.RikkahubTheme
import me.rerere.rikkahub.utils.SoundEffectPlayer
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders production chat components with empty test data; no model requests or device access. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "zh-rCN-w800dp-h900dp", manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChatSidebarPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var database: AppDatabase
    private lateinit var appScope: AppScope
    private lateinit var sounds: SoundEffectPlayer

    @Before
    fun createLocalDependencies() {
        val context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        appScope = AppScope()
        sounds = SoundEffectPlayer(context)
        val filesManager = FilesManager(context, FilesRepository(database.managedFileDao()), appScope)
        startKoin { modules(module {
            single { sounds }
            single { filesManager }
        }) }
    }

    @After
    fun releaseLocalDependencies() {
        stopKoin()
        sounds.release()
        appScope.cancel()
        database.close()
    }

    @Test
    fun renderSidebarBeforeProviderConfiguration() {
        lateinit var hostView: View
        compose.setContent {
            hostView = LocalView.current
            val settings = remember { Settings(providers = emptyList()) }
            val assistant = settings.getCurrentAssistant()
            val conversation = remember { Conversation.ofId(kotlin.uuid.Uuid.random(), assistant.id) }
            val hazeState = rememberHazeState()
            val asr = remember { object : CustomAsrState {
                override val state: StateFlow<ASRState> = MutableStateFlow(ASRState())
                override fun start(onTranscriptChange: (String) -> Unit) = Unit
                override fun stop() = Unit
                override fun cleanup() = Unit
            } }
            RikkahubTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF03DAC6),
                    background = Color(0xFF121212),
                    surface = Color(0xFF121212),
                ),
                darkMode = true,
                syncSystemBars = false,
            ) {
                CompositionLocalProvider(
                    LocalEmbeddedHost provides true,
                    LocalSettings provides settings,
                    LocalASRState provides asr,
                    LocalToaster provides rememberToasterState(),
                    LocalNavController provides remember { Navigator(mutableListOf(Screen.Chat(conversation.id.toString()))) },
                ) {
                    Scaffold(
                        modifier = Modifier.size(300.dp, 600.dp).testTag("sidebar-preview"),
                        topBar = {
                            ChatTopBar(
                                title = "",
                                subtitle = null,
                                drawerState = rememberDrawerState(DrawerValue.Closed),
                                bigScreen = false,
                                previewMode = false,
                                showNavigationIcon = false,
                                embedded = true,
                                onEditTitle = {},
                                onTogglePreview = {},
                                onNewChat = {},
                                onOpenHistory = {},
                                onOpenSettings = {},
                            )
                        },
                        bottomBar = {
                            ChatInput(
                                state = remember { ChatInputState() },
                                loading = false,
                                settings = settings,
                                assistant = assistant,
                                chatModel = null,
                                providerAvailable = false,
                                unavailableMessage = stringResource(R.string.chat_model_not_selected),
                                hazeState = hazeState,
                                enableSearch = false,
                                onToggleSearch = {},
                                onUpdateChatModel = {},
                                onUpdateAssistant = {},
                                onUpdateSearchService = {},
                                onMoreClick = {},
                                onCancelClick = {},
                                onSendClick = {},
                                onLongSendClick = {},
                            )
                        },
                    ) { padding ->
                        ChatList(
                            innerPadding = padding,
                            conversation = conversation,
                            state = rememberLazyListState(),
                            loading = false,
                            previewMode = false,
                            settings = settings,
                            hazeState = hazeState,
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("chat_input").assertIsDisplayed()
        val output = File("build/reports/embedded-ui/chat-sidebar-unconfigured-zh.png")
        val bounds = compose.onNodeWithTag("sidebar-preview").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            saveChatComponentScreenshot(hostView, bounds, output)
        }
    }
}
