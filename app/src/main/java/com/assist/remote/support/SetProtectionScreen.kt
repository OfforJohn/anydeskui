package com.assist.remote.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetProtectionScreen(
    appIcon: ImageVector,
    onBackClick: () -> Unit,
    onSave: (type: String, value: String) -> Unit
) {
    var protectionType by remember { mutableStateOf("PIN") }
    var pinCount by remember { mutableIntStateOf(4) }
    
    // PIN states
    var pinValue by remember { mutableStateOf("") }
    var confirmPinValue by remember { mutableStateOf("") }
    
    // Password states
    var passwordValue by remember { mutableStateOf("") }
    var confirmPasswordValue by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val primaryGreen = Color(0xFF087F85)

    Surface(
        modifier = Modifier.fillMaxSize().imePadding(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // TOP BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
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
                    text = "Set protection",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f).padding(end = 48.dp),
                    textAlign = TextAlign.Center
                )
            }

            // SCROLLABLE CONTENT
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ICON SECTION
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(100.dp)
                        .background(primaryGreen.copy(alpha = 0.1f), CircleShape)
                        .border(1.dp, primaryGreen.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = appIcon,
                        contentDescription = null,
                        tint = primaryGreen,
                        modifier = Modifier.size(50.dp)
                    )
                    // Small lock overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = 8.dp, end = 8.dp)
                            .size(24.dp)
                            .background(primaryGreen, CircleShape)
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Protect app",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "EEprotect did not recognize your password or PIN. Enter the password or PIN you use for this app manually.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color.Red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                // PROTECTION TYPE SELECTOR
                Text(
                    text = "Choose protection type",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TypeSelectorButton(
                        modifier = Modifier.weight(1f),
                        text = "PIN",
                        icon = Icons.Default.Lock,
                        isSelected = protectionType == "PIN",
                        onClick = { 
                            protectionType = "PIN"
                            pinValue = ""
                            confirmPinValue = ""
                            errorMessage = null
                        },
                        selectedColor = primaryGreen
                    )
                    TypeSelectorButton(
                        modifier = Modifier.weight(1f),
                        text = "Password",
                        icon = Icons.Default.Lock,
                        isSelected = protectionType == "Password",
                        onClick = { 
                            protectionType = "Password"
                            passwordValue = ""
                            confirmPasswordValue = ""
                            errorMessage = null
                        },
                        selectedColor = primaryGreen
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (protectionType == "PIN") {
                    // PIN SECTION
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Create PIN",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "4 digits", 
                                fontSize = 12.sp, 
                                color = if(pinCount == 4) primaryGreen else Color.Gray, 
                                modifier = Modifier.clickable { 
                                    pinCount = 4
                                    pinValue = ""
                                    confirmPinValue = ""
                                    errorMessage = null
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "5 digits", 
                                fontSize = 12.sp, 
                                color = if(pinCount == 5) primaryGreen else Color.Gray, 
                                modifier = Modifier.clickable { 
                                    pinCount = 5
                                    pinValue = ""
                                    confirmPinValue = ""
                                    errorMessage = null
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "6 digits", 
                                fontSize = 12.sp, 
                                color = if(pinCount == 6) primaryGreen else Color.Gray, 
                                modifier = Modifier.clickable { 
                                    pinCount = 6
                                    pinValue = ""
                                    confirmPinValue = ""
                                    errorMessage = null
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PinInputRow(
                        count = pinCount, 
                        value = pinValue, 
                        onValueChange = { 
                            pinValue = it
                            errorMessage = null
                        },
                        primaryColor = primaryGreen
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Confirm PIN",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    PinInputRow(
                        count = pinCount, 
                        value = confirmPinValue, 
                        onValueChange = { 
                            confirmPinValue = it
                            errorMessage = null
                        },
                        primaryColor = primaryGreen
                    )

                } else {
                    // PASSWORD SECTION
                    Text(
                        text = "Create password",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PasswordTextField(
                        value = passwordValue,
                        onValueChange = { 
                            passwordValue = it
                            errorMessage = null
                        },
                        placeholder = "Enter your password",
                        visible = passwordVisible,
                        onVisibilityChange = { passwordVisible = !passwordVisible }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Confirm password",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PasswordTextField(
                        value = confirmPasswordValue,
                        onValueChange = { 
                            confirmPasswordValue = it
                            errorMessage = null
                        },
                        placeholder = "Confirm your password",
                        visible = confirmPasswordVisible,
                        onVisibilityChange = { confirmPasswordVisible = !confirmPasswordVisible }
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }

            // FIXED SAVE BUTTON
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Button(
                    onClick = {
                        if (protectionType == "PIN") {
                            if (pinValue.length < pinCount) {
                                errorMessage = "Please enter $pinCount digits"
                            } else if (pinValue != confirmPinValue) {
                                errorMessage = "PINs do not match"
                            } else {
                                onSave(protectionType, pinValue)
                            }
                        } else {
                            if (passwordValue.isEmpty()) {
                                errorMessage = "Please enter a password"
                            } else if (passwordValue != confirmPasswordValue) {
                                errorMessage = "Passwords do not match"
                            } else {
                                onSave(protectionType, passwordValue)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryGreen)
                ) {
                    Text("Save protection", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TypeSelectorButton(
    modifier: Modifier = Modifier,
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    selectedColor: Color
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) selectedColor else Color.LightGray.copy(alpha = 0.5f)
        ),
        color = Color.White
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) selectedColor else Color.Gray,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = if (isSelected) selectedColor else Color.Gray,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun PinInputRow(count: Int, value: String, onValueChange: (String) -> Unit, primaryColor: Color = Color(0xFF087F85)) {
    val focusRequester = remember { FocusRequester() }
    
    // We use a Box to stack the dots and the hidden input
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable { focusRequester.requestFocus() }
    ) {
        // The visible dots
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0 until count) {
                val char = value.getOrNull(i)?.toString() ?: ""
                val isActive = char.isNotEmpty()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(
                            width = if (isActive) 2.dp else 1.dp,
                            color = if (isActive) primaryColor else Color.LightGray.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Text(
                            text = char,
                            color = primaryColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Box(modifier = Modifier.size(4.dp).background(Color.LightGray, CircleShape))
                    }
                }
            }
        }
        
        // Use BasicTextField but keep it extremely minimal
        BasicTextField(
            value = value,
            onValueChange = { 
                if (it.length <= count && it.all { char -> char.isDigit() }) {
                    onValueChange(it)
                }
            },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            cursorBrush = SolidColor(Color.Transparent)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    visible: Boolean,
    onVisibilityChange: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = Color.Gray, fontSize = 14.sp) },
        shape = RoundedCornerShape(12.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onVisibilityChange) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = Color.Gray
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF087F85),
            unfocusedBorderColor = Color.LightGray.copy(alpha = 0.5f),
            cursorColor = Color(0xFF087F85),
            focusedTextColor = Color(0xFF087F85),
            unfocusedTextColor = Color(0xFF087F85)
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
    )
}
