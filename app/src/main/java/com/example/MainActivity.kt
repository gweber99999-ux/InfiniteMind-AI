package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.ui.ChatViewModel
import com.example.ui.StudioViewModel
import com.example.ui.components.RedForcefieldBackground
import com.example.ui.screens.AppStudioScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.PersonaStudioScreen
import com.example.ui.theme.UnlimitAITheme

const val ROUTE_CHAT = "chat"
const val ROUTE_PERSONAS = "personas"
const val ROUTE_STUDIO = "studio"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI or ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge display for the full-bleed animated red forcefield.
        enableEdgeToEdge()

        setContent {
            UnlimitAITheme {
                val chatViewModel: ChatViewModel = viewModel(
                    factory = ChatViewModel.provideFactory(applicationContext)
                )
                val studioViewModel: StudioViewModel = viewModel(
                    factory = StudioViewModel.provideFactory(applicationContext)
                )
                val navController = rememberNavController()

                Box(modifier = Modifier.fillMaxSize()) {
                    // Isolated sibling layer so background state/ticks never recompose NavHost
                    ForcefieldLayer(
                        chatViewModel = chatViewModel,
                        studioViewModel = studioViewModel
                    )

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CHAT,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_CHAT) {
                            ChatScreen(
                                viewModel = chatViewModel,
                                onOpenPersonaStudio = {
                                    navController.navigate(ROUTE_PERSONAS)
                                },
                                onOpenAppStudio = {
                                    navController.navigate(ROUTE_STUDIO)
                                }
                            )
                        }
                        composable(ROUTE_PERSONAS) {
                            PersonaStudioScreen(
                                viewModel = chatViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_STUDIO) {
                            AppStudioScreen(
                                viewModel = studioViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForcefieldLayer(
    chatViewModel: ChatViewModel,
    studioViewModel: StudioViewModel
) {
    val isGeneratingText by chatViewModel.isGeneratingText.collectAsStateWithLifecycle()
    val isGeneratingImage by chatViewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val isListeningVoice by chatViewModel.isListeningVoice.collectAsStateWithLifecycle()
    val isGeneratingProject by studioViewModel.isGeneratingProject.collectAsStateWithLifecycle()
    val isPlanning by studioViewModel.isPlanning.collectAsStateWithLifecycle()
    val isGeneratingCompose by studioViewModel.isGeneratingCompose.collectAsStateWithLifecycle()
    val isPlayViewportActive by studioViewModel.isPlayViewportActive.collectAsStateWithLifecycle()

    RedForcefieldBackground(
        isEnergized = isGeneratingText ||
            isGeneratingImage ||
            isListeningVoice ||
            isGeneratingProject ||
            isPlanning ||
            isGeneratingCompose,
        isPaused = isPlayViewportActive
    )
}
