package io.github.youndie.mutant.type

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle

// Made at its first use: Compose has no text of its own before a scene has registered it.
@OptIn(ExperimentalTextApi::class)
private val unhinted by lazy {
    PlatformTextStyle(
        null,
        PlatformParagraphStyle(
            FontRasterizationSettings(
                FontSmoothing.AntiAlias,
                FontHinting.None,
                subpixelPositioning = true,
                autoHintingForced = false,
            ),
        ),
    )
}

internal actual fun platformTextRaster(): PlatformTextStyle? = unhinted
