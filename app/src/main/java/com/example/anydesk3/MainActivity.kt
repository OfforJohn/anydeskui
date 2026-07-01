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
                var serverUrl by remember { mutableStateOf("https://anydeskclone-qkjy.onrender.com/") }
                var isJoined by remember { mutableStateOf(false) }
                var connectionStatus by remember { mutableStateOf("Ready") }

                val screenCaptureLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                        connectionStatus = "Starting Screen Capture..."
                        val serviceIntent = Intent(context, ScreenCaptureService::class.java)
                        ContextCompat.startForegroundService(context, serviceIntent)

                        scope.launch {
                            delay(1000) // Increased delay to ensure service is foreground
                            try {
                                val screenCapturer = ScreenCapturerAndroid(result.data, object : android.media.projection.MediaProjection.Callback() {})
                                val videoSource = peerConnectionFactory?.createVideoSource(true)
                                val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", rootEglBase!!.eglBaseContext)
                                screenCapturer.initialize(surfaceTextureHelper, context, videoSource?.capturerObserver)
                                screenCapturer.startCapture(1280, 720, 30)
                                connectionStatus = "Sharing Screen..."
                            } catch (e: Exception) {
                                Log.e("WebRTC", "Capture Error", e)
                                connectionStatus = "Capture Error: ${e.message}"
                            }
                        }
                    }
                }

                LaunchedEffect(isJoined) {
                    if (isJoined) {
                        connectionStatus = "Connecting..."
                        
                        // Cleanup old connection if any
                        peerConnection?.close()
                        signalingClient?.disconnect()
                        
                        initializePeerConnection { status ->
                            connectionStatus = status
                        }
                        
                        signalingClient = SignalingClient(serverUrl, meetingId, object : SignalingClient.SignalingListener {
                            override fun onOfferReceived(description: SessionDescription) {
                                runOnUiThread {
                                    Log.d("Signaling", "Offer received from PC")
                                    handleOffer(description)
                                    connectionStatus = "P2P Negotiating..."
                                }
                            }

                            override fun onAnswerReceived(description: SessionDescription) {
                                runOnUiThread {
                                    peerConnection?.setRemoteDescription(SimpleSdpObserver(), description)
                                    connectionStatus = "Connected (P2P)"
                                }
                            }

                            override fun onIceCandidateReceived(candidate: IceCandidate) {
                                runOnUiThread {
                                    peerConnection?.addIceCandidate(candidate)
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
                    if (remoteVideoTrackState.value != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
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
                                Button(
                                    onClick = { 
                                        remoteVideoTrackState.value = null 
                                        isJoined = false
                                        signalingClient?.disconnect()
                                        peerConnection?.close()
                                        connectionStatus = "Disconnected"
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
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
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
                                    Text("Connect to PC Screen", fontSize = 12.sp, color = Color.Gray)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = serverUrl,
                                        onValueChange = { serverUrl = it },
                                        label = { Text("Server URL") },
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
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers)
        rtcConfig.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        
        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
                runOnUiThread { onStatusChange("P2P: $p0") }
            }
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate?.let { signalingClient?.sendIceCandidate(it) }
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
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                runOnUiThread {
                    if (receiver?.track() is VideoTrack) {
                        remoteVideoTrackState.value = receiver.track() as VideoTrack
                    }
                }
            }
        })
    }

    private fun handleOffer(sdp: SessionDescription) {
        peerConnection?.setRemoteDescription(SimpleSdpObserver(), sdp)
        createAnswer()
    }

    private fun createAnswer() {
        peerConnection?.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                runOnUiThread {
                    sdp?.let {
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
        override fun onCreateFailure(p0: String?) {}
        override fun onSetFailure(p0: String?) {}
    }
}
