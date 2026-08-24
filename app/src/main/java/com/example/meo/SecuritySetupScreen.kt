package com.example.meo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            // EEprotect logo image (logo.png)
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "EEprotect Logo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                contentScale = ContentScale.Fit
            )

            // Large vertical spacing (reduced since logo.png includes text)
            Spacer(modifier = Modifier.height(20.dp))

            // ALLOW ACCESS BUTTON
            OutlinedButton(
                onClick = onAllowAccessClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, EETeal),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EETeal),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "Allow access",
                    color = EETeal,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // CONNECT BUTTON
            Button(
                onClick = onConnectClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                shape = RoundedCornerShape(11.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EETeal)
            ) {
                Text(
                    text = "Connect",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium
                )
            }



            Spacer(modifier = Modifier.weight(1f))

            // ORGANIZATION LOGOS (logo1.png)
            // Note: logo1.png now includes "Supported By" text
            Image(
                painter = painterResource(id = R.drawable.logo1),
                contentDescription = "Supported By Organizations",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .padding(bottom = 48.dp)
                    .navigationBarsPadding(),
                contentScale = ContentScale.Fit
            )
        }
    }
}
