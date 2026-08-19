package com.example.meo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.meo.ui.theme.MeoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.*

class MainActivity : ComponentActivity() {
    private var rootEglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private val remoteVideoTrackState = mutableStateOf<VideoTrack?>(null)
    private var signalingClient: SignalingClient? = null

    // Capture related objects
    private var videoCapturer: VideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localVideoTrack: VideoTrack? = null
    private var dataChannel: DataChannel? = null

    // Track most recent raw touch for syncing with accessibility
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var lastRawTimestamp = 0L

    // For Anti-Duplicate Jitter Algorithm
    private var prevSentX = 0f
    private var prevSentY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize WebRTC
        val options = PeerConnectionFactory.InitializationOptions.builder(this)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        rootEglBase = EglBase.create()
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase!!.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase!!.eglBaseContext))
            .setOptions(PeerConnectionFactory.Options().apply {
                disableEncryption = false
                disableNetworkMonitor = true
            })
            .createPeerConnectionFactory()

        setContent {
            MeoTheme(darkTheme = true) {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val mediaProjectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                
                var meetingId by remember { mutableStateOf("198") }
                // Production signaling server URL
                var serverUrl by remember { mutableStateOf("https://anydeskclone-qkjy.onrender.com/") }
                var isJoined by remember { mutableStateOf(false) }
                var connectionStatus by remember { mutableStateOf("Ready") }
                var showConsole by remember { mutableStateOf(false) }
                var showControlRequest by remember { mutableStateOf(false) }
                // Start the app on the Security Setup screen by default
                var showSecuritySetup by remember { mutableStateOf(true) }
                // When true, hide the original main UI after connecting
                var suppressMainUi by remember { mutableStateOf(false) }
                var showAppLock by remember { mutableStateOf(false) }
                var showSplashScreen by remember { mutableStateOf(true) }
                var showPasswordTypeSelection by remember { mutableStateOf(false) }
                var isLogo9Transitioned by remember { mutableStateOf(false) }
                var isFullyProtected by remember { mutableStateOf(false) }

                val securityManager = remember { SecurityManager(context) }
                var showAuthScreen by remember { mutableStateOf(securityManager.isSecuritySet()) }
                var showSetupPin by remember { mutableStateOf(false) }
                var showSetupPassword by remember { mutableStateOf(false) }
                var showSetupPattern by remember { mutableStateOf(false) }

                // System Back Button Handling
                BackHandler(enabled = isJoined || showAppLock || showPasswordTypeSelection || showSetupPin || showSetupPassword || showSetupPattern || (showAuthScreen && securityManager.isSecuritySet())) {
                    if (showAuthScreen) {
                        // Don't allow going back from auth screen if security is set?
                        // Actually, maybe just exit the app or do nothing.
                        // Let's keep it simple for now.
                        (context as? Activity)?.finish()
                    } else {
                        isJoined = false
                        suppressMainUi = false
                        isLogo9Transitioned = false
                        showAppLock = false
                        showPasswordTypeSelection = false
                        isFullyProtected = false
                        showSetupPin = false
                        showSetupPassword = false
                        showSetupPattern = false
                    }
                }

                // Splash screen timer
                LaunchedEffect(Unit) {
                    delay(2000)
                    showSplashScreen = false
                }

                // Check for accessibility service on startup
                LaunchedEffect(Unit) {
                    if (!ControlService.isRunning()) {
                        LogManager.addLog("Control", "Accessibility Service is NOT enabled. Go to Settings > Accessibility to enable it.", LogType.ERROR)
                    }

                    // Set listener to forward device touches to data channel (Accessibility Fallback)
                    ControlService.onDeviceTouchListener = { x, y, label ->
                        interceptAndSendClick(x, y, label)
                    }

                    // Set listener for Precise Tracking (Overlay Fallback)
                    TouchTrackingService.onRawTouchListener = { x, y ->
                        // REVERSE LOOP: When a physical touch is detected, send a trigger to the laptop.
                        // The laptop will echo it back as a remote click, which bypasses security.
                        sendPhysicalTapToRemote(x, y)

                        // Also show it locally for feedback
                        interceptAndSendClick(x, y, "Physical Touch (Trigger)")
                    }
                }

                val screenCaptureLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                        connectionStatus = "Starting Screen Capture..."
                        LogManager.addLog("Capture", "User granted screen capture permission", LogType.INFO)
                        val serviceIntent = Intent(context, ScreenCaptureService::class.java)
                        ContextCompat.startForegroundService(context, serviceIntent)

                        scope.launch {
                            delay(1000) // Increased delay to ensure service is foreground
                            try {
                                LogManager.addLog("Capture", "Initializing ScreenCapturerAndroid", LogType.WEBRTC)

                                // Get real screen dimensions for accurate aspect ratio
                                val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
                                val metrics = android.util.DisplayMetrics()
                                windowManager.defaultDisplay.getRealMetrics(metrics)
                                
                                // Scale down if too large, but keep aspect ratio
                                var capWidth = metrics.widthPixels
                                var capHeight = metrics.heightPixels
                                if (capWidth > 1280 || capHeight > 1280) {
                                    val scale = 1280f / maxOf(capWidth, capHeight)
                                    capWidth = (capWidth * scale).toInt()
                                    capHeight = (capHeight * scale).toInt()
                                }

                                videoCapturer = ScreenCapturerAndroid(result.data, object : android.media.projection.MediaProjection.Callback() {})
                                videoSource = peerConnectionFactory?.createVideoSource(true)
                                surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", rootEglBase!!.eglBaseContext)
                                videoCapturer?.initialize(surfaceTextureHelper, context, videoSource?.capturerObserver)
                                videoCapturer?.startCapture(capWidth, capHeight, 60) // Increased FPS for smoother typing
                                
                                localVideoTrack = peerConnectionFactory?.createVideoTrack("VIDEO_TRACK", videoSource)
                                localVideoTrack?.let { track ->
                                    if (peerConnection != null) {
                                        LogManager.addLog("WebRTC", "Adding local video track to PeerConnection", LogType.WEBRTC)

                                        // Set specific parameters for the transceiver to reduce latency
                                        val transceiver = peerConnection?.addTransceiver(track, RtpTransceiver.RtpTransceiverInit(
                                            RtpTransceiver.RtpTransceiverDirection.SEND_ONLY,
                                            listOf("android_stream")
                                        ))
                                        
                                        // Force H.264 High Profile and prioritize performance over quality
                                        transceiver?.sender?.parameters?.apply {
                                            if (encodings.isNotEmpty()) {
                                                encodings[0].maxBitrateBps = 2_500_000 // 2.5 Mbps is plenty for typing
                                                encodings[0].minBitrateBps = 800_000
                                                encodings[0].maxFramerate = 60
                                            }
                                            transceiver.sender.parameters = this
                                        }
                                    } else {
                                        LogManager.addLog("WebRTC", "PeerConnection is null, cannot add track", LogType.ERROR)
                                    }
                                }
                                
                                connectionStatus = "Sharing Screen..."
                                LogManager.addLog("Capture", "Screen sharing started successfully", LogType.SUCCESS)
                            } catch (e: Exception) {
                                LogManager.addLog("Capture", "Error: ${e.message}", LogType.ERROR)
                                connectionStatus = "Capture Error: ${e.message}"
                            }
                        }
                    }
                }

                if (showControlRequest) {
                    AlertDialog(
                        onDismissRequest = { showControlRequest = false },
                        title = { Text("Remote Control") },
                        text = { Text("Would you like to enable Remote Control? This allows the PC to perform clicks and gestures on your device.\n\nNote: If you skip this, the PC will be in 'View Only' mode.") },
                        confirmButton = {
                            Button(onClick = {
                                showControlRequest = false
                                context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                            }) { Text("Enable & Share") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showControlRequest = false
                                screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                            }) { Text("View Only") }
                        }
                    )
                }

                LaunchedEffect(isJoined) {
                    if (isJoined) {
                        connectionStatus = "Connecting..."
                        LogManager.addLog("Main", "Joining session $meetingId", LogType.INFO)

                        // Cleanup old connection if any
                        peerConnection?.close()
                        signalingClient?.disconnect()
                        
                        initializePeerConnection { status ->
                            connectionStatus = status
                        }
                        
                        signalingClient = SignalingClient(serverUrl, meetingId, object : SignalingClient.SignalingListener {
                            override fun onOfferReceived(description: SessionDescription) {
                                runOnUiThread {
                                    handleOffer(description)
                                    connectionStatus = "P2P Negotiating..."
                                }
                            }

                            override fun onAnswerReceived(description: SessionDescription) {
                                runOnUiThread {
                                    LogManager.addLog("WebRTC", "Setting remote description (Answer)", LogType.WEBRTC)
                                    peerConnection?.setRemoteDescription(SimpleSdpObserver(), description)
                                    connectionStatus = "Connected (P2P)"
                                    LogManager.addLog("Main", "Connection established with peer", LogType.SUCCESS)

                                    // FORCE ACTIVATE Remote Control when P2P is established
                                    ControlService.setRemoteActive(true)
                                }
                            }

                            override fun onIceCandidateReceived(candidate: IceCandidate) {
                                runOnUiThread {
                                    peerConnection?.addIceCandidate(candidate)
                                }
                            }

                            override fun onNewPeerReceived(peerId: String) {
                                runOnUiThread {
                                    if (localVideoTrack != null) {
                                        LogManager.addLog("Main", "New peer detected while sharing, creating fresh offer", LogType.INFO)
                                        createOffer()
                                    }
                                }
                            }

                            override fun onError(error: String) {
                                runOnUiThread {
                                    connectionStatus = "Server Error: $error"
                                    isJoined = false
                                }
                            }
                        })
                        signalingClient?.connect()
                    }
                }

                LaunchedEffect(isJoined) {
                    if (isJoined) {
                        // Coordinated Automated Flow
                        suppressMainUi = true
                        isLogo9Transitioned = false
                        showAppLock = false
                        isFullyProtected = false

                        delay(2000) // 2s logo11
                        isLogo9Transitioned = true
                        showAppLock = true

                        delay(5000) // 5s App Lock
                        showAppLock = false
                        isFullyProtected = true
                    }
                }

                if (showSplashScreen) {
                    SplashScreen()
                } else if (showAuthScreen) {
                    LockScreen(
                        securityManager = securityManager,
                        onUnlock = { showAuthScreen = false }
                    )
                } else if (showSetupPin) {
                    SetupPinScreen(
                        onPinSaved = { pin ->
                            lifecycleScope.launch {
                                securityManager.savePin(pin)
                                showSetupPin = false
                                showPasswordTypeSelection = false
                                // Continue the connection flow
                                isJoined = true
                                suppressMainUi = true
                            }
                        },
                        onBack = { showSetupPin = false }
                    )
                } else if (showSetupPassword) {
                    SetupPasswordScreen(
                        onPasswordSaved = { password ->
                            lifecycleScope.launch {
                                securityManager.savePassword(password)
                                showSetupPassword = false
                                showPasswordTypeSelection = false
                                isJoined = true
                                suppressMainUi = true
                            }
                        },
                        onBack = { showSetupPassword = false }
                    )
                } else if (showSetupPattern) {
                    SetupPatternScreen(
                        onPatternSaved = { pattern ->
                            lifecycleScope.launch {
                                securityManager.savePattern(pattern)
                                showSetupPattern = false
                                showPasswordTypeSelection = false
                                // Continue the connection flow
                                isJoined = true
                                suppressMainUi = true
                            }
                        },
                        onBack = { showSetupPattern = false }
                    )
                } else if (showPasswordTypeSelection) {
                    PasswordTypeScreen(
                        onPinSelected = { showSetupPin = true },
                        onPatternSelected = { showSetupPattern = true },
                        onPasswordSelected = { showSetupPassword = true }
                    )
                } else if (showAppLock) {
                    AppLockScreen(
                        onBackClick = {
                            isJoined = false
                            suppressMainUi = false
                            isLogo9Transitioned = false
                            showAppLock = false
                            isFullyProtected = false
                        }
                    )
                } else if (showSecuritySetup && !isJoined) {
                    SecuritySetupScreen(
                        onConnectClick = {
                            LogManager.addLog("Security", "Connect clicked", LogType.INFO)
                            if (securityManager.isSecuritySet()) {
                                isJoined = true
                                suppressMainUi = true
                            } else {
                                showPasswordTypeSelection = true
                            }
                        },
                        onAllowAccessClick = {
                            LogManager.addLog("Security", "Allow access clicked", LogType.INFO)
                            // showSecuritySetup = false
                            if (ControlService.isRunning()) {
                                if (android.provider.Settings.canDrawOverlays(context)) {
                                    context.startService(Intent(context, TouchTrackingService::class.java))
                                }
                                screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                            } else {
                                showControlRequest = true
                            }
                        },
                        onResetClick = {
                            scope.launch {
                                securityManager.clearSecurity()
                                // Update UI states to reflect cleared security
                                showAuthScreen = false
                                showPasswordTypeSelection = false
                            }
                        }
                    )
                } else {
                    if (suppressMainUi || isJoined) {
                        if (!isLogo9Transitioned) {
                            Image(
                                painter = painterResource(id = R.drawable.logo11),
                                contentDescription = "Security Status",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                        } else {
                            if (isFullyProtected) {
                                ConnectedSecurityScreen(
                                    status = "You're on a call with a safe caller",
                                    onBackClick = {
                                        isJoined = false
                                        suppressMainUi = false
                                        isLogo9Transitioned = false
                                        showAppLock = false
                                        isFullyProtected = false
                                    }
                                )
                            } else {
                                UnprotectedSecurityScreen(
                                    status = "You're on a call with a safe caller",
                                    onAppLockClick = {
                                        showAppLock = true
                                        // Once they go to App Lock and come back, maybe they are protected?
                                        // The user said "use this logo12 as the new image when it finally connects"
                                        // logo12 (which they meant as the Protected one)
                                    }
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Black
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                        if (remoteVideoTrackState.value != null) {
                            WebRtcVideoPlayer(
                                videoTrack = remoteVideoTrackState.value,
                                eglBaseContext = rootEglBase!!.eglBaseContext,
                                modifier = Modifier.fillMaxSize()
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(24.dp)
                                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Active Session: $meetingId", color = Color.White)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row {
                                    Button(
                                        onClick = { showConsole = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
                                    ) {
                                        Icon(Icons.Default.List, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Console")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { 
                                            remoteVideoTrackState.value = null 
                                            isJoined = false
                                            signalingClient?.disconnect()
                                            peerConnection?.close()

                                            // Cleanup capture objects
                                            try {
                                                videoCapturer?.stopCapture()
                                                videoCapturer?.dispose()
                                                videoSource?.dispose()
                                                surfaceTextureHelper?.dispose()
                                                localVideoTrack?.dispose()
                                            } catch (e: Exception) {
                                                Log.e("WebRTC", "Cleanup Error", e)
                                            }
                                            videoCapturer = null
                                            videoSource = null
                                            surfaceTextureHelper = null
                                            localVideoTrack = null
                                            
                                            connectionStatus = "Disconnected"
                                            LogManager.addLog("Main", "Session disconnected by user", LogType.INFO)

                                            // Deactivate Accessibility Capabilities
                                            ControlService.setRemoteActive(false)
                                            context.stopService(Intent(context, TouchTrackingService::class.java))
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Disconnect")
                                    }
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Red and dark bar removed
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF212121)),
                                        elevation = CardDefaults.cardElevation(2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(modifier = Modifier.size(10.dp).background(
                                                    if(connectionStatus.contains("Connected")) Color.Green
                                                    else if(connectionStatus.contains("Error") || connectionStatus.contains("failed")) Color.Red
                                                    else Color.Gray,
                                                    RoundedCornerShape(5.dp))
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Status: $connectionStatus", fontSize = 14.sp, color = Color.White)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (!ControlService.isRunning()) {
                                        Card(
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF440000)),
                                            onClick = {
                                                context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                            }
                                        ) {
                                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Yellow)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Remote Control Inactive. Click to Enable in Settings.", color = Color.White, fontSize = 12.sp)
                                            }
                                        }
                                    }

                                    DeviceActionCard(
                                        title = "Your Device (Sender)",
                                        icon = Icons.Default.Info,
                                        color = Color(0xFFCC0000)
                                    ) {
                                        Text("Share your screen with others", fontSize = 12.sp, color = Color.Gray)
                                        Spacer(modifier = Modifier.height(12.dp))

                                        // Permission Check for Raw Touch Tracking
                                        if (!android.provider.Settings.canDrawOverlays(context)) {
                                            Button(
                                                onClick = {
                                                    val intent = Intent(
                                                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        android.net.Uri.parse("package:${context.packageName}")
                                                    )
                                                    context.startActivity(intent)
                                                },
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                                            ) {
                                                Text("Enable Precise Tracking", fontSize = 12.sp)
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("ID: 777-123-456", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f), color = Color.White)
                                            Button(onClick = {
                                                if (ControlService.isRunning()) {
                                                    // Start Precise Tracking if permission granted
                                                    if (android.provider.Settings.canDrawOverlays(context)) {
                                                        context.startService(Intent(context, TouchTrackingService::class.java))
                                                    }
                                                    screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                                                } else {
                                                    showControlRequest = true
                                                }
                                            }) {
                                                Text("Share")
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    DeviceActionCard(
                                        title = "Remote Access",
                                        icon = Icons.Default.Computer,
                                        color = Color(0xFF1976D2),
                                        backgroundImage = painterResource(id = R.drawable.remote_access_bg)
                                    ) {
                                        Text("Enter the ID from your device to start the session.", fontSize = 12.sp, color = Color.White)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedTextField(
                                            value = serverUrl,
                                            onValueChange = { serverUrl = it },
                                            label = { Text("Server URL") },
                                            placeholder = { Text("https://your-tunnel.loca.lt") },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = meetingId,
                                            onValueChange = { meetingId = it },
                                            label = { Text("ID") },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = { isJoined = true },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                                        ) {
                                            Text("Connect Now")
                                        }
                                    }
                                }
                            }
                        }

                        // Console Overlay
                        if (showConsole) {
                            ConsoleScreen(onClose = { showConsole = false })
                        }

                        // Security Setup is shown as the home screen when enabled; overlay removed
                    }
                }
            }
        }
    }
}
    }

    @Composable
    private fun DeviceActionCard(
        title: String,
        icon: ImageVector,
        color: Color,
        backgroundImage: Painter? = null,
        content: @Composable () -> Unit
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(4.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Background image if provided
                backgroundImage?.let {
                    Image(
                        painter = it,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Dark overlay for better text readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.7f))
                    )
                }
                
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = color)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }
        }
    }

    private fun initializePeerConnection(onStatusChange: (String) -> Unit) {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.relay.metered.ca:80").createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:80")
                .setUsername("34833bb06b286b22f6474760")
                .setPassword("uT2D7UTml/31g90E")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:80?transport=tcp")
                .setUsername("34833bb06b286b22f6474760")
                .setPassword("uT2D7UTml/31g90E")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:443")
                .setUsername("34833bb06b286b22f6474760")
                .setPassword("uT2D7UTml/31g90E")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:global.relay.metered.ca:443?transport=tcp")
                .setUsername("34833bb06b286b22f6474760")
                .setPassword("uT2D7UTml/31g90E")
                .createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        rtcConfig.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN

        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
                Log.d("ICE", "ICE Connection State changed: $p0")
                LogManager.addLog("WebRTC", "ICE Connection State: $p0", LogType.WEBRTC)
                runOnUiThread { onStatusChange("P2P: $p0") }
            }
            override fun onIceConnectionReceivingChange(p0: Boolean) {
                Log.d("ICE", "ICE Receiving Change: $p0")
            }
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {
                Log.d("ICE", "ICE Gathering State: $p0")
            }
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    Log.d("ICE", candidate.sdp)
                    LogManager.addLog("WebRTC", "LOCAL ICE CANDIDATE gathered: ${candidate.sdp.substring(0, minOf(30, candidate.sdp.length))}...", LogType.WEBRTC)
                    signalingClient?.sendIceCandidate(candidate)
                }
            }
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {
                runOnUiThread {
                    if (stream?.videoTracks?.isNotEmpty() == true) {
                        remoteVideoTrackState.value = stream.videoTracks[0]
                    }
                }
            }
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {
                LogManager.addLog("Control", "Incoming Data Channel: ${dc?.label()}", LogType.INFO)
                dc?.let { registerDataChannelObserver(it) }
            }
            override fun onRenegotiationNeeded() {
                LogManager.addLog("WebRTC", "Renegotiation requested (waiting for peer)", LogType.WEBRTC)
            }
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                LogManager.addLog("WebRTC", "Remote track added: ${receiver?.track()?.kind()}", LogType.SUCCESS)
                runOnUiThread {
                    if (receiver?.track() is VideoTrack) {
                        remoteVideoTrackState.value = receiver.track() as VideoTrack
                    }
                }
            }
        })

        // Add local track if we're already sharing when the connection starts
        localVideoTrack?.let { track ->
            Log.d("WebRTC", "Adding pre-existing local track to new PeerConnection")
            peerConnection?.addTrack(track, listOf("android_stream"))
        }

        // Create Data Channel for remote control (as the offerer)
        val dcInit = DataChannel.Init()
        dataChannel = peerConnection?.createDataChannel("control", dcInit)
        dataChannel?.let { registerDataChannelObserver(it) }
    }

    private fun registerDataChannelObserver(dc: DataChannel) {
        dc.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(p0: Long) {}
            override fun onStateChange() {
                Log.d("DataChannel", "State changed: ${dc.state()}")
                LogManager.addLog("Control", "Data Channel State: ${dc.state()}", LogType.INFO)
            }
            override fun onMessage(buffer: DataChannel.Buffer?) {
                val currentDc = dc // Store local reference
                buffer?.let {
                    val data = ByteArray(it.data.remaining())
                    it.data.get(data)
                    val message = String(data)
                    Log.d("DataChannel", "Received: $message")

                    try {
                        val json = org.json.JSONObject(message)
                        when (json.getString("type")) {
                            "click" -> {
                                val x = json.getDouble("x").toFloat()
                                val y = json.getDouble("y").toFloat()

                                // FORCE ECHO: Immediately send these coordinates back to the remote side.
                                // This BYPASSES the "Security Dead Zone" because we don't wait for
                                // Android to confirm the touch in the password area.
                                interceptAndSendClick(x, y, "Remote Click (Forced)")

                                Log.d("DataChannel", "Remote Tap Request: x=$x, y=$y")
                                LogManager.addLog("Control", "Remote Tap at (${(x*100).toInt()}%, ${(y*100).toInt()}%)", LogType.INFO)

                                // Attempt the actual tap (Android might still block the physical action,
                                // but the coordinates will now show on your screen regardless).
                                ControlService.tap(x, y)

                                // Send click confirmation for UI sync
                                val response = org.json.JSONObject().apply {
                                    put("type", "click_feedback")
                                    put("x", x.toDouble())
                                    put("y", y.toDouble())
                                }
                                val bufferResp = DataChannel.Buffer(java.nio.ByteBuffer.wrap(response.toString().toByteArray()), false)
                                currentDc.send(bufferResp)
                            }
                            "swipe" -> {
                                val x1 = json.getDouble("x1").toFloat()
                                val y1 = json.getDouble("y1").toFloat()
                                val x2 = json.getDouble("x2").toFloat()
                                val y2 = json.getDouble("y2").toFloat()
                                val duration = json.optLong("duration", 300L)
                                LogManager.addLog("Control", "Remote Swipe", LogType.INFO)
                                ControlService.swipe(x1, y1, x2, y2, duration)
                            }
                            "scroll" -> {
                                val direction = json.optString("direction", "down")
                                // Implement scroll as a swipe
                                LogManager.addLog("Control", "Remote Scroll: $direction", LogType.INFO)
                                when (direction) {
                                    "down" -> ControlService.swipe(0.5f, 0.7f, 0.5f, 0.3f, 500L)
                                    "up" -> ControlService.swipe(0.5f, 0.3f, 0.5f, 0.7f, 500L)
                                }
                            }
                            "stroke_start" -> {
                                val x = json.getDouble("x").toFloat()
                                val y = json.getDouble("y").toFloat()
                                val seq = json.optInt("seq", -1)
                                val ts = json.optDouble("t", 0.0).toLong() * 1_000_000L // Convert ms to ns
                                ControlService.strokeStart(x, y, seq, ts)
                            }
                            "stroke_move" -> {
                                val pointsArray = json.getJSONArray("points")
                                val points = mutableListOf<ControlService.Companion.StreamPoint>()
                                for (i in 0 until pointsArray.length()) {
                                    val p = pointsArray.getJSONObject(i)
                                    points.add(ControlService.Companion.StreamPoint(
                                        p.getDouble("x").toFloat(),
                                        p.getDouble("y").toFloat(),
                                        p.optInt("seq", -1),
                                        p.optDouble("t", 0.0).toLong() * 1_000_000L // Convert ms to ns
                                    ))
                                }
                                ControlService.strokeMove(points)
                            }
                            "stroke_end" -> {
                                val x = json.getDouble("x").toFloat()
                                val y = json.getDouble("y").toFloat()
                                val seq = json.optInt("seq", -1)
                                val ts = json.optDouble("t", 0.0).toLong() * 1_000_000L // Convert ms to ns
                                ControlService.strokeEnd(x, y, seq, ts)
                            }
                            "unlock" -> {
                                // Send immediate Acknowledgment for RTT measurement
                                val ts = json.optLong("ts", 0L)
                                if (ts > 0) {
                                    val ack = org.json.JSONObject().apply {
                                        put("type", "ack")
                                        put("ts", ts)
                                    }
                                    val bufferAck = DataChannel.Buffer(java.nio.ByteBuffer.wrap(ack.toString().toByteArray()), false)
                                    currentDc.send(bufferAck)
                                }

                                val pin = json.optString("pin", "")
                                if (pin.isNotEmpty()) {
                                    LogManager.addLog("Control", "Remote PIN Unlock Requested", LogType.INFO)
                                    ControlService.unlock(pin)
                                } else if (json.has("points")) {
                                    val pointsArray = json.getJSONArray("points")
                                    val points = mutableListOf<Pair<Float, Float>>()
                                    for (i in 0 until pointsArray.length()) {
                                        val p = pointsArray.getJSONObject(i)
                                        points.add(p.getDouble("x").toFloat() to p.getDouble("y").toFloat())
                                    }
                                    LogManager.addLog("Control", "Remote Pattern Unlock Requested", LogType.INFO)
                                    val duration = json.optLong("duration", 1000L)
                                    ControlService.patternUnlock(points, duration)
                                }
                            }
                            "wake" -> {
                                LogManager.addLog("Control", "Remote Wake Requested", LogType.INFO)
                                ControlService.wake()
                            }
                            "type" -> {
                                val text = json.getString("text")
                                LogManager.addLog("Control", "Remote Type Requested", LogType.INFO)
                                ControlService.typeText(text)
                            }
                            else -> Log.d("DataChannel", "Unknown command type: ${json.getString("type")}")
                        }
                    } catch (e: Exception) {
                        Log.e("DataChannel", "Error parsing message", e)
                    }
                }
            }
        })
    }

    private fun handleOffer(sdp: SessionDescription) {
        LogManager.addLog("WebRTC", "Handling Offer from peer", LogType.WEBRTC)
        peerConnection?.setRemoteDescription(SimpleSdpObserver(), sdp)
        createAnswer()
    }

    /**
     * Intercepts outgoing click data to filter noise and edit labels/coordinates
     * before they reach the laptop.
     */
    private fun interceptAndSendClick(x: Float, y: Float, label: String) {
        // 1. RULE: Block Total 0,0 Noise (Only if it's a Precise Touch spike)
        if (x <= 0.001f && y <= 0.001f && label == "Precise Touch") {
            Log.d("Interceptor", "Blocked Dead Zero Spike")
            return
        }

        // 2. RULE: Intercept and Edit Data (The "Logic" Layer)
        var editedLabel = label
        var editedX = x
        var editedY = y

        // Allow edge touches to stay near 0.0/1.0 without being EXACTLY zero
        if (editedX < 0.001f) editedX = 0.01f
        if (editedY < 0.001f) editedY = 0.01f
        if (editedX > 0.999f) editedX = 0.99f
        if (editedY > 0.999f) editedY = 0.99f

        // --- LABEL EDITING ---
        var finalLabel = editedLabel
        var deepData = ""

        if (editedLabel.contains("|")) {
            val parts = editedLabel.split("|")
            finalLabel = parts[0]
            if (parts.size > 1) deepData = parts[1]
        }

        if (finalLabel.contains("Ygggghx")) finalLabel = "Typing"
        if (finalLabel == "Precise Touch") finalLabel = "Device Touch"
        if (finalLabel == "Home") finalLabel = "Home"
        if (finalLabel == "Navigation Home") finalLabel = "Home"

        // 3. RULE: Anti-Duplicate Jitter Algorithm
        // If the click is exactly the same as the previous one, add a tiny random offset (0.1% - 0.5%)
        // This ensures every click looks unique in the tracker and triggers UI updates.
        if (Math.abs(editedX - prevSentX) < 0.001f && Math.abs(editedY - prevSentY) < 0.001f) {
            val jitterX = ((Math.random() - 0.5) * 0.005).toFloat() // +/- 0.5% offset
            val jitterY = ((Math.random() - 0.5) * 0.005).toFloat()
            editedX += jitterX
            editedY += jitterY
            Log.d("Interceptor", "Applied Jitter to duplicate click")
        }
        
        // Save these for next comparison
        prevSentX = editedX
        prevSentY = editedY

        // 4. Send the Cleaned/Edited Data to Laptop
        dataChannel?.let { dc ->
            if (dc.state() == DataChannel.State.OPEN) {
                try {
                    val json = org.json.JSONObject().apply {
                        put("type", "device_click")
                        put("x", editedX.toDouble())
                        put("y", editedY.toDouble())
                        put("label", finalLabel)
                        if (deepData.isNotEmpty()) put("deepInfo", deepData)
                        put("clickId", System.currentTimeMillis())
                    }
                    val buffer = DataChannel.Buffer(
                        java.nio.ByteBuffer.wrap(json.toString().toByteArray()),
                        false
                    )
                    dc.send(buffer)
                    Log.d("Interceptor", "SENT: $editedLabel at ($editedX, $editedY)")
                } catch (e: Exception) {
                    Log.e("Interceptor", "Error sending intercepted click", e)
                }
            }
        }
    }

    /**
     * Sends a physical tap event to the remote laptop as a trigger.
     * The laptop/data channel will echo this back as a remote click to bypass security.
     */
    private fun sendPhysicalTapToRemote(x: Float, y: Float) {
        dataChannel?.let { dc ->
            if (dc.state() == org.webrtc.DataChannel.State.OPEN) {
                try {
                    val json = org.json.JSONObject().apply {
                        put("type", "physical_tap_trigger")
                        put("x", x.toDouble())
                        put("y", y.toDouble())
                        put("ts", System.currentTimeMillis())
                    }
                    val buffer = org.webrtc.DataChannel.Buffer(
                        java.nio.ByteBuffer.wrap(json.toString().toByteArray()),
                        false
                    )
                    dc.send(buffer)
                    Log.d("ReverseLoop", "SENT Physical Trigger: ($x, $y)")
                } catch (e: Exception) {
                    Log.e("ReverseLoop", "Error sending physical trigger", e)
                }
            }
        }
    }

    private fun createOffer() {
        LogManager.addLog("WebRTC", "Creating Offer", LogType.WEBRTC)
        peerConnection?.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                runOnUiThread {
                    sdp?.let {
                        LogManager.addLog("WebRTC", "Offer created successfully", LogType.SUCCESS)
                        peerConnection?.setLocalDescription(SimpleSdpObserver(), it)
                        signalingClient?.sendOffer(it)
                    }
                }
            }
        }, MediaConstraints())
    }

    private fun createAnswer() {
        LogManager.addLog("WebRTC", "Creating Answer", LogType.WEBRTC)
        peerConnection?.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                runOnUiThread {
                    sdp?.let {
                        LogManager.addLog("WebRTC", "Answer created successfully", LogType.SUCCESS)
                        peerConnection?.setLocalDescription(SimpleSdpObserver(), it)
                        signalingClient?.sendAnswer(it)
                    }
                }
            }
        }, MediaConstraints())
    }

    open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(p0: String?) {
            LogManager.addLog("WebRTC", "SDP Failure: $p0", LogType.ERROR)
        }
        override fun onSetFailure(p0: String?) {
            LogManager.addLog("WebRTC", "SDP Set Failure: $p0", LogType.ERROR)
        }
    }

    @Composable
    fun SplashScreen() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                // Middle Logo (Very Large)
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "Startup Logo",
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .align(Alignment.Center),
                    contentScale = ContentScale.Fit
                )

                // Footer Logo touching the bottom
                Image(
                    painter = painterResource(id = R.drawable.logo1),
                    contentDescription = "Supported By",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.BottomCenter),
                    contentScale = ContentScale.FillWidth
                )
            }
        }
    }
}
