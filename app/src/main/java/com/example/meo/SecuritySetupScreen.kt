package com.example.meo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meo.ui.theme.EEDark
import com.example.meo.ui.theme.EEGray
import com.example.meo.ui.theme.EELightGray
import com.example.meo.ui.theme.EETeal

@Composable
fun SecuritySetupScreen(
    onPinClick: () -> Unit,
    onPatternClick: () -> Unit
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
            Spacer(modifier = Modifier.height(48.dp))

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

            Spacer(modifier = Modifier.height(40.dp))

            // MAIN HEADING
            Text(
                text = "Protect what matters.",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = EEDark,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // DESCRIPTION
            Text(
                text = "Set up a password to keep your\ndata safe and private.",
                fontSize = 16.sp,
                color = EEGray,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(48.dp))

            // SECTION LABEL
            Text(
                text = "Choose your password type",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = EEDark,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // PASSWORD TYPE CARDS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PasswordTypeCard(
                    modifier = Modifier.weight(1f),
                    title = "PIN",
                    description = "Use a 4-6 digit PIN\nto continue",
                    iconContent = { PinIcon() },
                    onClick = onPinClick
                )
                PasswordTypeCard(
                    modifier = Modifier.weight(1f),
                    title = "PATTERN",
                    description = "Draw a pattern to\nunlock",
                    iconContent = { PatternIcon() },
                    onClick = onPatternClick
                )
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(48.dp))

            // BOTTOM SECTION
            Text(
                text = "Supported by",
                fontSize = 14.sp,
                color = EEGray.copy(alpha = 0.6f),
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
fun PasswordTypeCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    iconContent: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .aspectRatio(0.85f)
            .border(1.dp, EELightGray, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            iconContent()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = EEDark
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                fontSize = 11.sp,
                color = EEGray,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
fun PinIcon() {
    Canvas(modifier = Modifier.size(40.dp)) {
        val radius = 3.dp.toPx()
        val spacing = 12.dp.toPx()
        for (i in 0..2) {
            for (j in 0..2) {
                drawCircle(
                    color = EETeal,
                    radius = radius,
                    center = Offset(
                        x = center.x - spacing + (j * spacing),
                        y = center.y - spacing + (i * spacing)
                    ),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun PatternIcon() {
    Canvas(modifier = Modifier.size(40.dp)) {
        val radius = 3.dp.toPx()
        val spacing = 12.dp.toPx()
        val points = mutableListOf<Offset>()
        
        for (i in 0..2) {
            for (j in 0..2) {
                val p = Offset(
                    x = center.x - spacing + (j * spacing),
                    y = center.y - spacing + (i * spacing)
                )
                points.add(p)
                drawCircle(
                    color = EETeal,
                    radius = radius,
                    center = p,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
        
        // Draw pattern lines
        drawLine(
            color = EETeal,
            start = points[0],
            end = points[1],
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = EETeal,
            start = points[1],
            end = points[4],
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = EETeal,
            start = points[4],
            end = points[7],
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = EETeal,
            start = points[4],
            end = points[5],
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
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
