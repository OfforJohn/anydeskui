package com.example.meo

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meo.ui.theme.EETeal

@Composable
fun LockScreen(
    securityManager: SecurityManager,
    title: String = "Welcome back",
    subtitle: String? = null,
    onUnlock: () -> Unit
) {
    val securityType = securityManager.getSecurityType()
    var pinEntry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    
    // Determine maxDigits from saved PIN length
    val savedPin = securityManager.getSavedPin()
    val maxDigits = savedPin?.length ?: 4

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "EEprotect Logo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(40.dp))

            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Text(
                text = subtitle ?: (if (securityType == "PIN") "Enter your $maxDigits-digit PIN to continue" else "Draw your pattern to continue"),
                fontSize = 15.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            if (securityType == "PIN") {
                PinIndicator(pinLength = pinEntry.length, maxDigits = maxDigits)
                
                if (error != null) {
                    Text(
                        text = error!!,
                        color = Color.Red,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                PinKeypadView(
                    onNumberClick = { number ->
                        if (pinEntry.length < maxDigits) {
                            pinEntry += number
                            error = null
                            if (pinEntry.length == maxDigits) {
                                if (securityManager.verifyPin(pinEntry)) {
                                    onUnlock()
                                } else {
                                    error = "Invalid PIN"
                                    pinEntry = ""
                                }
                            }
                        }
                    },
                    onDeleteClick = {
                        if (pinEntry.isNotEmpty()) pinEntry = pinEntry.dropLast(1)
                    }
                )
            } else {
                PatternLockView(
                    modifier = Modifier
                        .size(300.dp)
                        .background(Color(0xFFF7F9FA), RoundedCornerShape(16.dp)),
                    onPatternComplete = { pattern ->
                        if (securityManager.verifyPattern(pattern)) {
                            onUnlock()
                        } else {
                            error = "Invalid pattern. Try again."
                        }
                    }
                )

                if (error != null) {
                    Text(
                        text = error!!,
                        color = Color.Red,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
                
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
