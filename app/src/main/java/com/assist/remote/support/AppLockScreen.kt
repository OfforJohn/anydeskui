package com.assist.remote.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppLockScreen(
    onBackClick: () -> Unit,
    isGlobalProtected: Boolean,
    isBankProtected: Boolean,
    onBankToggle: (Boolean) -> Unit,
    isCryptoProtected: Boolean,
    onCryptoToggle: (Boolean) -> Unit,
    isMessengerProtected: Boolean,
    onMessengerToggle: (Boolean) -> Unit,
    isEmailProtected: Boolean,
    onEmailToggle: (Boolean) -> Unit,
    onProtectClick: (String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulsation")
    
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulseScale"
    )
    
    val isAnyAppProtected = isBankProtected || isCryptoProtected || isMessengerProtected || isEmailProtected
    val effectiveProtection = isGlobalProtected || isAnyAppProtected
    val primaryGreen = Color(0xFF087F85) // Matching the teal in the image

    val pulseColor by infiniteTransition.animateColor(
        initialValue = if (effectiveProtection) primaryGreen.copy(alpha = 0.4f) else Color.Gray.copy(alpha = 0.4f),
        targetValue = if (effectiveProtection) primaryGreen else Color.Gray,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulseColor"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp)
        ) {
            // TOP BAR - Covering status bar area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp) // Cover status bar
                    .padding(horizontal = 8.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.Black
                    )
                }
                Text(
                    text = "App lock",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f).padding(end = 40.dp),
                    textAlign = TextAlign.Center
                )
            }

            // SHIELD ICON (Updated with Pulsing Border and Bigger Lock)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(110.dp)
            ) {
                // Pulsing outer ring
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(pulseScale)
                        .background(pulseColor.copy(alpha = 0.1f), CircleShape)
                        .border(2.dp, pulseColor, CircleShape)
                )
                
                // Main circular background
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(100.dp)
                        .background(Color(0xFFF5F5F5), CircleShape)
                ) {
                    // Shield Outline
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (effectiveProtection) primaryGreen else Color.Gray,
                        modifier = Modifier.size(75.dp)
                    )
                    // White fill for shield interior
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(70.dp)
                    )
                    // Lock Icon inside (Outline style, 65% of inner space)
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (effectiveProtection) primaryGreen else Color.Gray,
                        modifier = Modifier.size(45.dp).padding(top = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // HEADER
            Text(
                text = "Lock your apps",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Text(
                text = "Open an app to add it to App lock and\nkeep your data private.",
                fontSize = 14.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, start = 20.dp, end = 20.dp)
            )

            Spacer(modifier = Modifier.weight(0.5f))

            // AVAILABLE APPS SECTION
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {

                Text(
                    text = "Available apps",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = "Open an app to lock it.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // APP LIST CARD (More compact)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.5f)),
                    color = Color.White
                ) {
                    Column {
                        AppListItem(
                            icon = Icons.Default.AccountBalance,
                            title = "Bank app",
                            subtitle = if (isBankProtected) "Protected" else "Open to protect",
                            isProtected = isBankProtected,
                            onProtectClick = { onProtectClick("Bank") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                        AppListItem(
                            icon = Icons.Default.CurrencyBitcoin,
                            title = "Crypto app",
                            subtitle = if (isCryptoProtected) "Protected" else "Open to protect",
                            isProtected = isCryptoProtected,
                            onProtectClick = { onProtectClick("Crypto") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                        AppListItem(
                            icon = Icons.Default.ChatBubbleOutline,
                            title = "Messenger app",
                            subtitle = if (isMessengerProtected) "Protected" else "Open to protect",
                            isProtected = isMessengerProtected,
                            onProtectClick = { onProtectClick("Messenger") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.3f))
                        AppListItem(
                            icon = Icons.Default.MailOutline,
                            title = "Email app",
                            subtitle = if (isEmailProtected) "Protected" else "Open to protect",
                            isProtected = isEmailProtected,
                            onProtectClick = { onProtectClick("Email") }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // HOW IT WORKS SECTION (Updated to match logo10.png)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF5F5F5)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "How it works",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Text(
                            text = "Open every app, enter your password and wait 5 seconds. After waiting the app will appear green. When you exit an unsafe call those apps will close automatically.",
                            fontSize = 12.sp,
                            color = Color.Black.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 4.dp),
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppListItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isProtected: Boolean = false,
    onProtectClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .background(if (isProtected) Color(0xFF087F85).copy(alpha = 0.1f) else Color(0xFFF5F5F5), CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isProtected) Color(0xFF087F85) else Color.Gray,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = if (isProtected) Color(0xFF087F85) else Color.Gray
            )
        }
        Text(
            text = if (isProtected) "Active" else "Manually protect",
            fontSize = 11.sp,
            color = if (isProtected) Color(0xFF087F85) else Color.Black,
            fontWeight = if (isProtected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.clickable { onProtectClick() }
        )
    }
}
