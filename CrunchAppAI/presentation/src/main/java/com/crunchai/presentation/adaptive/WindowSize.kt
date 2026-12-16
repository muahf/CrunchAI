package com.crunchai.presentation.adaptive

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ширина окна для адаптивных раскладок (телефон / планшет). */
val LocalWindowWidthSizeClass = compositionLocalOf { WindowWidthSizeClass.Compact }

val WindowWidthSizeClass.usesTwoPane: Boolean
    get() = this != WindowWidthSizeClass.Compact

val WindowWidthSizeClass.contentMaxWidth: Dp
    get() =
        when (this) {
            WindowWidthSizeClass.Compact -> Dp.Unspecified
            WindowWidthSizeClass.Medium -> 720.dp
            else -> 960.dp
        }
