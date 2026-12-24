package com.janetseran.idlecultsimulator.game

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class GoogleDriveSaveManager(private val context: Context) {

    private fun getDriveService(): Drive? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        val credential = GoogleAccountCredential.usingOAuth2(
            context,
            setOf(DriveScopes.DRIVE_APPDATA)
        )
        credential.selectedAccount = account.account
        return Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("Idle Cult Simulator").build()
    }

    suspend fun uploadSaveToCloud(saveDataJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val driveService = getDriveService()
                ?: return@withContext Result.failure(Exception("Not signed in to Google"))

            val fileList = driveService.files().list()
                .setSpaces("appDataFolder")
                .setQ("name = 'idle_cult_save.json' and trashed = false")
                .execute()

            val content = ByteArrayContent(
                "application/json",
                saveDataJson.toByteArray(StandardCharsets.UTF_8)
            )

            val existingFile = fileList.files?.firstOrNull()
            if (existingFile != null) {
                driveService.files().update(existingFile.id, null, content).execute()
            } else {
                val metadata = com.google.api.services.drive.model.File().apply {
                    name = "idle_cult_save.json"
                    parents = listOf("appDataFolder")
                }
                driveService.files().create(metadata, content).execute()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadSaveFromCloud(): Result<String?> = withContext(Dispatchers.IO) {
        try {
            val driveService = getDriveService()
                ?: return@withContext Result.failure(Exception("Not signed in to Google"))

            val fileList = driveService.files().list()
                .setSpaces("appDataFolder")
                .setQ("name = 'idle_cult_save.json' and trashed = false")
                .execute()

            val existingFile = fileList.files?.firstOrNull()
                ?: return@withContext Result.success(null)

            val outputStream = ByteArrayOutputStream()
            driveService.files().get(existingFile.id).executeMediaAndDownloadTo(outputStream)
            val jsonString = outputStream.toString(StandardCharsets.UTF_8.name())

            Result.success(jsonString)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
