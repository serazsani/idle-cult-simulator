package com.janetseran.idlecultsimulator.auth

import android.app.Activity
import android.content.Context
import com.janetseran.idlecultsimulator.R
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.games.PlayGames
import com.google.android.gms.games.PlayGamesSdk
import com.google.android.gms.games.Player

object PlayGamesAuthManager {

    fun initSdk(context: Context) {
        try {
            PlayGamesSdk.initialize(context)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun isPlaceholderAppId(context: Context): Boolean {
        return try {
            val appId = context.getString(R.string.game_services_project_id)
            appId == "123456789000" || appId.isBlank()
        } catch (_: Exception) {
            true
        }
    }

    fun checkAuthentication(
        activity: Activity,
        onResult: (isConnected: Boolean, playerId: String?, displayName: String?, iconUri: String?, errorMessage: String?) -> Unit
    ) {
        if (isPlaceholderAppId(activity)) {
            onResult(
                false,
                null,
                null,
                null,
                "Google Play Games is not configured (placeholder '123456789000' used). Please set your Play Console App ID in strings.xml and register SHA-1."
            )
            return
        }

        try {
            val gamesSignInClient = PlayGames.getGamesSignInClient(activity)
            gamesSignInClient.isAuthenticated.addOnCompleteListener { task ->
                if (task.isSuccessful && (task.result?.isAuthenticated == true)) {
                    fetchPlayerDetails(activity, onResult)
                } else {
                    val errorMsg = parseApiException(task.exception)
                    onResult(false, null, null, null, errorMsg)
                }
            }
        } catch (e: Exception) {
            onResult(false, null, null, null, e.localizedMessage ?: "Check authentication failed")
        }
    }

    fun signIn(
        activity: Activity,
        onResult: (isConnected: Boolean, playerId: String?, displayName: String?, iconUri: String?, errorMessage: String?) -> Unit
    ) {
        if (isPlaceholderAppId(activity)) {
            onResult(
                false,
                null,
                null,
                null,
                "Google Play Games App ID is placeholder '123456789000'. Please set your real Google Play Console App ID in strings.xml and link SHA-1 in Play Console."
            )
            return
        }

        try {
            val gamesSignInClient = PlayGames.getGamesSignInClient(activity)
            gamesSignInClient.signIn().addOnCompleteListener { task ->
                if (task.isSuccessful && (task.result?.isAuthenticated == true)) {
                    fetchPlayerDetails(activity, onResult)
                } else {
                    val errorMsg = parseApiException(task.exception)
                    onResult(false, null, null, null, errorMsg)
                }
            }
        } catch (e: Exception) {
            onResult(false, null, null, null, e.localizedMessage ?: "Sign-in failed")
        }
    }

    private fun fetchPlayerDetails(
        activity: Activity,
        onResult: (isConnected: Boolean, playerId: String?, displayName: String?, iconUri: String?, errorMessage: String?) -> Unit
    ) {
        try {
            val playersClient = PlayGames.getPlayersClient(activity)
            playersClient.currentPlayer.addOnCompleteListener { task ->
                if (task.isSuccessful && task.result != null) {
                    val player: Player = task.result
                    val pId = player.playerId
                    val name = player.displayName
                    val iconUriStr = player.iconImageUri?.toString()
                    onResult(true, pId, name, iconUriStr, null)
                } else {
                    val errorMsg = parseApiException(task.exception)
                    onResult(false, null, null, null, errorMsg)
                }
            }
        } catch (e: Exception) {
            onResult(false, null, null, null, e.localizedMessage ?: "Failed to fetch player details")
        }
    }

    private fun parseApiException(e: Exception?): String {
        if (e is ApiException) {
            return when (e.statusCode) {
                10 -> "Google Play Games misconfigured (DEVELOPER_ERROR 10). Package name 'com.janetseran.idlecultsimulator' or signing SHA-1 fingerprint is not linked in Google Play Console."
                26502 -> "Google Play Games project not found (26502). Check game_services_project_id in strings.xml."
                4 -> "Sign-in required or cancelled by user."
                17 -> "Google Play Games API not connected or unavailable."
                else -> "Play Games error (code ${e.statusCode}): ${e.localizedMessage ?: "Authentication failed"}"
            }
        }
        return e?.localizedMessage ?: "Sign-in unavailable or cancelled."
    }
}
