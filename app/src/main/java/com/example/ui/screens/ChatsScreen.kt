package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.InrFormatter
import com.example.data.ReportReason
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.OnSunsetContainer
import com.example.ui.theme.RejectedCrimson
import com.example.ui.theme.SunsetContainer
import com.example.ui.theme.SunsetOrange
import com.example.viewmodel.AiActionState

@Composable
fun ChatsListScreen(
    chatsState: UiState<List<ChatThread>>,
    currentUserId: String,
    blockedUserIds: Set<String>,
    onChatClick: (ChatThread) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = "Secure Chats",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Real-time buyer & seller messaging with AI quick replies & abuse guard",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "Could not load chats",
                    subtitle = chatsState.message
                )
            }

            is UiState.Success -> {
                val chats = chatsState.data
                if (chats.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "No conversations yet",
                        subtitle = "Tap \"Chat with Seller\" on any live listing to start negotiating safely in real time."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(chats, key = { it.id }) { chat ->
                            val isBuyer = chat.buyerId == currentUserId
                            val otherUserId = if (isBuyer) chat.sellerId else chat.buyerId
                            val otherName = if (isBuyer) chat.sellerName else chat.buyerName
                            val roleLabel = if (isBuyer) "Buying" else "Selling"
                            val isBlocked = otherUserId in blockedUserIds

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    1.dp,
                                    if (isBlocked) RejectedCrimson.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChatClick(chat) }
                                    .testTag("chat_thread_${chat.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isBlocked) MaterialTheme.colorScheme.errorContainer
                                                else MaterialTheme.colorScheme.primaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = otherName.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (isBlocked) RejectedCrimson
                                            else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isBlocked) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Blocked",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = RejectedCrimson,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = InrFormatter.formatRelativeDate(
                                                    (chat.updatedAt ?: chat.createdAt)?.toDate()
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = roleLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "${chat.adTitle} • ${InrFormatter.format(chat.adPriceInr)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = chat.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatDetailScreen(
    chat: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    aiRepliesState: AiActionState<List<String>>,
    currentUserId: String,
    isCounterpartBlocked: Boolean,
    onBack: () -> Unit,
    onSendMessage: (text: String, offerAmountInr: Long?) -> Unit,
    onSuggestReplies: (List<ChatMessage>) -> Unit,
    onReportUser: (reason: ReportReason, details: String, flaggedExcerpt: String?) -> Unit,
    onBlockUser: (reason: String) -> Unit,
    onUnblockUser: () -> Unit
) {
    BackHandler(onBack = onBack)

    val isBuyer = chat.buyerId == currentUserId
    val counterpartName = if (isBuyer) chat.sellerName else chat.buyerName
    var draftText by remember { mutableStateOf("") }
    var showOfferDialog by remember { mutableStateOf(false) }
    var offerAmountText by remember { mutableStateOf((chat.adPriceInr * 9 / 10).coerceAtLeast(1L).toString()) }
    var offerNote by remember { mutableStateOf("Hi, would you consider this offer?") }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf(ReportReason.ABUSIVE_LANGUAGE) }
    var reportDetails by remember { mutableStateOf("") }
    var showBlockDialog by remember { mutableStateOf(false) }
    var blockReason by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val currentMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val latestCounterpartMessage = remember(currentMessages, currentUserId) {
        val otherMessages = currentMessages.filter { it.senderId != currentUserId }
        otherMessages.lastOrNull { it.flaggedAbusive } ?: otherMessages.lastOrNull()
    }
    val messageCount = currentMessages.size
    LaunchedEffect(messageCount) {
        if (messageCount > 0) {
            listState.animateScrollToItem(messageCount - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = counterpartName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${chat.adTitle} • ${InrFormatter.format(chat.adPriceInr)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isBuyer && !isCounterpartBlocked) {
                        TextButton(
                            onClick = { showOfferDialog = true },
                            modifier = Modifier.testTag("make_offer_button")
                        ) {
                            Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Offer")
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("chat_safety_menu_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat safety options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report $counterpartName", color = RejectedCrimson) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Flag, contentDescription = null, tint = RejectedCrimson)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showReportDialog = true
                                },
                                modifier = Modifier.testTag("chat_report_user_menu_item")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isCounterpartBlocked) "Unblock $counterpartName"
                                        else "Block $counterpartName",
                                        color = if (isCounterpartBlocked) MaterialTheme.colorScheme.primary else RejectedCrimson
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = if (isCounterpartBlocked) MaterialTheme.colorScheme.primary else RejectedCrimson
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    if (isCounterpartBlocked) onUnblockUser() else showBlockDialog = true
                                },
                                modifier = Modifier.testTag("chat_block_user_menu_item")
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                if (isCounterpartBlocked) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = RejectedCrimson,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "You blocked $counterpartName. Unblock to send messages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onUnblockUser,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("chat_unblock_banner_button")
                        ) {
                            Text("Unblock")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                    // AI Smart Replies Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = { onSuggestReplies(currentMessages) },
                            enabled = aiRepliesState !is AiActionState.Loading,
                            label = {
                                Text(
                                    if (aiRepliesState is AiActionState.Loading) "Thinking..."
                                    else "AI Replies"
                                )
                            },
                            leadingIcon = {
                                if (aiRepliesState is AiActionState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            modifier = Modifier.testTag("ai_suggest_replies_button")
                        )
                        Spacer(Modifier.width(8.dp))
                        when (aiRepliesState) {
                            is AiActionState.Idle -> {
                                Text(
                                    text = "Tap for smart contextual reply ideas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is AiActionState.Loading -> Unit
                            is AiActionState.Error -> {
                                Text(
                                    text = aiRepliesState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is AiActionState.Success -> {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(aiRepliesState.data) { reply ->
                                        SuggestionChip(
                                            onClick = { draftText = reply },
                                            label = {
                                                Text(
                                                    text = reply,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it.take(1000) },
                            placeholder = { Text("Write a secure message...") },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val trimmed = draftText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendMessage(trimmed, null)
                                    draftText = ""
                                }
                            },
                            enabled = draftText.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (draftText.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .testTag("send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (draftText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Persistent OldX Safety Banner
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Meet in public places, inspect before paying, and never share OTPs or UPI PINs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            when (messagesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "Unable to load messages",
                        subtitle = messagesState.message
                    )
                }

                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(messagesState.data, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            ChatBubble(message = msg, isMine = isMine)
                        }
                    }
                }
            }
        }
    }

    if (showOfferDialog) {
        AlertDialog(
            onDismissRequest = { showOfferDialog = false },
            title = { Text("Make a Price Offer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Asking price: ${InrFormatter.format(chat.adPriceInr)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = offerAmountText,
                        onValueChange = { offerAmountText = it.filter { c -> c.isDigit() }.take(9) },
                        label = { Text("Your Offer (₹ INR)") },
                        prefix = { Text("₹ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = offerNote,
                        onValueChange = { offerNote = it.take(200) },
                        label = { Text("Message") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = offerAmountText.toLongOrNull()
                        if (amt != null && amt > 0L) {
                            onSendMessage(offerNote.ifBlank { "Offer submitted" }, amt)
                            showOfferDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_offer_button")
                ) {
                    Text("Send Offer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOfferDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report $counterpartName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Abusive language, harassment, or scam reports are highlighted directly to the OldX Admin team so they can warn or act on this account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            ReportReason.ABUSIVE_LANGUAGE,
                            ReportReason.HARASSMENT,
                            ReportReason.SCAM_FRAUD,
                            ReportReason.SPAM,
                            ReportReason.OTHER
                        ).forEach { reason ->
                            FilterChip(
                                selected = reportReason == reason,
                                onClick = { reportReason = reason },
                                label = { Text(reason.label) }
                            )
                        }
                    }
                    if (latestCounterpartMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Attached recent message:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RejectedCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "\"${latestCounterpartMessage.text.take(180)}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it.take(400) },
                        label = { Text("What happened? (optional)") },
                        placeholder = { Text("Describe the abusive language or scam attempt...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_report_details_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportUser(
                            reportReason,
                            reportDetails.trim(),
                            latestCounterpartMessage?.text?.take(400)
                        )
                        reportDetails = ""
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RejectedCrimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_chat_report_button")
                ) {
                    Text("Report to Admin")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block $counterpartName?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You will no longer see their ads in Explore or be able to exchange messages in this chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = blockReason,
                        onValueChange = { blockReason = it.take(150) },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("e.g. Abusive behavior, spam") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBlockUser(blockReason.trim())
                        blockReason = ""
                        showBlockDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RejectedCrimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_chat_block_button")
                ) {
                    Text("Block User")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    isMine: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            border = when {
                message.flaggedAbusive -> BorderStroke(1.5.dp, RejectedCrimson)
                isMine -> null
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.flaggedAbusive) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = RejectedCrimson,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Abusive language flagged • Admin notified",
                                style = MaterialTheme.typography.labelSmall,
                                color = RejectedCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (message.offerAmountInr != null) {
                    Surface(
                        color = SunsetContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalOffer,
                                contentDescription = null,
                                tint = SunsetOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Offer: ${InrFormatter.format(message.offerAmountInr)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = OnSunsetContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = InrFormatter.formatRelativeDate(message.createdAt?.toDate()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}
