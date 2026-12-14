package net.matasar.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import androidx.emoji2.emojipicker.RecentEmojiProvider
import net.matasar.keyboard.R
import net.matasar.keyboard.ime.DictationState
import net.matasar.keyboard.ime.KeyboardController
import net.matasar.keyboard.layout.*
import net.matasar.keyboard.ui.theme.LocalKeyboardColors

internal val controlsHeight = 48.dp

@Composable
internal fun PhoneControls(controller: KeyboardController, actions: ToolbarActions, room: SideRoom) {
    val colors = LocalKeyboardColors.current
    val left = controller.globeSide == GlobeSide.LEFT
    Box(Modifier.fillMaxWidth().height(controlsHeight).absolutePadding(left = room.left, right = room.right)) {
        if (controller.dictationState != DictationState.IDLE) {
            val listening = controller.dictationState == DictationState.LISTENING
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.fill_cancel),
                Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                    .size(48.dp).combinedClickable(onClick = actions::cancelDictation).padding(11.dp),
                tint = colors.onKey)
            val status = stringResource(when (controller.dictationState) {
                DictationState.PREPARING -> R.string.voice_preparing
                DictationState.LISTENING -> R.string.voice_listening
                else -> R.string.voice_processing
            })
            val detail = if (listening) controller.voiceDraft.ifEmpty { status } else status
            Text("${controller.voiceLabel} · $detail", color = colors.onKey,
                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 50.dp))
            if (listening) {
                Icon(painterResource(R.drawable.ic_check), stringResource(R.string.voice_stop),
                    Modifier.align(if (left) Alignment.CenterEnd else Alignment.CenterStart)
                        .size(48.dp).combinedClickable(onClick = actions::startVoiceInput).padding(10.dp),
                    tint = colors.onKey)
            }
        } else if (controller.emojiOpen) {
            Text("ABC", color = colors.onKey, modifier = Modifier.align(Alignment.CenterStart)
                .combinedClickable(onClick = { controller.emojiOpen = false }).padding(14.dp))
            Icon(painterResource(R.drawable.ic_backspace), stringResource(R.string.a11y_key_backspace),
                Modifier.align(Alignment.CenterEnd).size(48.dp).combinedClickable(onClick = {
                    controller.onKey(backspaceKey())
                }).padding(12.dp), tint = colors.onKey)
        } else {
            val target = if (controller.withGlobe) stringResource(R.string.a11y_key_switch_to, controller.globeTarget().nativeName)
                else stringResource(R.string.a11y_key_next_language)
            Icon(painterResource(R.drawable.ic_globe), target,
                Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                    .size(48.dp).combinedClickable(
                        onClick = { controller.onKey(languageKey) },
                        onLongClickLabel = stringResource(R.string.a11y_action_choose_language),
                        onLongClick = { controller.onKeyLongPress(languageKey) },
                    ).padding(11.dp), tint = colors.onKey)
            if (controller.showVoiceKey) {
                Icon(painterResource(R.drawable.ic_mic), stringResource(R.string.settings_voice_input),
                    Modifier.align(if (left) Alignment.CenterEnd else Alignment.CenterStart)
                        .size(48.dp).combinedClickable(onClick = actions::startVoiceInput).padding(11.dp),
                    tint = colors.onKey)
            }
        }
    }
}

// Do not persist typed emoji, including those entered in private fields.
private object NoHistory : RecentEmojiProvider {
    override fun recordSelection(emoji: String) = Unit
    override suspend fun getRecentEmojiList(): List<String> = emptyList()
}

@Composable
internal fun EmojiPanel(controller: KeyboardController, modifier: Modifier) {
    AndroidView(
        modifier = modifier.background(LocalKeyboardColors.current.background),
        factory = { context ->
            EmojiPickerView(context).apply {
                setRecentEmojiProvider(NoHistory)
                setOnEmojiPickedListener { item ->
                    controller.onKey(Key(item.emoji, KeyAction.Text(item.emoji)))
                }
            }
        },
    )
}
