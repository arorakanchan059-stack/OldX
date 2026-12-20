package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.OldXRepository
import com.example.data.ReportStatus
import com.example.data.UiState
import com.example.data.WarningSeverity
import com.example.ui.screens.AadhaarKycScreen
import com.example.ui.screens.AdDetailScreen
import com.example.ui.screens.AdminModerationScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MyAdsScreen
import com.example.ui.screens.PostAdScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.RejectedCrimson
import com.example.viewmodel.AiActionState
import com.example.viewmodel.OldXViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class OldXTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_tab_explore"),
    CHATS("Chats", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_tab_chats"),
    SELL("Sell", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline, "nav_tab_sell"),
    MY_ADS("My Ads", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_tab_my_ads"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.PersonOutline, "nav_tab_profile")
}

private sealed interface SubScreen {
    data object None : SubScreen
    data class AdDetail(val adId: String) : SubScreen
    data class ChatDetail(val chatId: String) : SubScreen
    data object AadhaarKyc : SubScreen
}

@Composable
fun OldXRootApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedOldXShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedOldXShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OldXViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OldXViewModel(
                    repository = OldXRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email.orEmpty(),
                    emailVerified = user.isEmailVerified
                )
            }
        }
    )

    LaunchedEffect(user.uid) {
        viewModel.bootstrapUserProfile(user)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val filteredAdsState by viewModel.filteredAdsState.collectAsStateWithLifecycle()
    val publishedAdsState by viewModel.publishedAdsState.collectAsStateWithLifecycle()
    val myAdsState by viewModel.myAdsState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val activeChatMessagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()
    val pendingAdsState by viewModel.pendingAdsState.collectAsStateWithLifecycle()
    val pendingKycState by viewModel.pendingKycState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
    val myWarnings by viewModel.myWarningsState.collectAsStateWithLifecycle()
    val aiListingState by viewModel.aiListingState.collectAsStateWithLifecycle()
    val aiPhotoFeedbackState by viewModel.aiPhotoFeedbackState.collectAsStateWithLifecycle()
    val aiChatRepliesState by viewModel.aiChatRepliesState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val openReportsCount = (reportsState as? UiState.Success)?.data
        ?.count { it.parsedStatus == ReportStatus.OPEN } ?: 0
    val pendingAdminCount =
        ((pendingAdsState as? UiState.Success)?.data?.size ?: 0) +
            ((pendingKycState as? UiState.Success)?.data?.size ?: 0) +
            openReportsCount

    val activeUnacknowledgedWarning = myWarnings.firstOrNull { !it.acknowledged }

    var selectedTab by remember { mutableStateOf(OldXTab.EXPLORE) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var showAdminSubTab by remember { mutableStateOf(false) }

    // Unmistakable official warning dialog from Admin when user has an unacknowledged warning
    if (activeUnacknowledgedWarning != null) {
        val isFinal = activeUnacknowledgedWarning.parsedSeverity == WarningSeverity.FINAL_WARNING
        AlertDialog(
            onDismissRequest = {},
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (isFinal) RejectedCrimson else PendingAmber
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = activeUnacknowledgedWarning.title,
                        color = if (isFinal) RejectedCrimson else MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            text = {
                Column {
                    Surface(
                        color = if (isFinal) RejectedCrimson else PendingAmber,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = activeUnacknowledgedWarning.parsedSeverity.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = activeUnacknowledgedWarning.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.acknowledgeWarning(activeUnacknowledgedWarning.id) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RejectedCrimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("modal_acknowledge_warning_button")
                ) {
                    Text("I Understand & Acknowledge")
                }
            }
        )
    }

    // Resolve full-screen sub-screens first
    when (val current = subScreen) {
        is SubScreen.AadhaarKyc -> {
            AadhaarKycScreen(
                userProfile = userProfile,
                isBusy = isBusy,
                onBack = { subScreen = SubScreen.None },
                onSubmitKyc = { fullName, rawDigits, address, city, state, method ->
                    viewModel.submitAadhaarKyc(fullName, rawDigits, address, city, state, method) {
                        subScreen = SubScreen.None
                    }
                }
            )
            return
        }

        is SubScreen.AdDetail -> {
            val allKnownAds =
                ((publishedAdsState as? UiState.Success)?.data.orEmpty()) +
                    ((myAdsState as? UiState.Success)?.data.orEmpty()) +
                    ((pendingAdsState as? UiState.Success)?.data.orEmpty())
            val ad = allKnownAds.firstOrNull { it.id == current.adId }
            if (ad != null) {
                AdDetailScreen(
                    ad = ad,
                    currentUserId = user.uid,
                    isFavorite = ad.id in favoriteIds,
                    isSellerBlocked = ad.sellerId in blockedUserIds,
                    isBusy = isBusy,
                    onBack = { subScreen = SubScreen.None },
                    onToggleFavorite = { viewModel.toggleFavorite(ad.id) },
                    onStartChat = {
                        viewModel.startOrOpenChat(ad) { chatId ->
                            subScreen = SubScreen.ChatDetail(chatId)
                        }
                    },
                    onMarkSold = { viewModel.markAdAsSold(ad.id) },
                    onDeleteAd = {
                        viewModel.deleteAd(ad.id) { subScreen = SubScreen.None }
                    },
                    onReportAd = { reason, details ->
                        viewModel.reportAd(ad, reason, details)
                    },
                    onBlockSeller = { reason ->
                        viewModel.blockUser(
                            targetUserId = ad.sellerId,
                            targetUserName = ad.sellerName,
                            reason = reason.ifBlank { null },
                            onBlocked = { subScreen = SubScreen.None }
                        )
                    },
                    onUnblockSeller = {
                        viewModel.unblockUser(ad.sellerId, ad.sellerName)
                    }
                )
                return
            } else {
                subScreen = SubScreen.None
            }
        }

        is SubScreen.ChatDetail -> {
            val chat = (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == current.chatId }
            LaunchedEffect(current.chatId) {
                viewModel.openChat(current.chatId)
            }
            if (chat != null) {
                val counterpartId = if (chat.buyerId == user.uid) chat.sellerId else chat.buyerId
                val counterpartName = if (chat.buyerId == user.uid) chat.sellerName else chat.buyerName
                ChatDetailScreen(
                    chat = chat,
                    messagesState = activeChatMessagesState,
                    aiRepliesState = aiChatRepliesState,
                    currentUserId = user.uid,
                    isCounterpartBlocked = counterpartId in blockedUserIds,
                    onBack = {
                        viewModel.openChat(null)
                        subScreen = SubScreen.None
                    },
                    onSendMessage = { text, offer ->
                        viewModel.sendMessage(chat, text, offer)
                    },
                    onSuggestReplies = { recentMessages ->
                        viewModel.generateChatReplies(chat, recentMessages)
                    },
                    onReportUser = { reason, details, excerpt ->
                        viewModel.reportChatUser(chat, reason, details, excerpt)
                    },
                    onBlockUser = { reason ->
                        viewModel.blockUser(counterpartId, counterpartName, reason.ifBlank { null })
                    },
                    onUnblockUser = {
                        viewModel.unblockUser(counterpartId, counterpartName)
                    }
                )
                return
            } else {
                ChatDetailScreen(
                    chat = com.example.data.ChatThread(
                        id = current.chatId,
                        adTitle = "Loading conversation...",
                        sellerName = "Seller",
                        buyerName = "Buyer"
                    ),
                    messagesState = UiState.Loading,
                    aiRepliesState = AiActionState.Idle,
                    currentUserId = user.uid,
                    isCounterpartBlocked = false,
                    onBack = {
                        viewModel.openChat(null)
                        subScreen = SubScreen.None
                    },
                    onSendMessage = { _, _ -> },
                    onSuggestReplies = {},
                    onReportUser = { _, _, _ -> },
                    onBlockUser = {},
                    onUnblockUser = {}
                )
                return
            }
        }

        SubScreen.None -> Unit
    }

    // Primary Tabbed Adaptive Shell
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        OldXTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val showBadge = tab == OldXTab.MY_ADS && viewModel.isAdmin && pendingAdminCount > 0
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                label = {
                                    Text(
                                        text = if (tab == OldXTab.MY_ADS && viewModel.isAdmin) "Ads & Admin" else tab.label,
                                        maxLines = 1
                                    )
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge { Text("$pendingAdminCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        OldXTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val showBadge = tab == OldXTab.MY_ADS && viewModel.isAdmin && pendingAdminCount > 0
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge { Text("$pendingAdminCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        OldXTab.EXPLORE -> {
                            ExploreScreen(
                                adsState = filteredAdsState,
                                filters = filters,
                                favoriteIds = favoriteIds,
                                userProfile = userProfile,
                                onSearchChange = viewModel::updateSearchQuery,
                                onCategoryClick = viewModel::selectCategory,
                                onStateAndCitySelected = viewModel::selectStateAndCityFilter,
                                onClearLocationToAllIndia = viewModel::clearLocationFilterToAllIndia,
                                onDetectedLocation = { loc -> viewModel.applyDetectedGpsLocation(loc) },
                                onSortSelected = viewModel::selectSortOption,
                                onToggleFavoritesFilter = viewModel::toggleOnlyFavorites,
                                onToggleFavoriteAd = viewModel::toggleFavorite,
                                onAdClick = { ad -> subScreen = SubScreen.AdDetail(ad.id) },
                                onOpenKyc = { subScreen = SubScreen.AadhaarKyc },
                                onOpenPostAd = { selectedTab = OldXTab.SELL }
                            )
                        }

                        OldXTab.CHATS -> {
                            ChatsListScreen(
                                chatsState = chatsState,
                                currentUserId = user.uid,
                                blockedUserIds = blockedUserIds,
                                onChatClick = { chat ->
                                    viewModel.openChat(chat.id)
                                    subScreen = SubScreen.ChatDetail(chat.id)
                                }
                            )
                        }

                        OldXTab.SELL -> {
                            PostAdScreen(
                                userProfile = userProfile,
                                isAdmin = viewModel.isAdmin,
                                isBusy = isBusy,
                                aiListingState = aiListingState,
                                aiPhotoFeedbackState = aiPhotoFeedbackState,
                                onGenerateAiDraft = viewModel::generateAiAdDraft,
                                onAnalyzePhoto = viewModel::analyzeAdPhoto,
                                onClearAiStates = {
                                    viewModel.clearAiListingState()
                                    viewModel.clearAiPhotoFeedback()
                                },
                                onOpenKyc = { subScreen = SubScreen.AadhaarKyc },
                                onOpenAdminReview = {
                                    showAdminSubTab = true
                                    selectedTab = OldXTab.MY_ADS
                                },
                                onSubmitAd = { title, desc, cat, cond, price, neg, city, loc, st, lat, lng, img ->
                                    viewModel.createAd(
                                        title = title,
                                        description = desc,
                                        category = cat,
                                        condition = cond,
                                        priceInr = price,
                                        negotiable = neg,
                                        city = city,
                                        locality = loc,
                                        state = st,
                                        latitude = lat,
                                        longitude = lng,
                                        imageBase64 = img,
                                        onSuccess = {
                                            showAdminSubTab = false
                                            selectedTab = OldXTab.MY_ADS
                                        }
                                    )
                                }
                            )
                        }

                        OldXTab.MY_ADS -> {
                            if (viewModel.isAdmin) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    SingleChoiceSegmentedButtonRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        SegmentedButton(
                                            selected = !showAdminSubTab,
                                            onClick = { showAdminSubTab = false },
                                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                            modifier = Modifier.testTag("segment_my_ads")
                                        ) {
                                            Text("My Listings")
                                        }
                                        SegmentedButton(
                                            selected = showAdminSubTab,
                                            onClick = { showAdminSubTab = true },
                                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                            icon = {
                                                Icon(
                                                    imageVector = Icons.Filled.AdminPanelSettings,
                                                    contentDescription = null
                                                )
                                            },
                                            modifier = Modifier.testTag("segment_admin_queue")
                                        ) {
                                            Text("Admin Portal ($pendingAdminCount)")
                                        }
                                    }

                                    if (showAdminSubTab) {
                                        AdminModerationScreen(
                                            pendingAdsState = pendingAdsState,
                                            pendingKycState = pendingKycState,
                                            reportsState = reportsState,
                                            allUsersState = allUsersState,
                                            onApproveAd = viewModel::approveAd,
                                            onRejectAd = viewModel::rejectAd,
                                            onApproveKyc = viewModel::approveKyc,
                                            onRejectKyc = viewModel::rejectKyc,
                                            onSendWarning = viewModel::sendAdminWarning,
                                            onResolveReport = viewModel::resolveReport,
                                            onRemoveReportedAd = viewModel::removeReportedAd
                                        )
                                    } else {
                                        MyAdsScreen(
                                            myAdsState = myAdsState,
                                            onAdClick = { ad -> subScreen = SubScreen.AdDetail(ad.id) },
                                            onMarkSold = viewModel::markAdAsSold,
                                            onDeleteAd = { adId -> viewModel.deleteAd(adId) },
                                            onPostNewAd = { selectedTab = OldXTab.SELL }
                                        )
                                    }
                                }
                            } else {
                                MyAdsScreen(
                                    myAdsState = myAdsState,
                                    onAdClick = { ad -> subScreen = SubScreen.AdDetail(ad.id) },
                                    onMarkSold = viewModel::markAdAsSold,
                                    onDeleteAd = { adId -> viewModel.deleteAd(adId) },
                                    onPostNewAd = { selectedTab = OldXTab.SELL }
                                )
                            }
                        }

                        OldXTab.PROFILE -> {
                            ProfileScreen(
                                userProfile = userProfile,
                                userEmail = user.email.orEmpty(),
                                isAdmin = viewModel.isAdmin,
                                savedCount = favoriteIds.size,
                                blockedUsers = blockedUsers,
                                warnings = myWarnings,
                                isBusy = isBusy,
                                onOpenKyc = { subScreen = SubScreen.AadhaarKyc },
                                onOpenAdmin = {
                                    showAdminSubTab = true
                                    selectedTab = OldXTab.MY_ADS
                                },
                                onSaveProfile = { name, phone, visibility, city, state ->
                                    viewModel.updateProfile(name, phone, visibility, city, state)
                                },
                                onUnblockUser = { uid, name ->
                                    viewModel.unblockUser(uid, name)
                                },
                                onAcknowledgeWarning = viewModel::acknowledgeWarning,
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
