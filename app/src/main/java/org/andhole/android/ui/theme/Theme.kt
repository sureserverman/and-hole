package org.andhole.android.ui.theme

import androidx.compose.runtime.Composable
import org.andhole.android.core.designsystem.theme.AhTheme
import org.andhole.android.core.designsystem.theme.AhThemeMode

/**
 * Compatibility wrapper retained for tests and any other callers; delegates to [AhTheme]. The
 * production app provides [mode] from AppPreferences.themeMode via MainActivity; tests pass the
 * default (AUTO) which preserves pre-picker behavior.
 */
@Composable
fun PiholeTheme(
    mode: AhThemeMode = AhThemeMode.AUTO,
    content: @Composable () -> Unit,
) {
    AhTheme(mode = mode, content = content)
}
