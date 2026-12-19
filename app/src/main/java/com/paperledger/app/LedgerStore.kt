package com.paperledger.app

import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class LedgerStore(
    repository: LedgerRepository,
    settingsRepository: SettingsRepository,
    scope: CoroutineScope,
) {
    val snapshot: StateFlow<LedgerSnapshot?> = repository.snapshot
        .stateIn(scope, SharingStarted.Eagerly, null)

    val settings: StateFlow<LedgerSettings> = settingsRepository.settings
        .stateIn(scope, SharingStarted.Eagerly, LedgerSettings())

    val deletedTxns: StateFlow<List<Txn>> = repository.deletedTxns
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deletedAutopays: StateFlow<List<Autopay>> = repository.deletedAutopays
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
