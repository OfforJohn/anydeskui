package com.example.meo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meo.ui.theme.EEDark
import com.example.meo.ui.theme.EEGray
import com.example.meo.ui.theme.EETeal

@Composable
fun SecuritySetupScreen(
    onConnectClick: () -> Unit,
    onAllowAccessClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            // TOP LOGO
            EELogo()

            Spacer(modifier = Modifier.height(16.dp))

            // TITLE: EEprotect
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(color = EETeal, fontWeight = FontWeight.Bold)) {
                        append("EE")
                    }
                    withStyle(style = SpanStyle(color = EEDark, fontWeight = FontWeight.Bold)) {
                        append("protect")
                    }
                },
                fontSize = 32.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(80.dp))

            // CONNECT BUTTON
            Button(
                onClick = onConnectClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EETeal)
            ) {
                Text(
                    text = "Connect",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ALLOW ACCESS BUTTON
            OutlinedButton(
                onClick = onAllowAccessClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(12.dp),
                border = ButtonDefaults.outlinedButtonBorder.copy(width = 1.dp, brush = androidx.compose.ui.graphics.SolidColor(EETeal))
            ) {
                Text(
                    text = "Allow access",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = EETeal
                )
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(48.dp))

            // BOTTOM SECTION
            Text(
                text = "Supported By",
                fontSize = 20.sp,
                color = EEGray,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Placeholder for Organization Logos
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoPlaceholder("Report\nFraud")
                LogoPlaceholder("TAKE\nFIVE")
                LogoPlaceholder("SFO")
                LogoPlaceholder("GOV.UK")
            }
        }
    }
}

@Composable
fun EELogo() {
    Box(
        modifier = Modifier.size(100.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .clip(CircleShape)
                    .background(EETeal),
                contentAlignment = Alignment.Center
            ) {
                Text("E", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height((-5).dp))
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .clip(CircleShape)
                    .background(EETeal),
                contentAlignment = Alignment.Center
            ) {
                Text("E", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 5.dp, y = (-5).dp)
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .padding(2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = EETeal,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun LogoPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .width(60.dp)
            .height(30.dp)
            .border(0.5.dp, Color.LightGray),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold
        )
    }
}
