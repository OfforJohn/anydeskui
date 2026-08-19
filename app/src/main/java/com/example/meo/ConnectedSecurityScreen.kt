package com.example.meo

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meo.ui.theme.EETeal

@Composable
fun ConnectedSecurityScreen(
    status: String,
    onBackClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP BANNER (Safe call - Green for protected) - NO TOP PADDING to cover status bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp), // Increased height to cover status bar fully
                shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp), // Rounded bottom as in design
                color = Color(0xFF008947)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Back button overlay
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp, top = 24.dp)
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
                            .padding(horizontal = 16.dp)
                            .padding(top = 24.dp), // Adjust for status bar area
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Safe call",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "You're on a call with a safe caller",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // LOGO TEXT
            Text(
                text = "EEprotect",
                color = EETeal,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            // CENTRAL SHIELD ICON (logo12 style: Teal outline shield with solid teal circle + white check)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(180.dp)
                    .background(EETeal.copy(alpha = 0.05f), CircleShape)
            ) {
                // Large Teal Shield Outline
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = EETeal,
                    modifier = Modifier.size(120.dp)
                )
                
                // Solid teal circle with checkmark in center
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .background(EETeal, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // STATUS TEXT
            Text(
                text = "You're protected",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Text(
                text = "Your device and data are safe.",
                fontSize = 16.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // CARDS
            SecurityCard(
                icon = Icons.Default.Lock,
                title = "Security status",
                subtitle = "Protected",
                subtitleColor = EETeal,
                iconContainerColor = EETeal.copy(alpha = 0.05f)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                SecurityCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Shield,
                    title = "App lock",
                    subtitle = "Protect your apps",
                    iconContainerColor = EETeal.copy(alpha = 0.05f)
                )
                Spacer(modifier = Modifier.width(16.dp))
                SecurityCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Lock,
                    title = "Password",
                    subtitle = "Manage your password",
                    iconContainerColor = EETeal.copy(alpha = 0.05f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SecurityCard(
                icon = Icons.Default.CheckCircle,
                title = "Everything looks good",
                subtitle = "All security features are active and your device is protected.",
                subtitleColor = Color.Gray,
                iconContainerColor = EETeal.copy(alpha = 0.05f)
            )

            Spacer(modifier = Modifier.weight(1f))

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun UnprotectedSecurityScreen(
    status: String,
    onAppLockClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP BANNER (Safe call) - NO TOP PADDING to cover status bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp), // Increased height to cover status bar fully
                shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp), // Rounded bottom as in design
                color = Color(0xFF008947)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(top = 24.dp), // Adjust for status bar area
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "Safe call",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "You're on a call with a safe caller",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // LOGO TEXT
            Text(
                text = "EEprotect",
                color = EETeal,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(40.dp))

            // CENTRAL SHIELD ICON (logo13 style)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(200.dp)
                    .background(Color(0xFFFFEBEE).copy(alpha = 0.3f), CircleShape)
            ) {
                // Outer subtle glow
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .background(Color(0xFFFFEBEE).copy(alpha = 0.5f), CircleShape)
                )

                // Large Red Shield Outline
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = Color(0xFFD32F2F),
                    modifier = Modifier.size(120.dp)
                )
                
                // Solid red circle with "!" in center
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFFD32F2F), CircleShape)
                ) {
                    Text(
                        text = "!",
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // STATUS TEXT
            Text(
                text = "You're not protected",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Text(
                text = "Your device and data may be at risk.",
                fontSize = 15.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // CARDS
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                SecurityCard(
                    icon = Icons.Default.LockOpen,
                    title = "Security status",
                    subtitle = "Not active",
                    subtitleColor = Color(0xFFD32F2F),
                    iconContainerColor = Color(0xFFFEF2F2)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    SecurityCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Shield,
                        title = "App lock",
                        subtitle = "Protect your apps",
                        onClick = onAppLockClick
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    SecurityCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Lock,
                        title = "Password",
                        subtitle = "Set up your password"
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                SecurityCard(
                    icon = Icons.Default.Error,
                    title = "Action needed",
                    subtitle = "Set up security to protect your device and keep your data safe.",
                    subtitleColor = Color.Gray,
                    iconContainerColor = Color(0xFFFEF2F2)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
