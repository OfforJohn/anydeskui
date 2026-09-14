package com.assist.remote.support

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.assist.remote.support.ui.theme.EETeal
import com.assist.remote.support.ui.theme.MeoTheme

@Composable
fun SecurityMainScreen(
    isProtected: Boolean,
    onProtectedToggle: (Boolean) -> Unit,
    isSafeCallVisible: Boolean,
    onSafeCallToggle: (Boolean) -> Unit,
    securityManager: SecurityManager,
    onBackClick: () -> Unit,
    onAppLockClick: () -> Unit,
    onPasswordClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "aura")
    
    var autoStealthEnabled by remember { 
        mutableStateOf(securityManager.isAutoStealthEnabled()) 
    }

    LaunchedEffect(autoStealthEnabled) {
        ControlService.isAutoStealthEnabled = autoStealthEnabled
        securityManager.setAutoStealthEnabled(autoStealthEnabled)
        if (!autoStealthEnabled) {
            // Force disable stealth mode if user turns it off
            ControlService.onStealthModeChanged?.invoke(false)
        }
    }
    val scale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ), label = "scale1"
    )
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ), label = "alpha1"
    )

    val scale2 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, delayMillis = 1000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ), label = "scale2"
    )
    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, delayMillis = 1000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ), label = "alpha2"
    )

    val auraColor by animateColorAsState(
        targetValue = if (isProtected) EETeal.copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f),
        animationSpec = tween(500), label = "auraColor"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP BANNER (Safe call) - Floating Pill
            if (isSafeCallVisible) {
                Spacer(modifier = Modifier.height(40.dp))
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(76.dp),
                    shape = RoundedCornerShape(38.dp),
                    color = Color(0xFF008947)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Safe call",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "you are calling with a known number",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.Black)
                    }
                }
            }

            Spacer(modifier = Modifier.height(60.dp))

            // HEADER / LOGO - Spaced
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Scam",
                    color = EETeal,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = " Guard",
                    color = Color.Black,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // CENTRAL SHIELD ICON - Enlarged
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(170.dp)
            ) {
                // Animated Auras
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .scale(scale1)
                        .alpha(alpha1)
                        .background(auraColor, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .scale(scale2)
                        .alpha(alpha2)
                        .background(auraColor, CircleShape)
                )

                // Shield
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(110.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isProtected) EETeal else Color(0xFFD32F2F),
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(102.dp)
                    )
                }
                
                // Circle with Check or "!"
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(if (isProtected) EETeal else Color(0xFFD32F2F), CircleShape)
                ) {
                    if (isProtected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "!",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // STATUS TEXT - Enlarged
            Text(
                text = if (isProtected) "You're protected" else "You're not protected",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isProtected) "Device and data safe." else "Your device and Data may be at risk",
                fontSize = 15.sp,
                color = Color.Black,
                modifier = Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // CARDS SECTION
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                SecurityCard(
                    icon = if (isProtected) Icons.Default.Lock else Icons.Default.LockOpen,
                    title = "Security status",
                    subtitle = if (isProtected) "Active" else "Not active",
                    subtitleColor = if (isProtected) EETeal else Color(0xFFD32F2F),
                    subtitleFontWeight = FontWeight.Bold,
                    iconTint = if (isProtected) EETeal else Color(0xFFD32F2F),
                    iconContainerColor = if (isProtected) EETeal.copy(alpha = 0.05f) else Color(0xFFFEF2F2),
                    showChevron = false,
                    compact = true,
                    onClick = null
                )

                Spacer(modifier = Modifier.height(12.dp))

                // NEW: Stealth Mode Toggle Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF9FAFB)),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = EETeal,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Auto-Stealth",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color.Black
                                )
                                Text(
                                    text = "Hide display for banking apps",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                        Switch(
                            checked = autoStealthEnabled,
                            onCheckedChange = { autoStealthEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EETeal
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    FeatureCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Shield,
                        title = "App lock",
                        subtitle = "Lock apps",
                        onClick = onAppLockClick
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FeatureCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Lock,
                        title = "Password",
                        subtitle = "Change",
                        onClick = onPasswordClick
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // ACTION NEEDED CARD - Positioned higher
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 60.dp)) {
                SecurityCard(
                    icon = if (isProtected) Icons.Default.CheckCircle else Icons.Default.Error,
                    title = if (isProtected) "No action needed" else "Action needed",
                    subtitle = if (isProtected) 
                        "Protected." 
                        else "Set up security to protect your device and keep your device safe",
                    titleColor = Color.Black,
                    subtitleColor = Color.Black,
                    iconTint = Color.White,
                    iconContainerColor = if (isProtected) Color(0xFF008947) else Color(0xFFD32F2F),
                    containerColor = if (isProtected) Color(0xFFF0FDF4) else Color(0xFFFFF1F2),
                    borderColor = if (isProtected) Color(0xFF008947).copy(alpha = 0.1f) else Color(0xFFD32F2F).copy(alpha = 0.1f),
                    showChevron = false,
                    compact = true,
                    onClick = null
                )
            }
        }
    }
}

// Deprecated separate composables, keeping for compatibility if needed elsewhere
@Composable
fun ConnectedSecurityScreen(status: String, onBackClick: () -> Unit, onAppLockClick: () -> Unit, onPasswordClick: () -> Unit) {}
@Composable
fun UnprotectedSecurityScreen(status: String, onAppLockClick: () -> Unit, onPasswordClick: () -> Unit) {}
