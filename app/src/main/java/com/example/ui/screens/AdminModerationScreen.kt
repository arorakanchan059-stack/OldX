package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AadhaarStatus
import com.example.data.ClassifiedAd
import com.example.data.InrFormatter
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WarningSeverity
import com.example.ui.components.AdPhotoSurface
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KycStatusBadge
import com.example.ui.theme.RejectedCrimson
import com.example.ui.theme.VerifiedEmerald

@Composable
fun AdminModerationScreen(
    pendingAdsState: UiState<List<ClassifiedAd>>,
    pendingKycState: UiState<List<UserProfile>>,
    reportsState: UiState<List<SafetyReport>>,
    allUsersState: UiState<List<UserProfile>>,
    onApproveAd: (String) -> Unit,
    onRejectAd: (adId: String, reason: String) -> Unit,
    onApproveKyc: (String) -> Unit,
    onRejectKyc: (userId: String, reason: String) -> Unit,
    onSendWarning: (targetUserId: String, targetUserName: String, severity: WarningSeverity, title: String, message: String, relatedReportId: String?) -> Unit,
    onResolveReport: (reportId: String, status: ReportStatus, note: String?) -> Unit,
    onRemoveReportedAd: (adId: String, reportId: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var rejectingAdId by remember { mutableStateOf<String?>(null) }
    var rejectingKycUserId by remember { mutableStateOf<String?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var warningTarget by remember { mutableStateOf<WarningDraftTarget?>(null) }
    var userSearchQuery by remember { mutableStateOf("") }
    var userStatusFilter by remember { mutableStateOf<AadhaarStatus?>(null) }

    val pendingAdsCount = (pendingAdsState as? UiState.Success)?.data?.size ?: 0
    val pendingKycCount = (pendingKycState as? UiState.Success)?.data?.size ?: 0
    val openReportsCount = (reportsState as? UiState.Success)?.data?.count { it.parsedStatus == ReportStatus.OPEN } ?: 0
    val openAbuseCount = (reportsState as? UiState.Success)?.data?.count { it.isHighSeverity && it.parsedStatus == ReportStatus.OPEN } ?: 0
    val allUsersCount = (allUsersState as? UiState.Success)?.data?.size ?: 0

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Admin Portal",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Approve ads, verify KYC, review abuse alerts & warn users",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Ads ($pendingAdsCount)", maxLines = 1) },
                modifier = Modifier.testTag("admin_tab_ads")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("KYC ($pendingKycCount)", maxLines = 1) },
                modifier = Modifier.testTag("admin_tab_kyc")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = {
                    Text(
                        text = if (openAbuseCount > 0) "Safety & Abuse ($openReportsCount!)"
                        else "Safety ($openReportsCount)",
                        color = if (openAbuseCount > 0) RejectedCrimson else Color.Unspecified,
                        fontWeight = if (openAbuseCount > 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("admin_tab_safety")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Users DB ($allUsersCount)", maxLines = 1) },
                modifier = Modifier.testTag("admin_tab_users")
            )
        }

        when (selectedTab) {
            0 -> {
                when (pendingAdsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStatePanel(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = "Could not load ad queue",
                        subtitle = pendingAdsState.message
                    )
                    is UiState.Success -> {
                        val ads = pendingAdsState.data
                        if (ads.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.TaskAlt,
                                title = "All ads reviewed!",
                                subtitle = "There are no pending classified ads awaiting publication right now."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(ads, key = { it.id }) { ad ->
                                    AdminAdReviewCard(
                                        ad = ad,
                                        onApprove = { onApproveAd(ad.id) },
                                        onRejectClick = {
                                            rejectReason = ""
                                            rejectingAdId = ad.id
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                when (pendingKycState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> EmptyStatePanel(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Could not load KYC queue",
                        subtitle = pendingKycState.message
                    )
                    is UiState.Success -> {
                        val users = pendingKycState.data
                        if (users.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.TaskAlt,
                                title = "No pending Aadhaar requests",
                                subtitle = "All Aadhaar verification requests have been processed."
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(users, key = { it.userId }) { user ->
                                    AdminKycReviewCard(
                                        profile = user,
                                        onApprove = { onApproveKyc(user.userId) },
                                        onRejectClick = {
                                            rejectReason = ""
                                            rejectingKycUserId = user.userId
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                AdminSafetyReportsTab(
                    reportsState = reportsState,
                    onWarnUserClick = { target -> warningTarget = target },
                    onRemoveReportedAd = onRemoveReportedAd,
                    onResolveReport = onResolveReport
                )
            }

            else -> {
                AdminUsersDatabaseTab(
                    allUsersState = allUsersState,
                    searchQuery = userSearchQuery,
                    onSearchChange = { userSearchQuery = it },
                    statusFilter = userStatusFilter,
                    onStatusFilterChange = { userStatusFilter = it },
                    onApproveKyc = onApproveKyc,
                    onRejectKycClick = { uid ->
                        rejectReason = ""
                        rejectingKycUserId = uid
                    },
                    onWarnUserClick = { user ->
                        warningTarget = WarningDraftTarget(
                            userId = user.userId,
                            userName = user.displayName.ifBlank { user.email }
                        )
                    }
                )
            }
        }
    }

    if (rejectingAdId != null) {
        AlertDialog(
            onDismissRequest = { rejectingAdId = null },
            title = { Text("Reject Classified Ad") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it.take(300) },
                    label = { Text("Reason for rejection") },
                    placeholder = { Text("e.g. Prohibited item, unclear price, spam...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = rejectingAdId ?: return@Button
                        onRejectAd(id, rejectReason.ifBlank { "Does not meet OldX listing policy." })
                        rejectingAdId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RejectedCrimson)
                ) {
                    Text("Reject Ad")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingAdId = null }) { Text("Cancel") }
            }
        )
    }

    if (rejectingKycUserId != null) {
        AlertDialog(
            onDismissRequest = { rejectingKycUserId = null },
            title = { Text("Reject / Revoke Aadhaar KYC") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it.take(300) },
                    label = { Text("Reason") },
                    placeholder = { Text("e.g. Name/address mismatch or trust review") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uid = rejectingKycUserId ?: return@Button
                        onRejectKyc(uid, rejectReason.ifBlank { "Could not verify submitted Aadhaar details." })
                        rejectingKycUserId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RejectedCrimson)
                ) {
                    Text("Confirm Rejection")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingKycUserId = null }) { Text("Cancel") }
            }
        )
    }

    val activeWarningTarget = warningTarget
    if (activeWarningTarget != null) {
        SendAdminWarningDialog(
            target = activeWarningTarget,
            onDismiss = { warningTarget = null },
            onConfirmSend = { severity, title, message ->
                onSendWarning(
                    activeWarningTarget.userId,
                    activeWarningTarget.userName,
                    severity,
                    title,
                    message,
                    activeWarningTarget.relatedReportId
                )
                warningTarget = null
            }
        )
    }
}

@Composable
private fun AdminUsersDatabaseTab(
    allUsersState: UiState<List<UserProfile>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: AadhaarStatus?,
    onStatusFilterChange: (AadhaarStatus?) -> Unit,
    onApproveKyc: (String) -> Unit,
    onRejectKycClick: (String) -> Unit,
    onWarnUserClick: (UserProfile) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search name, phone, email, city, Aadhaar...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search_input")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { onStatusFilterChange(null) },
                        label = { Text("All Users") }
                    )
                }
                items(AadhaarStatus.entries) { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { onStatusFilterChange(if (statusFilter == status) null else status) },
                        label = { Text(status.label) }
                    )
                }
            }
        }

        when (allUsersState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> EmptyStatePanel(
                icon = Icons.Filled.People,
                title = "Could not load users database",
                subtitle = allUsersState.message
            )
            is UiState.Success -> {
                val query = searchQuery.trim().lowercase()
                val filtered = allUsersState.data.filter { user ->
                    val matchesStatus = statusFilter == null || user.parsedAadhaarStatus == statusFilter
                    val matchesQuery = query.isBlank() ||
                        user.displayName.lowercase().contains(query) ||
                        user.aadhaarFullName.orEmpty().lowercase().contains(query) ||
                        user.email.lowercase().contains(query) ||
                        user.phone.orEmpty().lowercase().contains(query) ||
                        user.city.lowercase().contains(query) ||
                        user.state.lowercase().contains(query) ||
                        user.aadhaarAddress.orEmpty().lowercase().contains(query) ||
                        user.aadhaarLast4.orEmpty().contains(query)
                    matchesStatus && matchesQuery
                }

                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.People,
                        title = "No matching users",
                        subtitle = "Adjust your search or status filter to inspect registered OldX accounts."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = "Showing ${filtered.size} of ${allUsersState.data.size} registered users (Private Admin Directory)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(filtered, key = { it.userId.ifBlank { it.id } }) { user ->
                            AdminUserDirectoryCard(
                                profile = user,
                                onApproveKyc = { onApproveKyc(user.userId) },
                                onRejectKycClick = { onRejectKycClick(user.userId) },
                                onWarnClick = { onWarnUserClick(user) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserDirectoryCard(
    profile: UserProfile,
    onApproveKyc: () -> Unit,
    onRejectKycClick: () -> Unit,
    onWarnClick: () -> Unit
) {
    val context = LocalContext.current
    val kycStatus = profile.parsedAadhaarStatus

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${profile.userId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName.ifBlank { "OldX User" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!profile.aadhaarFullName.isNullOrBlank() &&
                        !profile.aadhaarFullName.equals(profile.displayName, ignoreCase = true)
                    ) {
                        Text(
                            text = "Aadhaar Name: ${profile.aadhaarFullName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                KycStatusBadge(status = kycStatus)
            }

            Spacer(Modifier.height(10.dp))

            // Contact & Location Details
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminInfoRow(
                        icon = Icons.Filled.Email,
                        label = "Email",
                        value = profile.email.ifBlank { "Not provided" }
                    )
                    AdminInfoRow(
                        icon = Icons.Filled.Call,
                        label = "Phone",
                        value = profile.phone?.takeIf { it.isNotBlank() }?.let {
                            "$it (${profile.parsedPhoneVisibility.label})"
                        } ?: "Not added yet"
                    )
                    AdminInfoRow(
                        icon = Icons.Filled.LocationOn,
                        label = "Profile Location",
                        value = "${profile.city}, ${profile.state}"
                    )
                    AdminInfoRow(
                        icon = Icons.Filled.Badge,
                        label = "Aadhaar",
                        value = buildString {
                            append(profile.maskedAadhaarDisplay ?: "Not submitted")
                            profile.parsedAadhaarMethod?.let { append(" • ${it.label}") }
                        }
                    )
                    AdminInfoRow(
                        icon = Icons.Filled.Home,
                        label = "Aadhaar Address",
                        value = buildString {
                            val addr = profile.aadhaarAddress?.takeIf { it.isNotBlank() }
                            if (addr != null) {
                                append(addr)
                                val cityState = listOfNotNull(
                                    profile.aadhaarCity?.takeIf { it.isNotBlank() },
                                    profile.aadhaarState?.takeIf { it.isNotBlank() }
                                ).joinToString(", ")
                                if (cityState.isNotBlank() && !addr.contains(cityState, ignoreCase = true)) {
                                    append(" ($cityState)")
                                }
                            } else {
                                append("No Aadhaar address submitted yet")
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Support Contact & Trust Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!profile.phone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${profile.phone}"))
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call")
                    }
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${profile.email}"))
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Email")
                }

                if (kycStatus == AadhaarStatus.VERIFIED) {
                    OutlinedButton(
                        onClick = onRejectKycClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Revoke", color = RejectedCrimson)
                    }
                } else if (profile.maskedAadhaarDisplay != null) {
                    Button(
                        onClick = onApproveKyc,
                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Verify")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onWarnClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, RejectedCrimson.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_warn_btn_${profile.userId}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = RejectedCrimson,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Send Official Safety Warning", color = RejectedCrimson, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AdminInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AdminAdReviewCard(
    ad: ClassifiedAd,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            AdPhotoSurface(
                imageBase64 = ad.imageBase64,
                category = ad.parsedCategory,
                title = ad.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = InrFormatter.format(ad.priceInr),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${ad.parsedCategory.shortLabel} • ${ad.parsedCondition.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(text = ad.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = ad.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${ad.locality}, ${ad.city}, ${ad.state} • Seller: ${ad.sellerName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRejectClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_reject_ad_${ad.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = RejectedCrimson)
                    Spacer(Modifier.width(4.dp))
                    Text("Reject", color = RejectedCrimson)
                }
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("admin_approve_ad_${ad.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Approve & Publish", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AdminKycReviewCard(
    profile: UserProfile,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.aadhaarFullName ?: profile.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${profile.email}${profile.phone?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Masked Aadhaar: ${profile.maskedAadhaarDisplay ?: "N/A"} (${profile.parsedAadhaarMethod?.label ?: "DigiLocker"})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!profile.aadhaarAddress.isNullOrBlank()) {
                        Text(
                            text = "Aadhaar Address: ${profile.aadhaarAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "City / State: ${profile.aadhaarCity ?: profile.city}, ${profile.aadhaarState ?: profile.state}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!profile.aadhaarHash.isNullOrBlank()) {
                        Text(
                            text = "SHA-256 Digest: ${profile.aadhaarHash.take(16)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRejectClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_reject_kyc_${profile.userId}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = RejectedCrimson)
                    Spacer(Modifier.width(4.dp))
                    Text("Reject", color = RejectedCrimson)
                }
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("admin_approve_kyc_${profile.userId}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Verify Aadhaar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
