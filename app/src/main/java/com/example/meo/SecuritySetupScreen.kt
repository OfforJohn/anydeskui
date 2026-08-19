package com.example.meo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
fun SecuritySetupScreen(
    onConnectClick: () -> Unit,
    onAllowAccessClick: () -> Unit,
    onResetClick: () -> Unit = {}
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

            // RESET BUTTON
            TextButton(
                onClick = onResetClick,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Reset PIN/Pattern/Password",
                    color = Color.Gray,
                    fontSize = 14.sp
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
                    .height(100.dp),
                contentScale = ContentScale.FillWidth
            )
        }
    }
}
