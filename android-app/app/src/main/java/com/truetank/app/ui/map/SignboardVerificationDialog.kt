package com.truetank.app.ui.map

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.truetank.app.data.location.Coordinates
import com.truetank.app.data.location.LocationService
import com.truetank.app.domain.model.Station
import com.truetank.app.domain.model.VerificationType
import com.truetank.app.ui.theme.AmberAccent
import com.truetank.app.ui.theme.CockpitMonoStyle
import com.truetank.app.ui.theme.CrimsonAccent
import com.truetank.app.ui.theme.EmeraldAccent
import com.truetank.app.ui.theme.LocalTrueTankColors
import java.io.File

/**
 * GPS-gated physical COCO signboard photo verification dialog.
 * Strictly captures the station's physical "Company Owned & Company Operated" pylon/signboard.
 * Zero UPI receipts or payment screenshots are allowed anywhere in TrueTank.
 */
@Composable
fun SignboardVerificationDialog(
    station: Station,
    verificationType: VerificationType,
    userCoords: Coordinates,
    onDismiss: () -> Unit,
    onSubmitPhoto: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalTrueTankColors.current
    val distanceMeters = LocationService.distanceMeters(
        userCoords.lat,
        userCoords.lng,
        station.lat,
        station.lng
    )
    val withinRange = distanceMeters <= 150.0

    var capturedFile by remember { mutableStateOf<File?>(null) }
    var photoTaken by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            photoTaken = true
        }
    }

    val isConfirm = verificationType == VerificationType.COCO_SIGNBOARD

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = if (isConfirm) EmeraldAccent else AmberAccent
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isConfirm) "Verify COCO Signboard" else "Report Divested Dealer",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isConfirm) {
                        "Take a clear photo of the official IOCL / BPCL / HPCL \"Company Owned & Company Operated (COCO)\" signboard or pylon at ${station.name}."
                    } else {
                        "Take a photo of the updated dealer signboard showing ${station.name} is no longer COCO-operated."
                    },
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )

                Surface(
                    color = (if (withinRange) EmeraldAccent else CrimsonAccent).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, if (withinRange) EmeraldAccent else CrimsonAccent),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            text = "GPS Gate: ${distanceMeters.toInt()}m from station (max 150m)",
                            style = CockpitMonoStyle.copy(
                                fontSize = 12.sp,
                                color = if (withinRange) EmeraldAccent else CrimsonAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        if (!withinRange) {
                            Text(
                                text = "Move within 150m of the forecourt to unlock signboard verification.",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val dir = File(context.filesDir, "signboards").apply { mkdirs() }
                        val file = File(dir, "signboard_${station.id}_${System.currentTimeMillis()}.jpg")
                        capturedFile = file
                        val uri: Uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        cameraLauncher.launch(uri)
                    },
                    enabled = withinRange,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoTaken) "Signboard Photo Captured (Retake)" else "Capture Signboard Photo")
                }

                Text(
                    text = "Privacy Guard: Never photograph UPI QR codes, payment receipts, or vehicle plates.",
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val path = capturedFile?.absolutePath ?: return@Button
                    onSubmitPhoto(path)
                },
                enabled = withinRange && photoTaken,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isConfirm) EmeraldAccent else AmberAccent,
                    contentColor = Color(0xFF042F1E)
                )
            ) {
                Text("Submit Proof")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

