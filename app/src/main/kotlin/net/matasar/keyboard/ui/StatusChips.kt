package net.matasar.keyboard.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.matasar.keyboard.R
import net.matasar.keyboard.ime.ClipboardImage
import net.matasar.keyboard.ime.KeyboardController
import net.matasar.keyboard.ui.theme.LocalKeyboardColors

@Composable
internal fun ImageChip(image: ClipboardImage, paste: () -> Unit) {
    val colors = LocalKeyboardColors.current
    val label = stringResource(R.string.paste_image)
    Box(Modifier.height(38.dp).widthIn(max = 82.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(colors.chip).clickable(role = Role.Button, onClick = paste).padding(3.dp),
        contentAlignment = Alignment.Center) {
        image.thumbnail?.let {
            Image(it.asImageBitmap(), label, Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)),
                contentScale = ContentScale.Crop)
        } ?: Icon(painterResource(R.drawable.ic_clipboard), label, tint = colors.onChip)
    }
}

@Composable
internal fun VoiceStatus(controller: KeyboardController, status: String, listening: Boolean, modifier: Modifier) {
    val colors = LocalKeyboardColors.current
    val ink = if (listening) Color.White else colors.onChip
    Row(modifier.clip(CircleShape).background(if (listening) Color(0xFFAD203A) else colors.chip)
        .padding(horizontal = 12.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (listening) {
            val pulse = rememberInfiniteTransition(label = "recording")
            val alpha by pulse.animateFloat(0.4f, 1f,
                infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "recording dot")
            Box(Modifier.size(10.dp).background(ink.copy(alpha = alpha), CircleShape))
        } else {
            CircularProgressIndicator(Modifier.size(15.dp), color = ink, strokeWidth = 2.dp)
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(status, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(controller.voiceLabel + if (controller.voiceDraft.isEmpty()) "" else " · " + controller.voiceDraft,
                color = ink, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
