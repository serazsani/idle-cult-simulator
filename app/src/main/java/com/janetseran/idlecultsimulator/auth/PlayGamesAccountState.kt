package com.janetseran.idlecultsimulator.auth

data class PlayGamesAccountState(
    val isConnected: Boolean = false,
    val playerId: String? = null,
    val displayName: String? = null,
    val iconImageUri: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val autoPromptDismissed: Boolean = false
)
