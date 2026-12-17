package dev.neroxx08.neardrop.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.neroxx08.neardrop.data.AppSettings
import dev.neroxx08.neardrop.ui.glass.catalog.LiquidButton
import dev.neroxx08.neardrop.ui.glass.rememberEnter
import dev.neroxx08.neardrop.ui.theme.HaloGold
import dev.neroxx08.neardrop.ui.theme.Starlight
import dev.neroxx08.neardrop.ui.theme.TabAccent
import dev.neroxx08.neardrop.util.ReleaseNote

/**
 * Full-screen "What's new": shown after the app is updated, and opened again
 * from Settings. Lists the changes of the installed version, with a liquid
 * glass OK button at the bottom.
 */
@Composable
fun WhatsNewScreen(
    backdrop: Backdrop,
    note: ReleaseNote,
    onOk: () -> Unit,
) {
    BackHandler { onOk() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 24.dp),
        ) {
            Column(modifier = Modifier.rememberEnter()) {
                Text("What's new", style = MaterialTheme.typography.displaySmall, color = Starlight)
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "V${note.version}",
                        style = MaterialTheme.typography.labelMedium,
                        color = HaloGold,
                    )
                    Text(
                        text = note.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Starlight.copy(alpha = 0.6f),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                note.changes.forEachIndexed { index, change ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rememberEnter(delayMillis = 80 + index * 55, slide = 14.dp)
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 9.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TabAccent),
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(
                            text = change,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Starlight.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            LiquidButton(
                onClick = onOk,
                backdrop = backdrop,
                tint = AppSettings.theme.buttonTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .rememberEnter(delayMillis = 260),
            ) {
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}
