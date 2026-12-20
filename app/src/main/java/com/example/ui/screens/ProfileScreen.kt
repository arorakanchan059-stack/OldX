package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AadhaarStatus
import com.example.data.AdminWarning
import com.example.data.BlockedUser
import com.example.data.IndiaLocationCatalog
import com.example.data.InrFormatter
import com.example.data.PhoneVisibility
import com.example.data.UserProfile
import com.example.data.WarningSeverity
import com.example.location.LocationHelper
import com.example.ui.components.KycStatusBadge
import com.example.ui.components.StateCityDropdownSection
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.RejectedCrimson
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    userEmail: String,
    isAdmin: Boolean,
    savedCount: Int,
    blockedUsers: List<BlockedUser>,
    warnings: List<AdminWarning>,
    isBusy: Boolean,
    onOpenKyc: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSaveProfile: (displayName: String, phone: String, phoneVisibility: PhoneVisibility, city: String, state: String) -> Unit,
    onUnblockUser: (targetUserId: String, targetUserName: String) -> Unit,
    onAcknowledgeWarning: (warningId: String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName ?: userEmail.substringBefore("@"))
    }
    var phone by remember(userProfile?.phone) {
        mutableStateOf(userProfile?.phone.orEmpty())
    }
    var phoneVisibility by remember(userProfile?.phoneVisibility) {
        mutableStateOf(userProfile?.parsedPhoneVisibility ?: PhoneVisibility.NONE)
    }
    val phoneDigitsCount = phone.count { it.isDigit() }
    val isPhoneValid = phoneDigitsCount in 10..15 && phone.trim().length in 10..20
    var selectedState by remember(userProfile?.state, userProfile?.city) {
        mutableStateOf(
            IndiaLocationCatalog.normalizeStateName(
                userProfile?.state?.takeIf { it.isNotBlank() }
                    ?: IndiaLocationCatalog.findStateForCity(userProfile?.city.orEmpty())
                    ?: "Karnataka"
            )
        )
    }
    var selectedCity by remember(userProfile?.city) {
        mutableStateOf(userProfile?.city?.takeIf { it.isNotBlank() } ?: "Bengaluru")
    }
    var isDetectingGps by remember { mutableStateOf(false) }
    var gpsNote by remember { mutableStateOf<String?>(null) }

    val detectGps: () -> Unit = {
        isDetectingGps = true
        gpsNote = null
        scope.launch {
            val result = LocationHelper.detectCurrentLocation(context)
            isDetectingGps = false
            result.onSuccess { detected ->
                selectedState = IndiaLocationCatalog.normalizeStateName(detected.state)
                selectedCity = detected.city
                gpsNote = "Detected: ${detected.locality}, ${detected.city}, $selectedState. Tap Save to update."
            }.onFailure { err ->
                gpsNote = err.localizedMessage ?: "Location unavailable. Select State & City manually."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) detectGps() else gpsNote = "Location permission denied. Select State & City below."
    }

    val kycStatus = userProfile?.parsedAadhaarStatus ?: AadhaarStatus.UNVERIFIED

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .padding(bottom = 96.dp)
        ) {
            Text(
                text = "My Profile",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(14.dp))

            // Account Summary Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName.ifBlank { "OldX User" },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$savedCount saved listings • $selectedCity, $selectedState",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (warnings.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.5.dp, RejectedCrimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_admin_warnings_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = RejectedCrimson
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Official Admin Warnings (${warnings.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = RejectedCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        warnings.forEach { warning ->
                            val isFinal = warning.parsedSeverity == WarningSeverity.FINAL_WARNING
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFinal) RejectedCrimson else PendingAmber
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = if (isFinal) RejectedCrimson else PendingAmber,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = warning.parsedSeverity.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = InrFormatter.formatRelativeDate(warning.createdAt?.toDate()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = warning.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = warning.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!warning.acknowledged) {
                                        Spacer(Modifier.height(8.dp))
                                        Button(
                                            onClick = { onAcknowledgeWarning(warning.id) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RejectedCrimson,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("ack_warning_btn_${warning.id}")
                                        ) {
                                            Text("I Understand & Acknowledge")
                                        }
                                    } else {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Acknowledged",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // Aadhaar KYC Status Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Government Aadhaar KYC",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        KycStatusBadge(status = kycStatus)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when (kycStatus) {
                            AadhaarStatus.VERIFIED ->
                                "Verified (${userProfile?.maskedAadhaarDisplay ?: "Aadhaar KYC"}). You have full access to post ads across India."
                            AadhaarStatus.PENDING ->
                                "Submitted (${userProfile?.maskedAadhaarDisplay ?: "XXXX-XXXX-****"}). Awaiting admin review."
                            AadhaarStatus.REJECTED ->
                                userProfile?.aadhaarRejectionReason ?: "Verification rejected. Tap below to resubmit."
                            AadhaarStatus.UNVERIFIED ->
                                "Verify via DigiLocker or UIDAI e-Aadhaar to unlock posting second-hand ads."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!userProfile?.aadhaarAddress.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "KYC Address: ${userProfile?.aadhaarAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenKyc,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_open_kyc_button")
                    ) {
                        Text(
                            text = when (kycStatus) {
                                AadhaarStatus.VERIFIED -> "View Verification Details"
                                AadhaarStatus.PENDING -> "Check Verification Status"
                                else -> "Complete Aadhaar Verification"
                            }
                        )
                    }
                }
            }

            if (isAdmin) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_open_admin_button")
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Admin Portal & Users DB", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("Account Details", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(80) },
                label = { Text("Display Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { input ->
                    phone = input.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                },
                label = { Text("Contact Number * (Mandatory)") },
                placeholder = { Text("+91 98765 43210") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        tint = if (isPhoneValid) MaterialTheme.colorScheme.primary else RejectedCrimson
                    )
                },
                isError = !isPhoneValid,
                supportingText = {
                    Text(
                        text = if (!isPhoneValid) {
                            "Contact number is mandatory (enter at least 10 digits)."
                        } else {
                            "Valid contact number saved securely."
                        },
                        color = if (!isPhoneValid) RejectedCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_phone_input")
            )

            Spacer(Modifier.height(12.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_phone_visibility_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Contact Number Privacy",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Choose who can view your contact number on OldX",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    PhoneVisibility.entries.forEach { option ->
                        val selected = phoneVisibility == option
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                Color.Transparent
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(
                                    selected = selected,
                                    onClick = { phoneVisibility = option },
                                    role = Role.RadioButton
                                )
                                .testTag("phone_visibility_${option.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (option == PhoneVisibility.NONE) Icons.Filled.Lock else Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            StateCityDropdownSection(
                selectedState = selectedState,
                selectedCity = selectedCity,
                sectionTitle = "Your Location",
                gpsButtonLabel = "Use GPS",
                isDetectingGps = isDetectingGps,
                gpsStatusNote = gpsNote,
                testTagPrefix = "profile_location",
                onDetectGpsClick = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) detectGps()
                    else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                onStateSelected = { newState, defaultCity ->
                    selectedState = newState
                    if (defaultCity != null) {
                        selectedCity = defaultCity.name
                    }
                    gpsNote = null
                },
                onCitySelected = { cityObj ->
                    selectedCity = cityObj.name
                    selectedState = cityObj.state
                    gpsNote = null
                }
            )

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onSaveProfile(
                        displayName,
                        phone.trim(),
                        phoneVisibility,
                        selectedCity,
                        selectedState
                    )
                },
                enabled = !isBusy && displayName.isNotBlank() && isPhoneValid && selectedCity.length >= 2 && selectedState.length >= 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                Text("Save Profile Changes", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(18.dp))

            // Blocked Users Management Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_blocked_users_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = RejectedCrimson
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Blocked Users (${blockedUsers.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (blockedUsers.isEmpty()) {
                        Text(
                            text = "You haven't blocked anyone. You can block a seller or buyer anytime from an ad page or chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            blockedUsers.forEach { blocked ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = blocked.blockedUserName.ifBlank { "Blocked User" },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            if (!blocked.reason.isNullOrBlank()) {
                                                Text(
                                                    text = blocked.reason,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                onUnblockUser(blocked.blockedUserId, blocked.blockedUserName)
                                            },
                                            modifier = Modifier.testTag("unblock_user_${blocked.blockedUserId}")
                                        ) {
                                            Text("Unblock", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }

            Spacer(Modifier.height(20.dp))

            // Mandatory Safety & Online Payment Disclaimer at the bottom of Profile
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                ),
                border = BorderStroke(1.5.dp, RejectedCrimson.copy(alpha = 0.75f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_payment_disclaimer_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Payment disclaimer warning",
                        tint = RejectedCrimson,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Disclaimer",
                            style = MaterialTheme.typography.titleSmall,
                            color = RejectedCrimson,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Do not make any payment through online, it might be scam or fraud. The OldX company will not be responsible for anything.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
