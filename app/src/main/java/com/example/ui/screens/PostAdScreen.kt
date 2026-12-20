package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AadhaarStatus
import com.example.data.AdCategory
import com.example.data.AdCondition
import com.example.data.AiListingSuggestion
import com.example.data.AiPhotoFeedback
import com.example.data.ImageUtils
import com.example.data.IndiaLocationCatalog
import com.example.data.UserProfile
import com.example.location.LocationHelper
import com.example.ui.components.AadhaarVerifiedPill
import com.example.ui.components.KycStatusBadge
import com.example.ui.components.StateCityDropdownSection
import com.example.ui.components.categoryIcon
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.AiActionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PostAdScreen(
    userProfile: UserProfile?,
    isAdmin: Boolean,
    isBusy: Boolean,
    aiListingState: AiActionState<AiListingSuggestion>,
    aiPhotoFeedbackState: AiActionState<AiPhotoFeedback>,
    onGenerateAiDraft: (briefNotes: String, city: String, imageBase64: String?) -> Unit,
    onAnalyzePhoto: (imageBase64: String?) -> Unit,
    onClearAiStates: () -> Unit,
    onOpenKyc: () -> Unit,
    onOpenAdminReview: () -> Unit,
    onSubmitAd: (
        title: String,
        description: String,
        category: AdCategory,
        condition: AdCondition,
        priceInr: Long,
        negotiable: Boolean,
        city: String,
        locality: String,
        state: String,
        latitude: Double,
        longitude: Double,
        imageBase64: String?
    ) -> Unit
) {
    val kycStatus = userProfile?.parsedAadhaarStatus ?: AadhaarStatus.UNVERIFIED

    if (kycStatus != AadhaarStatus.VERIFIED) {
        AadhaarPostGateView(
            kycStatus = kycStatus,
            maskedAadhaar = userProfile?.maskedAadhaarDisplay,
            rejectionReason = userProfile?.aadhaarRejectionReason,
            isAdmin = isAdmin,
            onOpenKyc = onOpenKyc,
            onOpenAdminReview = onOpenAdminReview
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var negotiable by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf(AdCategory.MOBILES) }
    var selectedCondition by remember { mutableStateOf(AdCondition.GENTLY_USED) }
    var aiPromptNotes by remember { mutableStateOf("") }
    var aiTipBanner by remember { mutableStateOf<String?>(null) }

    val defaultCityObj = remember(userProfile?.city) {
        IndiaLocationCatalog.findByName(userProfile?.city ?: "")
            ?: IndiaLocationCatalog.findByName("Bengaluru")
            ?: IndiaLocationCatalog.cities.first()
    }
    var state by remember(userProfile?.state) {
        mutableStateOf(
            IndiaLocationCatalog.normalizeStateName(
                userProfile?.state?.takeIf { it.isNotBlank() } ?: defaultCityObj.state
            )
        )
    }
    var city by remember(userProfile?.city) {
        mutableStateOf(userProfile?.city?.takeIf { it.isNotBlank() } ?: defaultCityObj.name)
    }
    var locality by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf(defaultCityObj.latitude) }
    var longitude by remember { mutableStateOf(defaultCityObj.longitude) }
    var imageBase64 by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Apply Gemini AI listing suggestion when generated
    LaunchedEffect(aiListingState) {
        if (aiListingState is AiActionState.Success) {
            val s = aiListingState.data
            title = s.title
            description = s.description
            priceText = s.suggestedPriceInr.toString()
            selectedCategory = s.category
            selectedCondition = s.condition
            aiTipBanner = s.tip
            errorMsg = null
        }
    }

    fun processImageUri(uri: Uri) {
        isProcessingPhoto = true
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                ImageUtils.compressUriToBase64(context, uri)
            }
            isProcessingPhoto = false
            if (encoded != null) {
                imageBase64 = encoded
                errorMsg = null
                onAnalyzePhoto(encoded)
            } else {
                errorMsg = "Could not compress selected image. Please try another photo."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processImageUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processImageUri(uri)
        }
    }

    val detectGps: () -> Unit = {
        isDetectingGps = true
        gpsStatusNote = null
        scope.launch {
            val res = LocationHelper.detectCurrentLocation(context)
            isDetectingGps = false
            res.onSuccess { loc ->
                state = IndiaLocationCatalog.normalizeStateName(loc.state)
                city = loc.city
                locality = loc.locality
                latitude = loc.latitude
                longitude = loc.longitude
                gpsStatusNote = "GPS updated: ${loc.locality}, ${loc.city}, $state"
                errorMsg = null
            }.onFailure { err ->
                errorMsg = err.localizedMessage ?: "Location unavailable. Select State & City below."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) detectGps() else errorMsg = "Location permission denied. Select State & City manually."
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .padding(bottom = 96.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Post an Ad",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Visible across All India once approved by OldX Admin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                AadhaarVerifiedPill(compact = true)
            }

            Spacer(Modifier.height(14.dp))

            // Camera + Gallery Photo Capture Card with AI Photo Coach
            val previewBitmap by produceState(
                initialValue = ImageUtils.getCachedBitmap(imageBase64),
                key1 = imageBase64
            ) {
                value = if (imageBase64.isNullOrBlank()) null else {
                    withContext(Dispatchers.Default) {
                        ImageUtils.decodeBase64Bitmap(imageBase64)
                    }
                }
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Good Photo Capture", style = MaterialTheme.typography.titleMedium)
                        }
                        if (isProcessingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Use natural daylight, center your item cleanly, and let AI Photo Coach check quality automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    val loadedPreview = previewBitmap
                    if (loadedPreview != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                bitmap = loadedPreview.asImageBitmap(),
                                contentDescription = "Captured item photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = {
                                    imageBase64 = null
                                    onClearAiStates()
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove photo",
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    val photoUri = ImageUtils.createCameraPhotoUri(context)
                                    pendingCameraUri = photoUri
                                    cameraLauncher.launch(photoUri)
                                }.onFailure {
                                    errorMsg = "Camera unavailable on this device. Use Gallery instead."
                                }
                            },
                            enabled = !isProcessingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("capture_ad_photo_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (loadedPreview == null) "Take Photo" else "Retake")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_ad_photo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }

                    // AI Photo Coach Feedback Strip
                    when (aiPhotoFeedbackState) {
                        is AiActionState.Idle -> Unit
                        is AiActionState.Loading -> {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "AI Photo Coach is checking lighting & framing...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        is AiActionState.Error -> {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = aiPhotoFeedbackState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onAnalyzePhoto(imageBase64) },
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Text("Retry")
                                }
                            }
                        }

                        is AiActionState.Success -> {
                            val fb = aiPhotoFeedbackState.data
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "AI Photo Coach: ${fb.verdict}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Surface(
                                            color = if (fb.scoreOutOf10 >= 7) VerifiedEmerald else MaterialTheme.colorScheme.secondary,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "${fb.scoreOutOf10}/10",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = androidx.compose.ui.graphics.Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "• Lighting: ${fb.lightingTip}\n• Framing: ${fb.framingTip}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Gemini AI Ad Posting Assistant Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AI Ad Posting Assistant",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Enter quick item notes (or just snap a photo above) and let AI write your title, description, price & category.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = aiPromptNotes,
                        onValueChange = { aiPromptNotes = it.take(300) },
                        placeholder = { Text("e.g. Samsung S23 256GB, 10 months old, bill & box available") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_ad_notes_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    val isAiDrafting = aiListingState is AiActionState.Loading
                    FilledTonalButton(
                        onClick = { onGenerateAiDraft(aiPromptNotes, city, imageBase64) },
                        enabled = !isAiDrafting && (aiPromptNotes.isNotBlank() || !imageBase64.isNullOrBlank()),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_autofill_ad_button")
                    ) {
                        if (isAiDrafting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Drafting your ad with AI...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Fill Title, Price & Description with AI", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (aiListingState is AiActionState.Error) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = aiListingState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (!aiTipBanner.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Filled.Lightbulb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "AI Selling Tip: $aiTipBanner",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100); errorMsg = null },
                label = { Text("Ad Title *") },
                placeholder = { Text("e.g. Royal Enfield Classic 350 (2023)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_ad_title_input")
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter { ch -> ch.isDigit() }.take(9); errorMsg = null },
                label = { Text("Asking Price (₹ INR) *") },
                placeholder = { Text("e.g. 25000") },
                prefix = { Text("₹ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_ad_price_input")
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Open to offers (Negotiable)", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = negotiable,
                    onCheckedChange = { negotiable = it },
                    modifier = Modifier.testTag("post_ad_negotiable_switch")
                )
            }

            Spacer(Modifier.height(10.dp))
            Text("Category", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.shortLabel) },
                        leadingIcon = {
                            Icon(categoryIcon(cat), contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Item Condition", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdCondition.entries) { cond ->
                    FilterChip(
                        selected = selectedCondition == cond,
                        onClick = { selectedCondition = cond },
                        label = { Text(cond.label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(1500); errorMsg = null },
                label = { Text("Description *") },
                placeholder = { Text("Share age, condition, accessories, bill/warranty details...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_ad_description_input")
            )

            Spacer(Modifier.height(16.dp))
            StateCityDropdownSection(
                selectedState = state,
                selectedCity = city,
                sectionTitle = "Item Location",
                gpsButtonLabel = "Use GPS",
                isDetectingGps = isDetectingGps,
                gpsStatusNote = gpsStatusNote,
                testTagPrefix = "post_ad_location",
                onDetectGpsClick = {
                    val hasPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) detectGps()
                    else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                onStateSelected = { newState, defaultCity ->
                    state = newState
                    if (defaultCity != null) {
                        city = defaultCity.name
                        latitude = defaultCity.latitude
                        longitude = defaultCity.longitude
                    }
                    gpsStatusNote = null
                },
                onCitySelected = { cityObj ->
                    city = cityObj.name
                    state = cityObj.state
                    latitude = cityObj.latitude
                    longitude = cityObj.longitude
                    gpsStatusNote = null
                }
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = locality,
                onValueChange = { locality = it.take(80); errorMsg = null },
                label = { Text("Neighborhood / Locality in $city *") },
                placeholder = { Text("e.g. Indiranagar, Bandra West, Sector 18") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_ad_locality_input")
            )

            if (errorMsg != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 3 ->
                            errorMsg = "Title must be at least 3 characters."
                        price < 1L ->
                            errorMsg = "Enter a valid price in ₹ INR."
                        description.trim().length < 10 ->
                            errorMsg = "Please provide at least 10 characters in description."
                        locality.trim().length < 2 ->
                            errorMsg = "Please enter your locality/neighborhood."
                        else -> {
                            onSubmitAd(
                                title.trim(),
                                description.trim(),
                                selectedCategory,
                                selectedCondition,
                                price,
                                negotiable,
                                city.trim(),
                                locality.trim(),
                                state.trim(),
                                latitude,
                                longitude,
                                imageBase64
                            )
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_ad_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Submit Ad for Admin Approval", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AadhaarPostGateView(
    kycStatus: AadhaarStatus,
    maskedAadhaar: String?,
    rejectionReason: String?,
    isAdmin: Boolean,
    onOpenKyc: () -> Unit,
    onOpenAdminReview: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_aadhaar_shield),
                contentDescription = "Aadhaar verification required",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(18.dp))
            KycStatusBadge(status = kycStatus)
            Spacer(Modifier.height(12.dp))
            Text(
                text = when (kycStatus) {
                    AadhaarStatus.PENDING -> "Aadhaar Verification Under Review"
                    AadhaarStatus.REJECTED -> "Aadhaar KYC Needs Attention"
                    else -> "Aadhaar Verification Required to Sell"
                },
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (kycStatus) {
                    AadhaarStatus.PENDING ->
                        "Your masked Aadhaar (${maskedAadhaar ?: "XXXX-XXXX-****"}) is pending admin approval. Once verified, you can post ads immediately."
                    AadhaarStatus.REJECTED ->
                        rejectionReason?.takeIf { it.isNotBlank() }
                            ?: "Your previous verification was rejected. Please re-submit valid Aadhaar details."
                    else ->
                        "To keep OldX India 100% safe and scam-free, only Government Aadhaar verified users can post second-hand ads. This rule is enforced on both app and cloud backend."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            if (kycStatus != AadhaarStatus.PENDING) {
                Button(
                    onClick = onOpenKyc,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_aadhaar_kyc_button")
                ) {
                    Icon(
                        imageVector = if (kycStatus == AadhaarStatus.REJECTED) Icons.Filled.GppMaybe else Icons.Filled.VerifiedUser,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (kycStatus == AadhaarStatus.REJECTED) "Resubmit Aadhaar KYC" else "Verify Aadhaar Now",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (isAdmin) {
                Button(
                    onClick = onOpenAdminReview,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("admin_review_own_kyc_button")
                ) {
                    Text("Open Admin Review Queue", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
