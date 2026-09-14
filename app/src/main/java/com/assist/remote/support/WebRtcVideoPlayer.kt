package com.assist.remote.support

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

/**
 * A Jetpack Compose wrapper for WebRTC's SurfaceViewRenderer.
 * 
 * @param videoTrack The WebRTC VideoTrack to be rendered.
 * @param eglBaseContext The EGL context used for hardware acceleration.
 */
@Composable
fun WebRtcVideoPlayer(
    videoTrack: VideoTrack?,
    eglBaseContext: EglBase.Context,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Remember the renderer to maintain its state across recompositions
    val renderer = remember {
        SurfaceViewRenderer(context).apply {
            init(eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
            setEnableHardwareScaler(true)
            // If this is an overlay (like a small local preview), set this to true
            // setZOrderMediaOverlay(true)
        }
    }

    // Manage the connection between the video track and the renderer
    DisposableEffect(videoTrack) {
        videoTrack?.addSink(renderer)
        onDispose {
            videoTrack?.removeSink(renderer)
        }
    }

    // Wrap the native View in AndroidView
    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}
