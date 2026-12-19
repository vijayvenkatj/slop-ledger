package com.paperledger.core.design

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

data class SnackState(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

class SnackbarController {
    var current by mutableStateOf<SnackState?>(null)
        private set

    private var nextId = 0L

    fun show(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        nextId += 1
        current = SnackState(nextId, message, actionLabel, onAction)
    }

    fun dismiss() {
        current = null
    }
}

val LocalSnackbar = staticCompositionLocalOf<SnackbarController> { error("SnackbarController not provided") }
