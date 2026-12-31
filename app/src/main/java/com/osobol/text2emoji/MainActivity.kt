package com.osobol.text2emoji

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.osobol.text2emoji.translator.CldrDictionaryLoader
import com.osobol.text2emoji.translator.DictionaryTranslator
import com.osobol.text2emoji.translator.EmojiTranslator
import com.osobol.text2emoji.translator.GeminiNanoTranslator
import com.osobol.text2emoji.translator.TranslationMode
import com.osobol.text2emoji.ui.theme.Text2emojiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

class MainActivity : ComponentActivity() {
    private var incomingSharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            incomingSharedText = extractSharedText(intent)
        }
        enableEdgeToEdge()
        setContent {
            val prefs = remember { AppPreferences(applicationContext) }
            var appTheme by rememberSaveable { mutableStateOf(prefs.loadTheme()) }
            val isDark = when (appTheme) {
                AppTheme.SYSTEM -> isSystemInDarkTheme()
                AppTheme.LIGHT -> false
                AppTheme.DARK -> true
            }

            Text2emojiTheme(darkTheme = isDark) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Text2EmojiScreen(
                        modifier = Modifier.padding(innerPadding),
                        appTheme = appTheme,
                        onThemeChange = { newTheme ->
                            appTheme = newTheme
                            prefs.saveTheme(newTheme)
                        },
                        incomingText = incomingSharedText,
                        onConsumeIncomingText = { incomingSharedText = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedText(intent)?.let { shared ->
            incomingSharedText = shared
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Text2EmojiScreen(
    modifier: Modifier = Modifier,
    appTheme: AppTheme = AppTheme.SYSTEM,
    onThemeChange: (AppTheme) -> Unit = {},
    customTranslator: EmojiTranslator? = null,
    incomingText: String? = null,
    onConsumeIncomingText: () -> Unit = {}
) {
    val context = LocalContext.current
    val translator = customTranslator ?: remember(context) {
        DictionaryTranslator(CldrDictionaryLoader.load(context.applicationContext))
    }
    val prefs = remember(context) { AppPreferences(context.applicationContext) }
    val aiTranslator = remember { GeminiNanoTranslator() }
    val scope = rememberCoroutineScope()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var aiStatus by remember { mutableStateOf(FeatureStatus.UNAVAILABLE) }
    var aiOutput by remember { mutableStateOf<String?>(null) }
    var isAiLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        aiStatus = aiTranslator.checkAvailability()
        if (aiStatus == FeatureStatus.AVAILABLE) {
            aiTranslator.warmupIfAvailable()
        }
    }
    DisposableEffect(Unit) {
        onDispose { aiTranslator.close() }
    }

    // Checks if Android's "Display over other apps" and notification permissions are granted.
    // Refreshes automatically when the user comes back from the Settings screen.
    var hasOverlayPermission by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }
    var hasNotificationPermission by remember {
        mutableStateOf(hasPostNotificationPermission(context))
    }
    var isBubbleRunning by remember {
        mutableStateOf(BubbleOverlayService.isRunning)
    }

    fun launchBubble() {
        BubbleOverlayService.start(context)
        isBubbleRunning = true
        showSettings = false
        (context as? ComponentActivity)?.moveTaskToBack(true)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || hasPostNotificationPermission(context)
        launchBubble()
    }

    fun startBubbleWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchBubble()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasNotificationPermission = hasPostNotificationPermission(context)
                isBubbleRunning = BubbleOverlayService.isRunning
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // State: rememberSaveable keeps these alive across screen rotation too.
    var inputText by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(prefs.loadMode()) }
    var bubbleSizeDp by remember { mutableStateOf(prefs.loadBubbleSizeDp()) }
    var bubbleOpacity by remember { mutableStateOf(prefs.loadBubbleOpacity()) }
    var copiedRecently by remember { mutableStateOf(false) }

    LaunchedEffect(incomingText) {
        if (!incomingText.isNullOrBlank()) {
            inputText = incomingText
            onConsumeIncomingText()
        }
    }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1.5.seconds)
            copiedRecently = false
        }
    }

    // Derived value: re-calculated automatically when inputText or mode changes.
    val rawResult = translator.translate(inputText, mode)

    // Holds the last 10 copied results so the user can re-copy them with one tap.
    // listSaver lets rememberSaveable store a mutableStateListOf across rotation.
    val history = rememberSaveable(
        saver = listSaver<SnapshotStateList<String>, String>(
            save = { it.toList() },
            restore = { mutableStateListOf<String>().apply { addAll(it) } }
        )
    ) {
        mutableStateListOf<String>().apply { addAll(prefs.loadHistory()) }
    }

    // Holds which emoji option (0, 1, 2...) the user picked for each word position.
    // Resets automatically whenever inputText changes.
    val selectedChoices = remember(inputText) { mutableStateMapOf<Int, Int>() }

    val activeTokens = rawResult.tokens.mapIndexed { index, token ->
        val allChoices = listOfNotNull(token.emoji) + token.alternatives
        if (allChoices.size <= 1) {
            token
        } else {
            val choiceIndex = selectedChoices[index] ?: 0
            token.copy(emoji = allChoices[choiceIndex])
        }
    }
    val emojiOutput = rawResult.copy(tokens = activeTokens).toDisplayString()
    val displayOutput = aiOutput ?: emojiOutput
    val hasSwappableEmoji = aiOutput == null && activeTokens.any { it.alternatives.isNotEmpty() }

    LaunchedEffect(inputText, mode) {
        aiOutput = null
        copiedRecently = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF7C5DFA), Color(0xFF4F378B))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tile_bubble),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "text2emoji",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FilledTonalIconButton(
                onClick = { showSettings = true },
                modifier = Modifier.semantics { contentDescription = "Settings" }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Settings",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        val modes = listOf(
            TranslationMode.EMOJI_ONLY to "Emoji only",
            TranslationMode.TEXT_AND_EMOJI to "Text + Emoji"
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, (option, label) ->
                SegmentedButton(
                    selected = mode == option,
                    onClick = {
                        mode = option
                        prefs.saveMode(mode)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    label = { Text(label) }
                )
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { newText -> inputText = newText },
            label = { Text("Type something...") },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = if (inputText.isNotEmpty()) {
                {
                    TextButton(
                        onClick = { inputText = "" },
                        modifier = Modifier.semantics { contentDescription = "Clear input text" }
                    ) {
                        Text("Clear")
                    }
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayOutput.isEmpty()) {
                    if (inputText.isBlank()) {
                        Text(
                            text = "Type a message or try an example:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SAMPLE_PHRASES.forEach { sample ->
                                SuggestionChip(
                                    onClick = { inputText = sample },
                                    label = { Text(sample) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "No emojis matched yet — try adding a noun, verb, or switching to Text + Emoji",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (aiOutput != null) {
                    Text(
                        text = aiOutput!!,
                        fontSize = if (mode == TranslationMode.EMOJI_ONLY) 32.sp else 20.sp,
                        lineHeight = if (mode == TranslationMode.EMOJI_ONLY) 42.sp else 30.sp
                    )
                    Text(
                        text = "Translated with on-device Gemini Nano",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeTokens.forEachIndexed { index, token ->
                            val originalToken = rawResult.tokens[index]
                            val allChoices = listOfNotNull(originalToken.emoji) + originalToken.alternatives
                            val canSwap = allChoices.size > 1
                            val label = when (mode) {
                                TranslationMode.EMOJI_ONLY -> token.emoji ?: return@forEachIndexed
                                TranslationMode.TEXT_AND_EMOJI -> {
                                    val emoji = token.emoji
                                    if (emoji != null) {
                                        if (token.original.all { !it.isLetterOrDigit() }) emoji
                                        else "${token.original} $emoji"
                                    } else {
                                        token.original
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (canSwap) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                },
                                border = if (canSwap) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .then(
                                        if (canSwap) {
                                            Modifier
                                                .semantics {
                                                    contentDescription = "$label, tap to swap alternative"
                                                }
                                                .clickable {
                                                    val current = selectedChoices[index] ?: 0
                                                    val next = if (current + 1 < allChoices.size) current + 1 else 0
                                                    selectedChoices[index] = next
                                                }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = if (mode == TranslationMode.EMOJI_ONLY) 32.sp else 19.sp,
                                        lineHeight = if (mode == TranslationMode.EMOJI_ONLY) 38.sp else 26.sp
                                    )
                                }
                            }
                        }
                    }

                    if (hasSwappableEmoji) {
                        Text(
                            text = "Tap any highlighted emoji to swap alternatives",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            copyToClipboard(context, displayOutput)
                            copiedRecently = true
                            history.remove(displayOutput)
                            history.add(0, displayOutput)
                            if (history.size > 10) {
                                history.removeAt(history.lastIndex)
                            }
                            prefs.saveHistory(history)
                        },
                        enabled = displayOutput.isNotEmpty()
                    ) {
                        Icon(
                            painter = painterResource(
                                if (copiedRecently) R.drawable.ic_check else R.drawable.ic_copy
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copiedRecently) "Copied!" else "Copy")
                    }

                    if (displayOutput.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { shareEmojiText(context, displayOutput) }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }

                    if (aiStatus == FeatureStatus.AVAILABLE) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isAiLoading = true
                                    val result = aiTranslator.translate(inputText, mode)
                                    isAiLoading = false
                                    if (result != null) {
                                        aiOutput = result
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "On-device AI failed — using fast dictionary",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            enabled = inputText.isNotBlank() && !isAiLoading
                        ) {
                            Text(if (isAiLoading) "Thinking..." else "AI Enhance")
                        }
                    } else if (aiStatus == FeatureStatus.DOWNLOADABLE || aiStatus == FeatureStatus.DOWNLOADING) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    aiStatus = FeatureStatus.DOWNLOADING
                                    aiTranslator.download()?.collect { status ->
                                        when (status) {
                                            is DownloadStatus.DownloadCompleted -> {
                                                aiStatus = FeatureStatus.AVAILABLE
                                                aiTranslator.warmupIfAvailable()
                                            }
                                            is DownloadStatus.DownloadFailed -> {
                                                aiStatus = FeatureStatus.DOWNLOADABLE
                                                Toast.makeText(
                                                    context,
                                                    "AI model download failed",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            },
                            enabled = aiStatus == FeatureStatus.DOWNLOADABLE
                        ) {
                            Text(if (aiStatus == FeatureStatus.DOWNLOADING) "Downloading AI..." else "Enable AI")
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        history.clear()
                        prefs.clearHistory()
                    }
                ) {
                    Text("Clear")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history) { item ->
                    AssistChip(
                        onClick = { copyToClipboard(context, item) },
                        label = { Text(item) }
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF7C5DFA), Color(0xFF4F378B))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "😀", fontSize = 16.sp)
                        }
                        Text(
                            text = "Floating Bubble",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isBubbleRunning) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        !hasOverlayPermission ->
                            "Use text2emoji inside any chat app, 100% offline. Allow \"Display over other apps\" to enable the floating bubble."
                        isBubbleRunning ->
                            "Bubble is active on your screen. Drag it to the bottom X to dismiss anytime."
                        else ->
                            "Open a quick emoji converter over WhatsApp, Messages, or any app."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasOverlayPermission) {
                    OutlinedButton(
                        onClick = {
                            if (isBubbleRunning) {
                                BubbleOverlayService.stop(context)
                                isBubbleRunning = false
                            } else {
                                startBubbleWithPermissionCheck()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isBubbleRunning) "Stop Bubble" else "Start Bubble")
                    }
                } else {
                    Button(
                        onClick = { openOverlayPermissionSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enable Floating Bubble")
                    }
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppTheme.entries.forEachIndexed { index, option ->
                                SegmentedButton(
                                    selected = appTheme == option,
                                    onClick = { onThemeChange(option) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = AppTheme.entries.size
                                    ),
                                    label = { Text(option.label) }
                                )
                            }
                        }

                        Text(
                            text = "Default mode",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val modeOptions = listOf(
                            TranslationMode.EMOJI_ONLY to "Emoji only",
                            TranslationMode.TEXT_AND_EMOJI to "Text + Emoji"
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modeOptions.forEachIndexed { index, (option, label) ->
                                SegmentedButton(
                                    selected = mode == option,
                                    onClick = {
                                        mode = option
                                        prefs.saveMode(mode)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = modeOptions.size
                                    ),
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Floating Bubble",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Live preview",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier.size(78.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    border = BorderStroke(2.dp, Color.White),
                                    shadowElevation = 4.dp,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .size(bubbleSizeDp.dp)
                                        .alpha(bubbleOpacity)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF7C5DFA), Color(0xFF4F378B))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "😀",
                                            fontSize = (24f * (bubbleSizeDp / AppPreferences.DEFAULT_BUBBLE_SIZE_DP)).sp
                                        )
                                    }
                                }
                            }
                        }

                        if (hasOverlayPermission) {
                            OutlinedButton(
                                onClick = {
                                    if (isBubbleRunning) {
                                        BubbleOverlayService.stop(context)
                                        isBubbleRunning = false
                                    } else {
                                        startBubbleWithPermissionCheck()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isBubbleRunning) "Stop Bubble" else "Start Bubble")
                            }
                        } else {
                            Text(
                                text = "Requires \"Display over other apps\" permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { openOverlayPermissionSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant overlay permission")
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { requestQuickSettingsTile(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add Quick Settings tile")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Bubble size",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${bubbleSizeDp.toInt()} dp",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Slider(
                            value = bubbleSizeDp,
                            onValueChange = { newSize ->
                                bubbleSizeDp = newSize
                                prefs.saveBubbleSizeDp(newSize)
                                BubbleOverlayService.updateAppearance(context)
                            },
                            valueRange = AppPreferences.MIN_BUBBLE_SIZE_DP..AppPreferences.MAX_BUBBLE_SIZE_DP,
                            modifier = Modifier.semantics { contentDescription = "Bubble size" }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Bubble opacity",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${(bubbleOpacity * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Slider(
                            value = bubbleOpacity,
                            onValueChange = { newOpacity ->
                                bubbleOpacity = newOpacity
                                prefs.saveBubbleOpacity(newOpacity)
                                BubbleOverlayService.updateAppearance(context)
                            },
                            valueRange = AppPreferences.MIN_BUBBLE_OPACITY..AppPreferences.MAX_BUBBLE_OPACITY,
                            modifier = Modifier.semantics { contentDescription = "Bubble opacity" }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        history.clear()
                        prefs.clearHistory()
                    },
                    enabled = history.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear recent history")
                }
            }
        }
    }
}

internal fun extractSharedText(intent: Intent?): String? {
    if (intent == null) return null
    val raw = when (intent.action) {
        Intent.ACTION_SEND -> {
            if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT) else null
        }
        Intent.ACTION_PROCESS_TEXT -> {
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        }
        else -> null
    }
    return raw?.trim()?.takeIf { it.isNotEmpty() }
}

private val SAMPLE_PHRASES = listOf(
    "on my way",
    "stuck in traffic",
    "love you too",
    "need coffee"
)

private fun hasPostNotificationPermission(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("text2emoji", text)
    @Suppress("UsePropertyAccessSyntax")
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
}

private fun shareEmojiText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share emojis"))
}

private fun openOverlayPermissionSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    )
    context.startActivity(intent)
}

private fun requestQuickSettingsTile(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        statusBarManager.requestAddTileService(
            ComponentName(context, BubbleTileService::class.java),
            "text2emoji",
            Icon.createWithResource(context, R.drawable.ic_tile_bubble),
            context.mainExecutor
        ) { result ->
            val msg = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                    "Quick Settings tile added!"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                    "Tile is already in Quick Settings"
                else -> null
            }
            if (msg != null) {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
    

@Preview(showBackground = true)
@Composable
fun Text2EmojiScreenPreview() {
    Text2emojiTheme {
        Text2EmojiScreen()
    }
}