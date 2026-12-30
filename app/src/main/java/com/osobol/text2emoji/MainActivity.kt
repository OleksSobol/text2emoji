package com.osobol.text2emoji

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osobol.text2emoji.translator.DictionaryTranslator
import com.osobol.text2emoji.translator.EmojiTranslator
import com.osobol.text2emoji.translator.TranslationMode
import com.osobol.text2emoji.ui.theme.Text2emojiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Text2emojiTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Text2EmojiScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun Text2EmojiScreen(
    modifier: Modifier = Modifier,
    translator: EmojiTranslator = remember { DictionaryTranslator() }
) {
    val context = LocalContext.current

    // State: rememberSaveable keeps these alive across screen rotation too.
    var inputText by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(TranslationMode.EMOJI_ONLY) }

    // Derived value: re-calculated automatically when inputText or mode changes.
    val emojiOutput = translator.translate(inputText, mode).toDisplayString()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "text2emoji",
            style = MaterialTheme.typography.headlineMedium
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
             FilterChip(
                selected = mode == TranslationMode.EMOJI_ONLY,
                onClick = { mode = TranslationMode.EMOJI_ONLY },
                label = { Text("Emoji only") }
            )
            FilterChip(
                selected = mode == TranslationMode.TEXT_AND_EMOJI,
                onClick = { mode = TranslationMode.TEXT_AND_EMOJI },
                label = { Text("Text + Emoji") }
            )
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { newText -> inputText = newText },
            label = { Text("Type something...") },
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = emojiOutput.ifEmpty { "Your emojis will appear here" },
            fontSize = when {
                emojiOutput.isEmpty() -> 16.sp
                mode == TranslationMode.EMOJI_ONLY -> 32.sp
                else -> 22.sp
            },
            lineHeight = when {
                emojiOutput.isEmpty() -> 24.sp
                mode == TranslationMode.EMOJI_ONLY -> 42.sp
                else -> 32.sp
            }
        )

        Button(
            onClick = { copyToClipboard(context, emojiOutput) },
            enabled = emojiOutput.isNotEmpty()
        ) {
            Text("Copy")
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("text2emoji", text)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
}
    

@Preview(showBackground = true)
@Composable
fun Text2EmojiScreenPreview() {
    Text2emojiTheme {
        Text2EmojiScreen()
    }
}