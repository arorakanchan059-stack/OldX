package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AadhaarStatus
import com.example.data.AdCategory
import com.example.data.ClassifiedAd
import com.example.data.IndiaLocationCatalog
import com.example.data.IndianCity
import com.example.data.InrFormatter
import com.example.data.SortOption
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.location.DetectedLocation
import com.example.location.LocationHelper
import com.example.ui.components.AadhaarVerifiedPill
import com.example.ui.components.AdPhotoSurface
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OldXWordmark
import com.example.ui.components.StateCityDropdownSection
import com.example.ui.components.categoryIcon
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RejectedCrimson
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SunsetOrange
import com.example.viewmodel.AdWithDistance
import com.example.viewmodel.MarketplaceFilters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    adsState: UiState<List<AdWithDistance>>,
    filters: MarketplaceFilters,
    favoriteIds: Set<String>,
    userProfile: UserProfile?,
    onSearchChange: (String) -> Unit,
    onCategoryClick: (AdCategory?) -> Unit,
    onStateAndCitySelected: (state: String?, city: IndianCity?) -> Unit,
    onClearLocationToAllIndia: () -> Unit,
    onDetectedLocation: (DetectedLocation) -> Unit,
    onSortSelected: (SortOption) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleFavoriteAd: (String) -> Unit,
    onAdClick: (ClassifiedAd) -> Unit,
    onOpenKyc: () -> Unit,
    onOpenPostAd: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLocationSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }

    val triggerGpsDetection: () -> Unit = {
        isDetectingGps = true
        gpsError = null
        scope.launch {
            val res = LocationHelper.detectCurrentLocation(context)
            isDetectingGps = false
            res.onSuccess { detected ->
                onDetectedLocation(detected)
                showLocationSheet = false
            }.onFailure { err ->
                gpsError = err.localizedMessage ?: "Could not detect location"
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            triggerGpsDetection()
        } else {
            gpsError = "Location permission denied. Pick a State or City below instead."
        }
    }

    val locationButtonLabel = remember(filters) {
        when {
            !filters.selectedCity.isNullOrBlank() -> filters.selectedCity
            !filters.selectedState.isNullOrBlank() -> filters.selectedState
            !filters.detectedLocationLabel.isNullOrBlank() -> "All India (GPS)"
            else -> "All India"
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 840.dp) 3 else 2

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header Row: Brand + All-India / State-City Selector Pill
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OldXWordmark()

                    Surface(
                        onClick = { showLocationSheet = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("location_filter_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (filters.selectedState == null && filters.selectedCity == null) {
                                    Icons.Filled.Public
                                } else {
                                    Icons.Filled.LocationOn
                                },
                                contentDescription = "Filter by State or City",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = locationButtonLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(116.dp)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Search Bar + Sort + Favorites Filter
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = filters.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                "Search phones, bikes, cities...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Search ads")
                        },
                        trailingIcon = {
                            if (filters.searchQuery.isNotBlank()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_ads_input")
                    )

                    Surface(
                        onClick = onToggleFavoritesFilter,
                        shape = RoundedCornerShape(14.dp),
                        color = if (filters.onlyFavorites) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("saved_filter_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (filters.onlyFavorites) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Filter saved ads",
                                tint = if (filters.onlyFavorites) RejectedCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("sort_ads_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.SwapVert,
                                    contentDescription = "Sort ads",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            fontWeight = if (filters.sortOption == option) FontWeight.Bold else FontWeight.Normal,
                                            color = if (filters.sortOption == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    onClick = {
                                        onSortSelected(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Atmospheric Local Bazaar Hero Banner + Aadhaar KYC Nudge if not verified
            item(span = { GridItemSpan(maxLineSpan) }) {
                val isVerified = userProfile?.parsedAadhaarStatus == AadhaarStatus.VERIFIED
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.height(126.dp).fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_local_bazaar),
                            contentDescription = "All India verified second-hand deals",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MidnightIndigo.copy(alpha = 0.94f),
                                            ElectricViolet.copy(alpha = 0.72f),
                                            RoyalIndigo.copy(alpha = 0.35f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isVerified) "Aadhaar Verified Member" else "Want to sell on OldX?",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isVerified) {
                                        "Use AI Ad Assistant & Photo Coach to list across All India."
                                    } else {
                                        "Verify via DigiLocker or UIDAI e-Aadhaar to unlock ad posting."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Surface(
                                onClick = if (isVerified) onOpenPostAd else onOpenKyc,
                                color = SunsetOrange,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag(if (isVerified) "banner_post_ad_button" else "banner_verify_kyc_button")
                            ) {
                                Text(
                                    text = if (isVerified) "Sell Now" else "Verify KYC",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Horizontal Categories Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = filters.selectedCategory == null,
                            onClick = { onCategoryClick(null) },
                            label = { Text("All") },
                            modifier = Modifier.testTag("category_chip_all")
                        )
                    }
                    items(AdCategory.entries) { category ->
                        FilterChip(
                            selected = filters.selectedCategory == category,
                            onClick = { onCategoryClick(category) },
                            label = { Text(category.shortLabel) },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                        )
                    }
                }
            }

            // Ads Grid Content
            when (adsState) {
                is UiState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStatePanel(
                            icon = Icons.Filled.Storefront,
                            title = "Unable to load listings",
                            subtitle = adsState.message
                        )
                    }
                }

                is UiState.Success -> {
                    val items = adsState.data
                    if (items.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val hasFilter = filters.selectedState != null ||
                                filters.selectedCity != null ||
                                filters.selectedCategory != null ||
                                filters.searchQuery.isNotBlank() ||
                                filters.onlyFavorites
                            EmptyStatePanel(
                                icon = Icons.Filled.Storefront,
                                title = "No live listings match yet",
                                subtitle = if (hasFilter) {
                                    "Clear your State, City, or Category filter to browse all verified ads across India."
                                } else {
                                    "Be the first Aadhaar-verified seller to post an ad and get it published via admin review!"
                                },
                                action = {
                                    if (hasFilter) {
                                        OutlinedButton(onClick = {
                                            onSearchChange("")
                                            onCategoryClick(null)
                                            onClearLocationToAllIndia()
                                        }) {
                                            Text("Show All India Ads")
                                        }
                                    } else {
                                        Button(onClick = onOpenPostAd) {
                                            Text("Post an Ad")
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val scopeLabel = when {
                                !filters.selectedCity.isNullOrBlank() -> "in ${filters.selectedCity}"
                                !filters.selectedState.isNullOrBlank() -> "in ${filters.selectedState}"
                                else -> "across All India"
                            }
                            Text(
                                text = "${items.size} verified ${if (items.size == 1) "deal" else "deals"} $scopeLabel",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(items, key = { it.ad.id }) { adWithDist ->
                            MarketplaceAdCard(
                                ad = adWithDist.ad,
                                distanceKm = adWithDist.distanceKm,
                                isFavorite = adWithDist.ad.id in favoriteIds,
                                onToggleFavorite = { onToggleFavoriteAd(adWithDist.ad.id) },
                                onClick = { onAdClick(adWithDist.ad) }
                            )
                        }
                    }
                }
            }
        }
    }

    // All-India & Optional State/City Location Sheet (NO distance km exclusion)
    if (showLocationSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLocationSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Browse Across India",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "All India ads are always visible — distance (km) never hides listings. Optionally pick a State or City, or use GPS to sort nearest first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onClearLocationToAllIndia()
                            showLocationSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("all_india_location_button")
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("All India")
                    }

                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                triggerGpsDetection()
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        enabled = !isDetectingGps,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("use_my_location_button")
                    ) {
                        if (isDetectingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sort Nearest")
                        }
                    }
                }

                if (gpsError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = gpsError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(16.dp))
                StateCityDropdownSection(
                    selectedState = filters.selectedState.orEmpty(),
                    selectedCity = filters.selectedCity.orEmpty(),
                    sectionTitle = "Optional State & City Filter",
                    allowAllIndia = true,
                    testTagPrefix = "explore_location",
                    onAllIndiaSelected = {
                        onClearLocationToAllIndia()
                        showLocationSheet = false
                    },
                    onAllCitiesInStateSelected = { stateName ->
                        onStateAndCitySelected(stateName, null)
                        showLocationSheet = false
                    },
                    onStateSelected = { stateName, _ ->
                        onStateAndCitySelected(stateName, null)
                    },
                    onCitySelected = { cityObj ->
                        onStateAndCitySelected(cityObj.state, cityObj)
                        showLocationSheet = false
                    }
                )
            }
        }
    }
}

@Composable
private fun MarketplaceAdCard(
    ad: ClassifiedAd,
    distanceKm: Double?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ad_card_${ad.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                AdPhotoSurface(
                    imageBase64 = ad.imageBase64,
                    category = ad.parsedCategory,
                    title = ad.title,
                    modifier = Modifier.fillMaxSize()
                )

                if (ad.sellerVerified) {
                    AadhaarVerifiedPill(
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("favorite_ad_${ad.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from saved" else "Save ad",
                                tint = if (isFavorite) RejectedCrimson else RoyalIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = InrFormatter.format(ad.priceInr),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(36.dp)
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${ad.city}, ${ad.state}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (distanceKm != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = IndiaLocationCatalog.formatDistance(distanceKm),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
