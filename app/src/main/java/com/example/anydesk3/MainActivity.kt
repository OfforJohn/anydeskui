package com.example.anydesk3

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.anydesk3.ui.theme.Anydesk3Theme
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize WebRTC
        val options = PeerConnectionFactory.InitializationOptions.builder(this)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        rootEglBase = EglBase.create()
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(rootEglBase!!.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(rootEglBase!!.eglBaseContext))
            .createPeerConnectionFactory()

        setContent {
            Anydesk3Theme(darkTheme = true) {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val mediaProjectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                
                var meetingId by remember { mutableStateOf("199") }
                var serverUrl by remember { mutableStateOf("https://e752-197-211-59-81.ngrok-free.app") }
                var isJoined by remember { mutableStateOf(false) }
                var connectionStatus by remember { mutableStateOf("Ready") }
                var showConsole by remember { mutableStateOf(false) }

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
                                videoCapturer?.startCapture(capWidth, capHeight, 30)
                                
                                localVideoTrack = peerConnectionFactory?.createVideoTrack("VIDEO_TRACK", videoSource)
                                localVideoTrack?.let { track ->
                                    if (peerConnection != null) {
                                        LogManager.addLog("WebRTC", "Adding local video track to PeerConnection", LogType.WEBRTC)
                                        peerConnection?.addTrack(track, listOf("android_stream"))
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFCC0000))
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Cast, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("AnyDesk Remote", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(onClick = { showConsole = true }) {
                                        Icon(Icons.Default.Terminal, contentDescription = "Console", tint = Color.White)
                                    }
                                    IconButton(onClick = {}) {
                                        Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White)
                                    }
                                }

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
                                            
                                            Spacer(modifier = Modifier.height(8.dp))
                                            
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                val isControlActive = ControlService.isRunning()
                                                Box(modifier = Modifier.size(10.dp).background(
                                                    if(isControlActive) Color.Green else Color.Yellow, 
                                                    RoundedCornerShape(5.dp))
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    if(isControlActive) "Remote Control: ACTIVE" else "Remote Control: DISABLED (Click to fix)",
                                                    fontSize = 12.sp,
                                                    color = if(isControlActive) Color.White else Color(0xFFFFCC00),
                                                    modifier = Modifier.clickable {
                                                        if (!isControlActive) {
                                                            context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(24.dp))

                                    DeviceActionCard(
                                        title = "Your Device (Sender)",
                                        icon = Icons.Default.Info,
                                        color = Color(0xFFCC0000)
                                    ) {
                                        Text("Share your screen with others", fontSize = 12.sp, color = Color.Gray)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("ID: 777-123-456", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f), color = Color.White)
                                            Button(onClick = { 
                                                screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
                                            }) {
                                                Text("Share")
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    DeviceActionCard(
                                        title = "Remote Device (Receiver)",
                                        icon = Icons.Default.Computer,
                                        color = Color(0xFF1976D2)
                                    ) {
                                        Text("Enter your public Localtunnel/ngrok URL", fontSize = 12.sp, color = Color.Gray)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedTextField(
                                            value = serverUrl,
                                            onValueChange = { serverUrl = it },
                                            label = { Text("Signaling Server URL") },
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
                                            label = { Text("Meeting ID") },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = { isJoined = true },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                                            ) {
                                                Icon(Icons.Default.Link, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Connect")
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    // Trigger manual refresh by resetting the joined state
                                                    scope.launch {
                                                        LogManager.addLog("Main", "Reconnecting...", LogType.INFO)
                                                        isJoined = false
                                                        signalingClient?.disconnect()
                                                        peerConnection?.close()
                                                        remoteVideoTrackState.value = null
                                                        delay(100) // Small delay to ensure state resets
                                                        isJoined = true
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                border = ButtonDefaults.outlinedButtonBorder.copy(
                                                    brush = androidx.compose.ui.graphics.SolidColor(Color(0xFF1976D2))
                                                )
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF1976D2))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Reconnect", color = Color(0xFF1976D2))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Console Overlay
                        if (showConsole) {
                            ConsoleScreen(onClose = { showConsole = false })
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
        content: @Composable () -> Unit
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(4.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
            shape = RoundedCornerShape(12.dp)
        ) {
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

    private fun initializePeerConnection(onStatusChange: (String) -> Unit) {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.relay.metered.ca:80").createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:80")
                .setUsername("d96b37d0e903f99258135973")
                .setPassword("1lHMKzPiNxyHbls9")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:80?transport=tcp")
                .setUsername("d96b37d0e903f99258135973")
                .setPassword("1lHMKzPiNxyHbls9")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:global.relay.metered.ca:443")
                .setUsername("d96b37d0e903f99258135973")
                .setPassword("1lHMKzPiNxyHbls9")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:global.relay.metered.ca:443?transport=tcp")
                .setUsername("d96b37d0e903f99258135973")
                .setPassword("1lHMKzPiNxyHbls9")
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
                buffer?.let {
                    val data = ByteArray(it.data.remaining())
                    it.data.get(data)
                    val message = String(data)
                    Log.d("DataChannel", "Received: $message")
                    
                    try {
                        val json = org.json.JSONObject(message)
                        if (json.getString("type") == "click") {
                            val x = json.getDouble("x").toFloat()
                            val y = json.getDouble("y").toFloat()
                            LogManager.addLog("Control", "Remote Tap at ($x, $y)", LogType.INFO)
                            ControlService.tap(x, y)
                        } else if (json.getString("type") == "swipe") {
                            val x1 = json.getDouble("x1").toFloat()
                            val y1 = json.getDouble("y1").toFloat()
                            val x2 = json.getDouble("x2").toFloat()
                            val y2 = json.getDouble("y2").toFloat()
                            val duration = json.getLong("duration")
                            ControlService.swipe(x1, y1, x2, y2, duration)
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
}
