package com.paperledger.core.design

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate

val LocalToday = staticCompositionLocalOf { LocalDate.now() }
