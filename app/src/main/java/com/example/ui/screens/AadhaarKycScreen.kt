package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AadhaarMethod
import com.example.data.AadhaarStatus
import com.example.data.AadhaarValidator
import com.example.data.IndiaLocationCatalog
import com.example.data.UserProfile
import com.example.ui.components.KycStatusBadge
import com.example.ui.components.StateCityDropdownSection

private const val DIGILOCKER_PORTAL_URL = "https://www.digilocker.gov.in/"
private const val UIDAI_MYAADHAAR_URL = "https://myaadhaar.uidai.gov.in/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AadhaarKycScreen(
    userProfile: UserProfile?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitKyc: (
        fullName: String,
        rawAadhaarDigits: String,
        address: String,
        city: String,
        state: String,
        method: AadhaarMethod
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val kycStatus = userProfile?.parsedAadhaarStatus ?: AadhaarStatus.UNVERIFIED
    var selectedMethod by remember(userProfile?.aadhaarMethod) {
        mutableStateOf(userProfile?.parsedAadhaarMethod ?: AadhaarMethod.DIGILOCKER)
    }
    var fullName by remember(userProfile?.aadhaarFullName, userProfile?.displayName) {
        mutableStateOf(userProfile?.aadhaarFullName ?: userProfile?.displayName.orEmpty())
    }
    var aadhaarDigits by remember { mutableStateOf("") }
    var aadhaarAddress by remember(userProfile?.aadhaarAddress) {
        mutableStateOf(userProfile?.aadhaarAddress.orEmpty())
    }
    var selectedState by remember(userProfile?.aadhaarState, userProfile?.state) {
        mutableStateOf(
            IndiaLocationCatalog.normalizeStateName(
                userProfile?.aadhaarState?.takeIf { it.isNotBlank() }
                    ?: userProfile?.state?.takeIf { it.isNotBlank() }
                    ?: "Karnataka"
            )
        )
    }
    var selectedCity by remember(userProfile?.aadhaarCity, userProfile?.city) {
        mutableStateOf(
            userProfile?.aadhaarCity?.takeIf { it.isNotBlank() }
                ?: userProfile?.city?.takeIf { it.isNotBlank() }
                ?: "Bengaluru"
        )
    }
    var consentChecked by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun openExternalPortal(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Aadhaar KYC Verification") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("kyc_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp)) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_aadhaar_shield),
                            contentDescription = "Government Aadhaar KYC verification shield",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Verification Status",
                                style = MaterialTheme.typography.titleMedium
                            )
                            KycStatusBadge(status = kycStatus)
                        }
                        val maskedId = userProfile?.maskedAadhaarDisplay
                        if (!maskedId.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Masked ID on file: $maskedId (${userProfile.parsedAadhaarMethod?.label ?: "Aadhaar KYC"})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!userProfile?.aadhaarAddress.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Aadhaar Address: ${userProfile?.aadhaarAddress}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                when (kycStatus) {
                    AadhaarStatus.VERIFIED -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "You are Government Aadhaar Verified!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "You can now post classified ads on OldX across India. Buyers see your Verified Seller badge on every listing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    AadhaarStatus.PENDING -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Verification Submitted & Under Review",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Your masked Aadhaar (${userProfile?.maskedAadhaarDisplay ?: "XXXX-XXXX-****"}) and address submitted via ${userProfile?.parsedAadhaarMethod?.label ?: "DigiLocker"} are queued for OldX Admin approval.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    AadhaarStatus.UNVERIFIED, AadhaarStatus.REJECTED -> {
                        val rejReason = userProfile?.aadhaarRejectionReason
                        if (kycStatus == AadhaarStatus.REJECTED && !rejReason.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Previous submission rejected",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = rejReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        // Official DigiLocker / UIDAI Channel Selection & Portal Launch
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Step 1: Verify via Official Portal",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AadhaarMethod.entries.forEach { method ->
                                        FilterChip(
                                            selected = selectedMethod == method,
                                            onClick = { selectedMethod = method },
                                            label = { Text(method.label) },
                                            modifier = Modifier.testTag("kyc_method_${method.name.lowercase()}")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            selectedMethod = AadhaarMethod.DIGILOCKER
                                            openExternalPortal(DIGILOCKER_PORTAL_URL)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("open_digilocker_portal_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open DigiLocker")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            selectedMethod = AadhaarMethod.UIDAI_OFFLINE_KYC
                                            openExternalPortal(UIDAI_MYAADHAAR_URL)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("open_uidai_portal_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("UIDAI Portal")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Direct automated UIDAI/DigiLocker OAuth requires government AUA/API Setu partner registration. Check your e-Aadhaar on the official portal, then complete Step 2 below for OldX Admin verification.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Privacy Notice
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Privacy Guarantee: Your 12-digit Aadhaar is validated on-device and stored only as a salted SHA-256 hash + masked last 4 digits. Your Aadhaar address is visible strictly to OldX Admins for trust & safety.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Step 2: Enter Details Matching Your Aadhaar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it.take(80); validationError = null },
                            label = { Text("Full Name (as on Aadhaar card) *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kyc_full_name_input")
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = aadhaarDigits,
                            onValueChange = {
                                aadhaarDigits = AadhaarValidator.sanitizeDigits(it)
                                validationError = null
                            },
                            label = { Text("12-Digit Aadhaar Number *") },
                            placeholder = { Text("e.g. 2345 6789 0123") },
                            supportingText = {
                                val maskedPreview = if (aadhaarDigits.length >= 4) {
                                    "Stored masked as XXXX-XXXX-${aadhaarDigits.takeLast(4)}"
                                } else {
                                    "${aadhaarDigits.length}/12 digits (cannot start with 0 or 1)"
                                }
                                Text(maskedPreview)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kyc_aadhaar_number_input")
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = aadhaarAddress,
                            onValueChange = { aadhaarAddress = it.take(300); validationError = null },
                            label = { Text("Complete Address (as on Aadhaar) *") },
                            placeholder = { Text("House/Flat No., Street, Area, PIN Code") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kyc_aadhaar_address_input")
                        )

                        Spacer(Modifier.height(14.dp))
                        StateCityDropdownSection(
                            selectedState = selectedState,
                            selectedCity = selectedCity,
                            sectionTitle = "Aadhaar State & City",
                            testTagPrefix = "kyc_location",
                            onStateSelected = { newState, defaultCity ->
                                selectedState = newState
                                if (defaultCity != null) selectedCity = defaultCity.name
                            },
                            onCitySelected = { cityObj ->
                                selectedCity = cityObj.name
                                selectedState = cityObj.state
                            }
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = consentChecked,
                                onCheckedChange = { consentChecked = it; validationError = null },
                                modifier = Modifier.testTag("kyc_consent_checkbox")
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "I consent to share my masked Aadhaar, address, and contact details with OldX Admin for seller verification and buyer safety.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (validationError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = validationError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                when {
                                    fullName.trim().length < 2 ->
                                        validationError = "Please enter your full name as printed on Aadhaar."
                                    !AadhaarValidator.isValidFormat(aadhaarDigits) ->
                                        validationError = "Enter a valid 12-digit Aadhaar number (cannot start with 0 or 1)."
                                    aadhaarAddress.trim().length < 5 ->
                                        validationError = "Please enter your complete Aadhaar address (at least 5 characters)."
                                    !consentChecked ->
                                        validationError = "Please accept the identity verification consent checkbox."
                                    else -> {
                                        onSubmitKyc(
                                            fullName.trim(),
                                            aadhaarDigits,
                                            aadhaarAddress.trim(),
                                            selectedCity,
                                            selectedState,
                                            selectedMethod
                                        )
                                    }
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("submit_kyc_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Submit Aadhaar for Verification", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
