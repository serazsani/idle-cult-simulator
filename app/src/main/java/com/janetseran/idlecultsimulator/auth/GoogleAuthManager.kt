package com.janetseran.idlecultsimulator.auth

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import com.janetseran.idlecultsimulator.R

data class GoogleAccountUser(
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
    val account: GoogleSignInAccount? = null
)

class GoogleAuthManager(private val context: Context) {

    private val driveScope = Scope(DriveScopes.DRIVE_APPDATA)

    private val gso: GoogleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(context.getString(R.string.default_web_client_id))
        .requestEmail()
        .requestScopes(driveScope)
        .build()

    private val googleSignInClient: GoogleSignInClient = GoogleSignIn.getClient(context, gso)

    fun getSignInIntent(): Intent {
        return googleSignInClient.signInIntent
    }

    fun getLastSignedInAccount(): GoogleAccountUser? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        return GoogleAccountUser(
            displayName = account.displayName,
            email = account.email,
            photoUrl = account.photoUrl?.toString(),
            account = account
        )
    }

    fun handleSignInResult(data: Intent?): Result<GoogleAccountUser> {
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            if (account != null) {
                Result.success(
                    GoogleAccountUser(
                        displayName = account.displayName,
                        email = account.email,
                        photoUrl = account.photoUrl?.toString(),
                        account = account
                    )
                )
            } else {
                Result.failure(Exception("Google Sign-In returned null account."))
            }
        } catch (e: ApiException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut(onComplete: () -> Unit) {
        googleSignInClient.signOut().addOnCompleteListener {
            onComplete()
        }
    }
}
