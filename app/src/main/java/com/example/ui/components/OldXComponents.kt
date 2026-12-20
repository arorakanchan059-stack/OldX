package com.example.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AadhaarStatus
import com.example.data.AdCategory
import com.example.data.AdStatus
import com.example.data.ImageUtils
import com.example.ui.theme.DeepIndigoMid
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.RejectedCrimson
import com.example.ui.theme.RejectedCrimsonBg
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SoldSlate
import com.example.ui.theme.SoldSlateBg
import com.example.ui.theme.SunsetOrange
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg

fun categoryIcon(category: AdCategory): ImageVector = when (category) {
    AdCategory.MOBILES -> Icons.Filled.Smartphone
    AdCategory.VEHICLES -> Icons.Filled.DirectionsCar
    AdCategory.ELECTRONICS -> Icons.Filled.LaptopMac
    AdCategory.FURNITURE -> Icons.Filled.Chair
    AdCategory.APPLIANCES -> Icons.Filled.Kitchen
    AdCategory.FASHION -> Icons.Filled.Checkroom
    AdCategory.BOOKS -> Icons.AutoMirrored.Filled.MenuBook
    AdCategory.PROPERTY -> Icons.Filled.HomeWork
}

fun categoryGradient(category: AdCategory): List<Color> = when (category) {
    AdCategory.MOBILES -> listOf(ElectricViolet, MidnightIndigo)
    AdCategory.VEHICLES -> listOf(Color(0xFFEA580C), Color(0xFFFFA928))
    AdCategory.ELECTRONICS -> listOf(RoyalIndigo, Color(0xFF00A87E))
    AdCategory.FURNITURE -> listOf(Color(0xFF5B21B6), Color(0xFFEA580C))
    AdCategory.APPLIANCES -> listOf(DeepIndigoMid, Color(0xFF0EA5E9))
    AdCategory.FASHION -> listOf(Color(0xFF6D28D9), Color(0xFFDB2777))
    AdCategory.BOOKS -> listOf(Color(0xFF00876A), Color(0xFF65A30D))
    AdCategory.PROPERTY -> listOf(ElectricViolet, DeepIndigoMid)
}

@Composable
fun AdPhotoSurface(
    imageBase64: String?,
    category: AdCategory,
    title: String,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState(
        initialValue = ImageUtils.getCachedBitmap(imageBase64),
        key1 = imageBase64
    ) {
        if (imageBase64.isNullOrBlank()) {
            value = null
        } else if (value == null) {
            value = withContext(Dispatchers.Default) {
                ImageUtils.decodeBase64Bitmap(imageBase64)
            }
        }
    }
    Box(
        modifier = modifier
            .background(Brush.linearGradient(categoryGradient(category))),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(category),
                        contentDescription = category.label,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = category.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun AadhaarVerifiedPill(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = VerifiedEmeraldBg,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Aadhaar Verified",
                tint = VerifiedEmerald,
                modifier = Modifier.size(if (compact) 13.dp else 15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (compact) "Aadhaar KYC" else "Aadhaar Verified Seller",
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                color = VerifiedEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AdStatusChip(
    status: AdStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        AdStatus.PUBLISHED -> VerifiedEmeraldBg to VerifiedEmerald
        AdStatus.PENDING_APPROVAL -> PendingAmberBg to PendingAmber
        AdStatus.REJECTED -> RejectedCrimsonBg to RejectedCrimson
        AdStatus.SOLD -> SoldSlateBg to SoldSlate
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun KycStatusBadge(
    status: AadhaarStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        AadhaarStatus.VERIFIED -> VerifiedEmeraldBg to VerifiedEmerald
        AadhaarStatus.PENDING -> PendingAmberBg to PendingAmber
        AadhaarStatus.REJECTED -> RejectedCrimsonBg to RejectedCrimson
        AadhaarStatus.UNVERIFIED -> SoldSlateBg to SoldSlate
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun OldXWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_oldx_brand),
            contentDescription = "OldX logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Old",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "X",
            style = MaterialTheme.typography.headlineSmall,
            color = SunsetOrange,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}
