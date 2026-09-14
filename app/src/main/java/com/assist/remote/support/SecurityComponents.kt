package com.assist.remote.support

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.assist.remote.support.ui.theme.EETeal

@Composable
fun SecurityCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleColor: Color = Color.Black,
    subtitleColor: Color = Color.Gray,
    subtitleFontWeight: FontWeight? = null,
    iconTint: Color = EETeal,
    iconContainerColor: Color = Color(0xFFFEE2E2),
    chevronTint: Color = Color.LightGray,
    containerColor: Color = Color.White,
    borderColor: Color = Color.LightGray.copy(alpha = 0.3f),
    compact: Boolean = false,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val padding = if (compact) 12.dp else 16.dp
    val iconContainerSize = if (compact) 32.dp else 40.dp
    val iconSize = if (compact) 18.dp else 24.dp
    val titleSize = if (compact) 14.sp else 15.sp
    val subtitleSize = if (compact) 12.sp else 13.sp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .padding(padding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconContainerSize)
                    .background(iconContainerColor, CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
            }
            Spacer(modifier = Modifier.width(if (compact) 12.dp else 16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = subtitleSize,
                    fontWeight = subtitleFontWeight,
                    color = subtitleColor,
                    maxLines = 2
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = chevronTint,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                )
            }
        }
    }
}

@Composable
fun ControlToggle(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(80.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .background(if (checked) EETeal.copy(alpha = 0.1f) else Color(0xFFF5F5F5), CircleShape)
                .clickable { onCheckedChange(!checked) }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) EETeal else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.Black,
            modifier = Modifier.padding(top = 4.dp),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.scale(0.7f),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = EETeal,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.LightGray
            )
        )
    }
}
