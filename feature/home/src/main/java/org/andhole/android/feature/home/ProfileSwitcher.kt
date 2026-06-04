package org.andhole.android.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.andhole.android.core.designsystem.components.AhCard
import org.andhole.android.core.designsystem.theme.AhTheme
import org.andhole.android.data.db.entity.ProfileEntity

/**
 * Profile switcher row: shows the active profile plus tap-to-switch chips for the rest. Long-press
 * (here: a "+" chip) opens a small dialog to create a new profile. Single-active model — Pi-hole's
 * Group Management compressed to one-at-a-time semantics.
 */
@Composable
fun ProfileSwitcher(
    profiles: List<ProfileEntity>,
    activeProfileId: Long,
    onSelect: (Long) -> Unit,
    onCreate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreate by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_profile_switcher"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.home_profile),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(profiles) { profile ->
                    ProfileChip(
                        label = profile.name,
                        active = profile.id == activeProfileId,
                        onClick = { onSelect(profile.id) },
                        modifier = Modifier.testTag("profile_chip_${profile.id}"),
                    )
                }
                items(listOf("__new__")) {
                    ProfileChip(
                        label = stringResource(R.string.home_profile_new),
                        active = false,
                        onClick = {
                            draftName = ""
                            showCreate = true
                        },
                        modifier = Modifier.testTag("profile_chip_new"),
                    )
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(stringResource(R.string.home_profile_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text(stringResource(R.string.home_profile_name_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_create_name"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = draftName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreate(trimmed)
                            showCreate = false
                        }
                    },
                    modifier = Modifier.testTag("profile_create_confirm"),
                ) { Text(stringResource(R.string.home_profile_create)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(stringResource(R.string.home_profile_cancel)) }
            },
        )
    }
}

@Composable
private fun ProfileChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AhTheme.colors
    val bg = if (active) c.accent else Color.Transparent
    val fg = if (active) c.accentInk else c.accent
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, c.accent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(text = label, style = AhTheme.text.pill, color = fg)
    }
}
