package com.janetseran.idlecultsimulator.auth

data class GoogleAccountState(
    val isConnected: Boolean = false,
    val email: String? = null,
    val displayName: String? = null,
    val iconImageUri: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val autoPromptDismissed: Boolean = false
)
