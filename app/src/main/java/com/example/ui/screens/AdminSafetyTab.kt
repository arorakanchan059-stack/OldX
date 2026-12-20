package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.InrFormatter
import com.example.data.ReportReason
import com.example.data.ReportStatus
import com.example.data.ReportType
import com.example.data.SafetyReport
import com.example.data.UiState
import com.example.data.WarningSeverity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.RejectedCrimson
import com.example.ui.theme.VerifiedEmerald

data class WarningDraftTarget(
    val userId: String,
    val userName: String,
    val relatedReportId: String? = null,
    val suggestedTitle: String = "Community Safety Warning",
    val suggestedMessage: String = "Abusive or unsafe behavior was detected on your OldX account. Please keep all listings and chats respectful to avoid account restrictions."
)

private enum class SafetyFilter(val label: String) {
    ALL("All"),
    ABUSE_ONLY("Abuse Alerts"),
    OPEN_ONLY("Open"),
    HANDLED("Actioned")
}

@Composable
fun AdminSafetyReportsTab(
    reportsState: UiState<List<SafetyReport>>,
    onWarnUserClick: (WarningDraftTarget) -> Unit,
    onRemoveReportedAd: (adId: String, reportId: String) -> Unit,
    onResolveReport: (reportId: String, status: ReportStatus, note: String?) -> Unit
) {
    var activeFilter by remember { mutableStateOf(SafetyFilter.ALL) }

    when (reportsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        is UiState.Error -> EmptyStatePanel(
            icon = Icons.Filled.Shield,
            title = "Could not load safety reports",
            subtitle = reportsState.message
        )

        is UiState.Success -> {
            val allReports = reportsState.data
            val abuseCount = allReports.count { it.isHighSeverity && it.parsedStatus == ReportStatus.OPEN }
            val openCount = allReports.count { it.parsedStatus == ReportStatus.OPEN }

            val filtered = allReports.filter { report ->
                when (activeFilter) {
                    SafetyFilter.ALL -> true
                    SafetyFilter.ABUSE_ONLY -> report.isHighSeverity || report.parsedReason == ReportReason.ABUSIVE_LANGUAGE
                    SafetyFilter.OPEN_ONLY -> report.parsedStatus == ReportStatus.OPEN
                    SafetyFilter.HANDLED -> report.parsedStatus != ReportStatus.OPEN
                }
            }.sortedWith(
                compareByDescending<SafetyReport> { it.parsedStatus == ReportStatus.OPEN }
                    .thenByDescending { it.isHighSeverity }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            Column(modifier = Modifier.fillMaxSize()) {
                if (abuseCount > 0) {
                    Surface(
                        color = RejectedCrimson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_abuse_alert_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "$abuseCount high-priority abusive language alert${if (abuseCount == 1) "" else "s"} requiring Admin review & warning.",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SafetyFilter.entries) { filter ->
                        val label = when (filter) {
                            SafetyFilter.ALL -> "All (${allReports.size})"
                            SafetyFilter.ABUSE_ONLY -> "Abuse Alerts ($abuseCount)"
                            SafetyFilter.OPEN_ONLY -> "Open ($openCount)"
                            SafetyFilter.HANDLED -> "Actioned"
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(label) }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Shield,
                        title = "All clear!",
                        subtitle = "No safety reports or abusive language alerts match this filter."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { report ->
                            SafetyReportCard(
                                report = report,
                                onWarnClick = {
                                    val isAbuse = report.parsedType == ReportType.ABUSE_ALERT ||
                                        report.parsedReason == ReportReason.ABUSIVE_LANGUAGE
                                    onWarnUserClick(
                                        WarningDraftTarget(
                                            userId = report.targetUserId,
                                            userName = report.targetUserName,
                                            relatedReportId = report.id,
                                            suggestedTitle = if (isAbuse) {
                                                "Warning: Abusive Language Detected"
                                            } else {
                                                "Safety Warning: ${report.parsedReason.label}"
                                            },
                                            suggestedMessage = if (isAbuse) {
                                                "Your recent message/listing on OldX violated our respectful community guidelines. Further abusive language will result in KYC revocation and account suspension."
                                            } else {
                                                "A safety report (${report.parsedReason.label}) was reviewed on your OldX account. Please follow OldX safe trade policies immediately."
                                            }
                                        )
                                    )
                                },
                                onRemoveAd = {
                                    report.adId?.let { adId -> onRemoveReportedAd(adId, report.id) }
                                },
                                onResolve = {
                                    onResolveReport(report.id, ReportStatus.RESOLVED, "Reviewed and resolved by Admin.")
                                },
                                onDismiss = {
                                    onResolveReport(report.id, ReportStatus.DISMISSED, "Dismissed by Admin.")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyReportCard(
    report: SafetyReport,
    onWarnClick: () -> Unit,
    onRemoveAd: () -> Unit,
    onResolve: () -> Unit,
    onDismiss: () -> Unit
) {
    val isHigh = report.isHighSeverity
    val isOpen = report.parsedStatus == ReportStatus.OPEN

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isHigh && isOpen) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isHigh && isOpen) 2.dp else 1.dp,
            color = if (isHigh && isOpen) RejectedCrimson else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_report_card_${report.id}")
    ) {
        Column {
            // High-visibility Abuse Alert header strip
            if (isHigh) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RejectedCrimson)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (report.parsedType == ReportType.ABUSE_ALERT) {
                                "ABUSIVE LANGUAGE ALERT"
                            } else {
                                "HIGH PRIORITY SAFETY REPORT"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = InrFormatter.formatRelativeDate(report.createdAt?.toDate()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (isHigh) Icons.Filled.Gavel else Icons.Filled.Flag,
                            contentDescription = null,
                            tint = if (isHigh) RejectedCrimson else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${report.parsedType.label}: ${report.parsedReason.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ReportStatusBadge(status = report.parsedStatus)
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Reported User: ${report.targetUserName.ifBlank { report.targetUserId }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Reported By: ${report.reporterName}${if (!isHigh) " • ${InrFormatter.formatRelativeDate(report.createdAt?.toDate())}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!report.adTitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Listing: ${report.adTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!report.flaggedExcerpt.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RejectedCrimson.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "FLAGGED CONTENT / MESSAGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = RejectedCrimson,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "\"${report.flaggedExcerpt}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (report.details.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = report.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!report.adminActionNote.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Admin Note: ${report.adminActionNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VerifiedEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Primary Admin Actions: Send Warning & Remove Ad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onWarnClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RejectedCrimson,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_warn_user_${report.id}")
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Send Warning", fontWeight = FontWeight.Bold)
                    }

                    if (!report.adId.isNullOrBlank() && isOpen) {
                        OutlinedButton(
                            onClick = onRemoveAd,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RejectedCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_remove_reported_ad_${report.id}")
                        ) {
                            Icon(
                                Icons.Filled.DeleteForever,
                                contentDescription = null,
                                tint = RejectedCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Remove Ad", color = RejectedCrimson)
                        }
                    }
                }

                if (isOpen) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("admin_dismiss_report_${report.id}")
                        ) {
                            Text("Dismiss")
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = onResolve,
                            modifier = Modifier.testTag("admin_resolve_report_${report.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Resolved")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatusBadge(status: ReportStatus) {
    val bg = when (status) {
        ReportStatus.OPEN -> RejectedCrimson
        ReportStatus.WARNED -> PendingAmber
        ReportStatus.RESOLVED -> VerifiedEmerald
        ReportStatus.DISMISSED -> MaterialTheme.colorScheme.outline
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SendAdminWarningDialog(
    target: WarningDraftTarget,
    onDismiss: () -> Unit,
    onConfirmSend: (severity: WarningSeverity, title: String, message: String) -> Unit
) {
    var severity by remember(target) { mutableStateOf(WarningSeverity.CAUTION) }
    var title by remember(target) { mutableStateOf(target.suggestedTitle) }
    var message by remember(target) { mutableStateOf(target.suggestedMessage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = RejectedCrimson)
                Spacer(Modifier.width(8.dp))
                Text("Warn ${target.userName}")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This official warning will appear prominently on the user's screen and profile until they acknowledge it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WarningSeverity.entries.forEach { level ->
                        FilterChip(
                            selected = severity == level,
                            onClick = { severity = level },
                            label = { Text(level.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Warning Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_warning_title_input")
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(600) },
                    label = { Text("Warning Message to User") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_warning_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && message.isNotBlank()) {
                        onConfirmSend(severity, title.trim(), message.trim())
                    }
                },
                enabled = title.isNotBlank() && message.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RejectedCrimson,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("admin_confirm_send_warning_button")
            ) {
                Text("Send ${severity.label}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
