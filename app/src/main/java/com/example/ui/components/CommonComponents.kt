package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AccountEntity
import com.example.data.MaterialEntity
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.LocalStockColors
import com.example.ui.theme.TealSecondary
import com.example.util.ImageHelper

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun AccountAvatar(
    account: AccountEntity,
    size: Dp = 44.dp,
    borderWidth: Dp = 2.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(account.photoBase64) {
        if (account.photoBase64.isNotBlank()) ImageHelper.decodeBase64(account.photoBase64) else null
    }
    val bgColor = if (account.isAdmin) CobaltPrimary else TealSecondary
    val borderColor = if (account.isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(borderWidth, borderColor, CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "${account.name} avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = account.initials,
                style = if (size >= 64.dp) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.labelLarge
                },
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

@Composable
fun MaterialThumbnail(
    material: MaterialEntity,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(material.photoBase64) {
        if (material.photoBase64.isNotBlank()) ImageHelper.decodeBase64(material.photoBase64) else null
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = material.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = material.name,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.48f),
            )
        }
    }
}

@Composable
fun PhotoPreviewBox(
    base64: String,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(base64) { ImageHelper.decodeBase64(base64) }
    if (bitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Selected material photo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun StockBadge(
    stock: Int,
    unit: String,
    modifier: Modifier = Modifier,
) {
    val stockColors = LocalStockColors.current
    val isLow = stock <= 5
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (isLow) stockColors.stockOutContainer else stockColors.stockInContainer,
    ) {
        Text(
            text = "$stock $unit",
            style = CodeTextStyle,
            color = if (isLow) stockColors.onStockOutContainer else stockColors.onStockInContainer,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun TransactionTypeBadge(
    type: String,
    modifier: Modifier = Modifier,
) {
    val stockColors = LocalStockColors.current
    val isIn = type == "IN"
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (isIn) stockColors.stockInContainer else stockColors.stockOutContainer,
    ) {
        Text(
            text = type,
            style = CodeTextStyle,
            color = if (isIn) stockColors.onStockInContainer else stockColors.onStockOutContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}
