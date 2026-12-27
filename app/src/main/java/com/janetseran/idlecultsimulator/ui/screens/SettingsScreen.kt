package com.janetseran.idlecultsimulator.ui.screens

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janetseran.idlecultsimulator.auth.GoogleAccountState
import com.janetseran.idlecultsimulator.ui.NumberFormatMode
import com.janetseran.idlecultsimulator.ui.components.MenuBackgroundTile
import com.janetseran.idlecultsimulator.ui.theme.BlueGear
import com.janetseran.idlecultsimulator.ui.theme.BrightPurpleBorder
import com.janetseran.idlecultsimulator.ui.theme.FaithPurple

@Composable
fun SettingsScreen(
    currentFormatMode: NumberFormatMode,
    onFormatModeSelected: (NumberFormatMode) -> Unit,
    modifier: Modifier = Modifier,
    maxOfflineHours: Double = 4.0,
    googleAccountState: GoogleAccountState = GoogleAccountState(),
    cloudSaveStatus: String? = null,
    isCloudOperationInProgress: Boolean = false,
    onConnectGoogle: () -> Unit = {},
    onDisconnectGoogle: () -> Unit = {},
    onUploadSaveToCloud: () -> Unit = {},
    onRestoreSaveFromCloud: () -> Unit = {},
    onSimulateOffline: (Double) -> Unit = {},
    onClearSave: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDebugBuild = remember(context) {
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    Box(modifier = modifier.fillMaxSize()) {
        MenuBackgroundTile()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = "SETTINGS",
                color = BlueGear,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Number Display Format Options Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .border(2.dp, BrightPurpleBorder, RoundedCornerShape(10.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Number Display Mode",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Option 1: Standard (k, m, b, t, q, qi, sx...)
                NumberFormatOptionRow(
                    label = "Standard (k, m, b, t, q, qi, sx...)",
                    selected = currentFormatMode == NumberFormatMode.STANDARD,
                    onClick = { onFormatModeSelected(NumberFormatMode.STANDARD) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Option 2: Scientific (1.00e3, 1.00e6, 1.00e9...)
                NumberFormatOptionRow(
                    label = "Scientific (x10^3, x10^6, x10^9...)",
                    selected = currentFormatMode == NumberFormatMode.SCIENTIFIC,
                    onClick = { onFormatModeSelected(NumberFormatMode.SCIENTIFIC) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Option 3: Alphabetic (a, b, c, d... aa, ab...)
                NumberFormatOptionRow(
                    label = "Letters (a, b, c, d... aa, ab...)",
                    selected = currentFormatMode == NumberFormatMode.ALPHABETIC,
                    onClick = { onFormatModeSelected(NumberFormatMode.ALPHABETIC) }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Google Play Games Account Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .border(2.dp, BrightPurpleBorder, RoundedCornerShape(10.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "GOOGLE PLAY GAMES",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (googleAccountState.isConnected) {
                    Text(
                        text = "Connected as: ${googleAccountState.displayName ?: googleAccountState.email ?: "Cult Leader"}",
                        color = Color.Green,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    if (!googleAccountState.email.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Account: ${googleAccountState.email}",
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }

                    if (!cloudSaveStatus.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = cloudSaveStatus,
                            color = if (cloudSaveStatus.contains("failed") || cloudSaveStatus.contains("invalid")) Color.Yellow else Color.Cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onUploadSaveToCloud,
                            enabled = !isCloudOperationInProgress,
                            colors = ButtonDefaults.buttonColors(containerColor = FaithPurple),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Upload to Cloud",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = onRestoreSaveFromCloud,
                            enabled = !isCloudOperationInProgress,
                            colors = ButtonDefaults.buttonColors(containerColor = BlueGear),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Restore from Cloud",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = onDisconnectGoogle,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Disconnect / Switch Account", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Status: Not Connected",
                        color = Color.LightGray,
                        fontSize = 14.sp
                    )

                    if (!googleAccountState.errorMessage.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = googleAccountState.errorMessage,
                            color = Color.Yellow.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onConnectGoogle,
                        colors = ButtonDefaults.buttonColors(containerColor = FaithPurple),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (googleAccountState.isLoading) "Connecting..." else "Connect Google Account",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Debug Tools Section (Debug Build Only)
            if (isDebugBuild) {
                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .border(2.dp, Color(0xFFFF9800), RoundedCornerShape(10.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "DEBUG TOOLS (DEBUG BUILD ONLY)",
                        color = Color(0xFFFF9800),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Instantly simulates offline progress for the maximum offline time limit (${maxOfflineHours.toInt()}h).",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { onSimulateOffline(maxOfflineHours * 3600.0) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "SIMULATE MAX OFFLINE TIME (${maxOfflineHours.toInt()} Hours)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                // Game Data Section (Reset Save Data)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .border(2.dp, BrightPurpleBorder, RoundedCornerShape(10.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "GAME DATA",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Resetting the save data removes ALL progress!",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Reset Save Data
                    Button(
                        onClick = { onClearSave() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "RESET SAVE DATA", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberFormatOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = BlueGear, unselectedColor = Color.Gray)
        )
        Text(
            text = label,
            color = if (selected) Color.White else Color.LightGray,
            fontSize = 14.sp
        )
    }
}
