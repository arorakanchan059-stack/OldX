package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdStatus
import com.example.data.ClassifiedAd
import com.example.data.InrFormatter
import com.example.data.UiState
import com.example.ui.components.AdPhotoSurface
import com.example.ui.components.AdStatusChip
import com.example.ui.components.EmptyStatePanel

@Composable
fun MyAdsScreen(
    myAdsState: UiState<List<ClassifiedAd>>,
    onAdClick: (ClassifiedAd) -> Unit,
    onMarkSold: (String) -> Unit,
    onDeleteAd: (String) -> Unit,
    onPostNewAd: () -> Unit
) {
    var statusFilter by remember { mutableStateOf<AdStatus?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = "My Listings",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Track admin approval status, live ads, and sold items",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All") }
                    )
                }
                items(AdStatus.entries) { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = if (statusFilter == status) null else status },
                        label = { Text(status.label) }
                    )
                }
            }
        }

        when (myAdsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.Filled.Inventory2,
                    title = "Could not load your ads",
                    subtitle = myAdsState.message
                )
            }

            is UiState.Success -> {
                val filtered = myAdsState.data.filter { statusFilter == null || it.parsedStatus == statusFilter }
                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Inventory2,
                        title = if (statusFilter == null) "You haven't posted any ads yet" else "No ${statusFilter?.label} ads",
                        subtitle = "Complete Aadhaar verification and post your first item — admins review and publish quickly.",
                        action = {
                            Button(onClick = onPostNewAd, modifier = Modifier.testTag("my_ads_post_cta")) {
                                Text("Post an Ad")
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { ad ->
                            MyAdCard(
                                ad = ad,
                                onClick = { onAdClick(ad) },
                                onMarkSold = { onMarkSold(ad.id) },
                                onDelete = { onDeleteAd(ad.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyAdCard(
    ad: ClassifiedAd,
    onClick: () -> Unit,
    onMarkSold: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdPhotoSurface(
                    imageBase64 = ad.imageBase64,
                    category = ad.parsedCategory,
                    title = ad.title,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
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
                        AdStatusChip(status = ad.parsedStatus)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ad.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ad.locality}, ${ad.city} • ${InrFormatter.formatRelativeDate(ad.createdAt?.toDate())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (ad.parsedStatus == AdStatus.REJECTED && !ad.rejectionReason.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Rejection reason: ${ad.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (ad.parsedStatus == AdStatus.PUBLISHED) {
                    Button(
                        onClick = onMarkSold,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mark Sold")
                    }
                }
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Delete")
                }
            }
        }
    }
}
