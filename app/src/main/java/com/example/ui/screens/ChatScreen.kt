package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AiPersonaEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.ui.ChatViewModel
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.personaIconForKey
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonSurfaceVariant
import com.example.ui.theme.DeepRuby
import com.example.ui.theme.DimRose
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmberCoral
import com.example.ui.theme.ErrorAmberRed
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SmokyGlassSurface
import com.example.ui.theme.UserCrimsonBubble
import com.example.ui.theme.WarmWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onOpenPersonaStudio: () -> Unit,
    onOpenAppStudio: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val personas by viewModel.personas.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val activePersona by viewModel.activePersona.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val selectedAttachmentPath by viewModel.selectedAttachmentPath.collectAsStateWithLifecycle()
    val isImageGenMode by viewModel.isImageGenMode.collectAsStateWithLifecycle()
    val isGeneratingText by viewModel.isGeneratingText.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val autoSpeakReplies by viewModel.autoSpeakReplies.collectAsStateWithLifecycle()
    val isListeningVoice by viewModel.isListeningVoice.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()

    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var permissionDeniedNotice by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNotice = null
            viewModel.toggleVoiceInput()
        } else {
            permissionDeniedNotice = "Mikrofon-Zugriff wurde verweigert. Bitte in den App-Einstellungen erlauben."
        }
    }

    if (drawerState.isOpen) {
        BackHandler {
            scope.launch { drawerState.close() }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatHistoryDrawer(
                sessions = sessions,
                activeSessionId = activeSessionId,
                personas = personas,
                activePersona = activePersona,
                onSelectSession = { id ->
                    viewModel.selectSession(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteSession = { id -> viewModel.deleteSession(id) },
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onOpenPersonaStudio = {
                    scope.launch { drawerState.close() }
                    onOpenPersonaStudio()
                },
                onOpenAppStudio = {
                    scope.launch { drawerState.close() }
                    onOpenAppStudio()
                }
            )
        }
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                UnlimitTopBar(
                    activePersona = activePersona,
                    autoSpeakReplies = autoSpeakReplies,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOpenPersonaStudio = onOpenPersonaStudio,
                    onOpenAppStudio = onOpenAppStudio,
                    onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                    onNewChat = { viewModel.startNewChat() }
                )
            },
            bottomBar = {
                ChatComposerBar(
                    text = composerText,
                    attachmentPath = selectedAttachmentPath,
                    isImageGenMode = isImageGenMode,
                    isBusy = isGeneratingText || isGeneratingImage,
                    isListeningVoice = isListeningVoice,
                    onTextChange = viewModel::onComposerTextChange,
                    onToggleImageMode = viewModel::toggleImageGenMode,
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearAttachment = viewModel::clearAttachment,
                    onToggleVoice = {
                        val hasAudio = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) {
                            viewModel.toggleVoiceInput()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onSend = { viewModel.sendPrompt() }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    val activeError = errorBanner ?: voiceError ?: permissionDeniedNotice
                    AnimatedVisibility(
                        visible = activeError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        activeError?.let { errText ->
                            ErrorNoticeBanner(
                                message = errText,
                                onDismiss = {
                                    permissionDeniedNotice = null
                                    viewModel.dismissError()
                                }
                            )
                        }
                    }

                    if (messages.isEmpty() && !isGeneratingText && !isGeneratingImage) {
                        EmptyForcefieldHero(
                            activePersona = activePersona,
                            personas = personas,
                            onSelectPersona = viewModel::selectPersona,
                            onStarterPrompt = { prompt, imageMode ->
                                viewModel.applyStarterPrompt(prompt, imageMode)
                            },
                            onOpenPersonaStudio = onOpenPersonaStudio,
                            onOpenAppStudio = onOpenAppStudio,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val listState = rememberLazyListState()
                        LaunchedEffect(messages.size, streamingReply.length / 120, isGeneratingImage) {
                            val targetIndex = (messages.size + if (isGeneratingText || isGeneratingImage) 1 else 0) - 1
                            if (targetIndex >= 0) {
                                listState.animateScrollToItem(targetIndex)
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatMessageCard(
                                    message = msg,
                                    isSpeaking = speakingMessageId == msg.id,
                                    onSpeakToggle = {
                                        viewModel.toggleSpeakMessage(msg.id, msg.text)
                                    },
                                    onImageClick = { path -> previewImagePath = path },
                                    onEditWithAi = { path -> viewModel.useImageForEdit(path) },
                                    onCopyContent = { label, content ->
                                        viewModel.saveCopiedText(label, content, "CHAT")
                                    },
                                    onRetry = { viewModel.retryFromError(msg) }
                                )
                            }

                            if (isGeneratingText) {
                                item(key = "streaming_indicator") {
                                    StreamingAssistantCard(streamingText = streamingReply)
                                }
                            }

                            if (isGeneratingImage) {
                                item(key = "image_generating_indicator") {
                                    ImageGeneratingCard()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewImagePath?.let { path ->
        FullScreenImageDialog(
            imagePath = path,
            onDismiss = { previewImagePath = null },
            onEditWithAi = {
                viewModel.useImageForEdit(path)
                previewImagePath = null
            }
        )
    }
}

@Composable
private fun UnlimitTopBar(
    activePersona: AiPersonaEntity?,
    autoSpeakReplies: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenPersonaStudio: () -> Unit,
    onOpenAppStudio: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onNewChat: () -> Unit
) {
    Surface(
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, CrimsonBorder),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_drawer_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Chat-Verlauf öffnen",
                    tint = WarmWhite
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenPersonaStudio)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("persona_picker_button")
            ) {
                Text(
                    text = "UnlimitAI",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = personaIconForKey(activePersona?.iconKey ?: "spark"),
                        contentDescription = null,
                        tint = ElectricCrimson,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = activePersona?.name ?: "Unlimit Core",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmberCoral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onOpenAppStudio,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_app_studio_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = "App- und Spiele-Studio öffnen",
                    tint = EmberCoral
                )
            }

            IconButton(
                onClick = onToggleAutoSpeak,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("auto_tts_toggle")
            ) {
                Icon(
                    imageVector = if (autoSpeakReplies) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = if (autoSpeakReplies) {
                        "Automatische Sprachausgabe deaktivieren"
                    } else {
                        "Automatische Sprachausgabe aktivieren"
                    },
                    tint = if (autoSpeakReplies) ElectricCrimson else MutedSilver
                )
            }

            IconButton(
                onClick = onNewChat,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Neuen Chat starten",
                    tint = WarmWhite
                )
            }
        }
    }
}

@Composable
private fun ChatHistoryDrawer(
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    personas: List<AiPersonaEntity>,
    activePersona: AiPersonaEntity?,
    onSelectSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onNewChat: () -> Unit,
    onOpenPersonaStudio: () -> Unit,
    onOpenAppStudio: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = Color(0xF511080B),
        drawerContentColor = WarmWhite,
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_unlimit_icon_1796291040085),
                    contentDescription = "UnlimitAI Logo",
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Column {
                    Text(
                        text = "UnlimitAI",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmWhite
                    )
                    Text(
                        text = "Lokal gespeichert · Kein Login",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onNewChat,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCrimson,
                    contentColor = WarmWhite
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_new_chat_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Neuer Chat", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                onClick = onOpenPersonaStudio,
                shape = RoundedCornerShape(14.dp),
                color = CrimsonSurfaceVariant,
                border = BorderStroke(1.dp, CrimsonBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_persona_studio_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = EmberCoral
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KI-Persönlichkeiten",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmWhite
                        )
                        Text(
                            text = "${personas.size} Modi · Aktiv: ${activePersona?.name ?: "Standard"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                onClick = onOpenAppStudio,
                shape = RoundedCornerShape(14.dp),
                color = UserCrimsonBubble,
                border = BorderStroke(1.dp, ElectricCrimson),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_app_studio_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = ElectricCrimson
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App- & Spiele-Studio",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmWhite
                        )
                        Text(
                            text = "Spiele bauen, testen & APK-ZIP exportieren",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = CrimsonBorder)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "GESPEICHERTE CHATS",
                style = MaterialTheme.typography.labelSmall,
                color = DimRose
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Noch keine gespeicherten Chats.\nStarte einfach eine Unterhaltung.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sessions, key = { it.id }) { session ->
                        val isSelected = session.id == activeSessionId
                        Surface(
                            onClick = { onSelectSession(session.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) UserCrimsonBubble else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, ElectricCrimson) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("session_item_${session.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = if (isSelected) ElectricCrimson else MutedSilver,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteSession(session.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_session_${session.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Chat löschen",
                                        tint = MutedSilver,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyForcefieldHero(
    activePersona: AiPersonaEntity?,
    personas: List<AiPersonaEntity>,
    onSelectPersona: (Long) -> Unit,
    onStarterPrompt: (prompt: String, enableImageMode: Boolean) -> Unit,
    onOpenPersonaStudio: () -> Unit,
    onOpenAppStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = SmokyGlassSurface,
            border = BorderStroke(1.5.dp, ElectricCrimson),
            modifier = Modifier.size(74.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.img_unlimit_icon_1796291040085),
                    contentDescription = "UnlimitAI Kraftfeld-Kern",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Bereit ohne Limits.",
            style = MaterialTheme.typography.displaySmall,
            color = WarmWhite
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = activePersona?.tagline ?: "Wissen, Code, Bildanalyse, KI-Kunst & Sprache in einem Studio.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSilver
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (personas.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(personas, key = { it.id }) { persona ->
                    val selected = persona.id == activePersona?.id
                    Surface(
                        onClick = { onSelectPersona(persona.id) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) UserCrimsonBubble else SmokyGlassSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) ElectricCrimson else CrimsonBorder
                        ),
                        modifier = Modifier.testTag("hero_persona_chip_${persona.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = personaIconForKey(persona.iconKey),
                                contentDescription = null,
                                tint = if (selected) ElectricCrimson else MutedSilver,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = persona.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmWhite
                            )
                        }
                    }
                }

                item(key = "add_persona_chip") {
                    Surface(
                        onClick = onOpenPersonaStudio,
                        shape = RoundedCornerShape(999.dp),
                        color = SmokyGlassSurface,
                        border = BorderStroke(1.dp, CrimsonBorder),
                        modifier = Modifier.testTag("hero_create_persona_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = EmberCoral,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Eigene KI",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmberCoral
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StarterActionCard(
                    title = "Code-Hilfe",
                    subtitle = "Kotlin Flow & Architektur",
                    icon = Icons.Rounded.Code,
                    onClick = {
                        onStarterPrompt(
                            "Schreibe mir ein sauberes Kotlin-Beispiel für ein StateFlow-Repository mit Fehlerbehandlung.",
                            false
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("starter_chip_code")
                )
                StarterActionCard(
                    title = "KI-Bildstudio",
                    subtitle = "Bild per Prompt erzeugen",
                    icon = Icons.Rounded.Brush,
                    onClick = {
                        onStarterPrompt(
                            "Ein leuchtender roter Energie-Kristall im dunklen Weltraum, ultradetailliert",
                            true
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("starter_chip_image")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StarterActionCard(
                    title = "App & Spiel bauen",
                    subtitle = "Live spielen & APK-Projekt",
                    icon = Icons.Rounded.SportsEsports,
                    onClick = onOpenAppStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("starter_chip_studio")
                )
                StarterActionCard(
                    title = "Persona-Studio",
                    subtitle = "Eigenen System-Prompt bauen",
                    icon = Icons.Rounded.Tune,
                    onClick = onOpenPersonaStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("starter_chip_persona")
                )
            }
        }
    }
}

@Composable
private fun StarterActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, CrimsonBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricCrimson,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = WarmWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessageEntity,
    isSpeaking: Boolean,
    onSpeakToggle: () -> Unit,
    onImageClick: (String) -> Unit,
    onEditWithAi: (String) -> Unit,
    onCopyContent: (label: String, content: String) -> Unit,
    onRetry: () -> Unit
) {
    val isUser = message.role == "USER"
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = if (isUser) UserCrimsonBubble else SmokyGlassSurface,
            border = BorderStroke(
                1.dp,
                if (message.errorMessage != null) ErrorAmberRed else CrimsonBorder
            ),
            modifier = Modifier.widthIn(max = if (isUser) 320.dp else 640.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.imagePath != null) {
                    val file = remember(message.imagePath) { File(message.imagePath) }
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = if (message.isGeneratedImage) {
                                "KI-generiertes Bild"
                            } else {
                                "Angehängtes Bild"
                            },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onImageClick(message.imagePath) }
                                .testTag("message_image_${message.id}")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                if (message.errorMessage != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorAmberRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = message.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorAmberRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("retry_message_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = ElectricCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Erneut versuchen", color = ElectricCrimson)
                    }
                } else if (isUser) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = WarmWhite
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = {
                                onCopyContent("Eingabe: ${message.text.take(30)}", message.text)
                                copied = true
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("copy_user_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = if (copied) "Kopiert" else "Nachricht kopieren",
                                tint = if (copied) ElectricCrimson else MutedSilver,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    MarkdownMessageContent(
                        content = message.text,
                        onCopyCode = { lang, code ->
                            onCopyContent("Code (${lang.uppercase()})", code)
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (message.imagePath != null) {
                            TextButton(
                                onClick = { onEditWithAi(message.imagePath) },
                                modifier = Modifier.testTag("edit_generated_image_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = EmberCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Bearbeiten",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmberCoral
                                )
                            }
                        }

                        IconButton(
                            onClick = onSpeakToggle,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("speak_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) {
                                    Icons.Rounded.Stop
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isSpeaking) "Vorlesen stoppen" else "Antwort vorlesen",
                                tint = if (isSpeaking) ElectricCrimson else MutedSilver,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                onCopyContent(
                                    "UnlimitAI: ${message.text.take(28)}",
                                    message.text
                                )
                                copied = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_message_${message.id}")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = if (copied) "Kopiert" else "Antwort kopieren",
                                tint = if (copied) ElectricCrimson else MutedSilver,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantCard(streamingText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp),
            color = SmokyGlassSurface,
            border = BorderStroke(1.dp, ElectricCrimson.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (streamingText.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ElectricCrimson
                        )
                        Text(
                            text = "UnlimitAI denkt nach…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )
                    }
                } else {
                    MarkdownMessageContent(content = streamingText)
                }
            }
        }
    }
}

@Composable
private fun ImageGeneratingCard() {
    val infinite = rememberInfiniteTransition(label = "img_gen_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "img_pulse_alpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SmokyGlassSurface,
            border = BorderStroke(1.2.dp, ElectricCrimson.copy(alpha = pulseAlpha)),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    ElectricCrimson.copy(alpha = pulseAlpha * 0.45f),
                                    DeepRuby.copy(alpha = 0.18f),
                                    ObsidianBackground
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = ElectricCrimson,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "KI-Bild wird generiert…",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmWhite
                        )
                        Text(
                            text = "Kann ca. 30–60 Sekunden dauern",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorNoticeBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xEE2B0B11),
        border = BorderStroke(1.dp, ErrorAmberRed),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = ErrorAmberRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = WarmWhite,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fehlermeldung schließen",
                    tint = MutedSilver
                )
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    text: String,
    attachmentPath: String?,
    isImageGenMode: Boolean,
    isBusy: Boolean,
    isListeningVoice: Boolean,
    onTextChange: (String) -> Unit,
    onToggleImageMode: () -> Unit,
    onPickImage: () -> Unit,
    onClearAttachment: () -> Unit,
    onToggleVoice: () -> Unit,
    onSend: () -> Unit
) {
    val micScale by rememberInfiniteTransition(label = "mic_pulse").animateFloat(
        initialValue = 1.0f,
        targetValue = if (isListeningVoice) 1.18f else 1.0f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "mic_scale"
    )

    Surface(
        color = SmokyGlassSurface,
        border = BorderStroke(1.dp, if (isImageGenMode) ElectricCrimson else CrimsonBorder),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onToggleImageMode,
                    shape = RoundedCornerShape(999.dp),
                    color = if (isImageGenMode) ElectricCrimson else CrimsonSurfaceVariant,
                    border = BorderStroke(1.dp, CrimsonBorder),
                    modifier = Modifier.testTag("image_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = WarmWhite,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isImageGenMode) "Bildstudio aktiv" else "Bildstudio",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmWhite
                        )
                    }
                }

                if (attachmentPath != null) {
                    val file = remember(attachmentPath) { File(attachmentPath) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSurfaceVariant,
                        border = BorderStroke(1.dp, ElectricCrimson)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Ausgewähltes Bild",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = "Bild bereit",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmWhite
                            )
                            IconButton(
                                onClick = onClearAttachment,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Bild entfernen",
                                    tint = MutedSilver,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onPickImage,
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = "Bild aus Galerie anhängen",
                        tint = MutedSilver
                    )
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            text = when {
                                isListeningVoice -> "Ich höre zu…"
                                isImageGenMode -> "Beschreibe dein Wunschbild…"
                                else -> "Frag UnlimitAI alles…"
                            },
                            color = DimRose
                        )
                    },
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (!isBusy && (text.isNotBlank() || attachmentPath != null)) onSend()
                    }),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCrimson,
                        unfocusedBorderColor = CrimsonBorder,
                        focusedContainerColor = Color(0x990C0608),
                        unfocusedContainerColor = Color(0x990C0608),
                        focusedTextColor = WarmWhite,
                        unfocusedTextColor = WarmWhite,
                        cursorColor = ElectricCrimson
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prompt_input")
                )

                IconButton(
                    onClick = onToggleVoice,
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .scale(micScale)
                        .testTag("voice_input_button")
                ) {
                    Icon(
                        imageVector = if (isListeningVoice) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = if (isListeningVoice) "Spracheingabe stoppen" else "Spracheingabe starten",
                        tint = if (isListeningVoice) ElectricCrimson else MutedSilver
                    )
                }

                val canSend = !isBusy && (text.isNotBlank() || attachmentPath != null)
                Surface(
                    onClick = { if (canSend) onSend() },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) ElectricCrimson else CrimsonSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = WarmWhite
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Nachricht senden",
                                tint = WarmWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenImageDialog(
    imagePath: String,
    onDismiss: () -> Unit,
    onEditWithAi: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = Color(0xF5070406),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bildvorschau",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Vorschau schließen",
                            tint = WarmWhite
                        )
                    }
                }

                AsyncImage(
                    model = File(imagePath),
                    contentDescription = "Vollbild-Vorschau",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onEditWithAi,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCrimson,
                        contentColor = WarmWhite
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mit KI weiterbearbeiten", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
