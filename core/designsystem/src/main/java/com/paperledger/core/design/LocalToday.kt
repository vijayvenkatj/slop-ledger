package com.paperledger.core.design

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate

/**
 * Today's date as one observable value for the whole compose tree. LedgerApp refreshes it when
 * the app returns to the foreground and just after midnight, so a screen left open overnight
 * never keeps showing yesterday as "today". Non-composable code (repository, widget, reminders)
 * keeps calling `Dates.today()` directly.
 */
val LocalToday = staticCompositionLocalOf { LocalDate.now() }
