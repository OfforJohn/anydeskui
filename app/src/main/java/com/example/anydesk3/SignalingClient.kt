package com.example.anydesk3

import android.util.Log
import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription
import java.net.URISyntaxException

class SignalingClient(
    private val serverUrl: String,
    private val roomId: String,
    private val listener: SignalingListener
) {

    private var socket: Socket? = null

    fun connect() {
        try {
            Log.d("Signaling", "Attempting to connect to: $serverUrl")
            
            val opts = IO.Options()
            opts.reconnection = true
            opts.forceNew = true
            opts.transports = arrayOf("websocket", "polling")
            opts.timeout = 10000 // 10 seconds timeout for initial connection
            
            socket = IO.socket(serverUrl, opts)
            
            socket?.on(Socket.EVENT_CONNECT) {
                Log.d("Signaling", "CONNECTED successfully to server")
                socket?.emit("join", roomId)
            }

            socket?.on(Socket.EVENT_CONNECT_ERROR) { args ->
                val err = args?.getOrNull(0)
                Log.e("Signaling", "CONNECTION ERROR: $err")
                // On mobile data, sometimes WebSockets are blocked, 
                // but socket.io should fallback. We just log it more clearly.
                if (err is Exception) {
                    listener.onError("Connection failed: ${err.message}")
                } else {
                    listener.onError("Connection failed: $err")
                }
            }

            socket?.on("message") { args ->
                val data = args[0] as JSONObject
                handleMessage(data)
            }

            socket?.on(Socket.EVENT_DISCONNECT) {
                Log.d("Signaling", "DISCONNECTED from server")
            }

            socket?.connect()
        } catch (e: URISyntaxException) {
            Log.e("Signaling", "Invalid server URL", e)
            listener.onError("Invalid URL: ${e.message}")
        }
    }

    private fun handleMessage(data: JSONObject) {
        try {
            when {
                data.has("offer") -> {
                    val offer = data.getJSONObject("offer")
                    val sdp = SessionDescription(
                        SessionDescription.Type.fromCanonicalForm(offer.getString("type")),
                        offer.getString("sdp")
                    )
                    listener.onOfferReceived(sdp)
                }
                data.has("answer") -> {
                    val answer = data.getJSONObject("answer")
                    val sdp = SessionDescription(
                        SessionDescription.Type.fromCanonicalForm(answer.getString("type")),
                        answer.getString("sdp")
                    )
                    listener.onAnswerReceived(sdp)
                }
                data.has("candidate") -> {
                    val candidate = data.getJSONObject("candidate")
                    val iceCandidate = IceCandidate(
                        candidate.getString("sdpMid"),
                        candidate.getInt("sdpMLineIndex"),
                        candidate.getString("candidate")
                    )
                    listener.onIceCandidateReceived(iceCandidate)
                }
            }
        } catch (e: Exception) {
            Log.e("Signaling", "Error parsing message", e)
        }
    }

    fun sendAnswer(sdp: SessionDescription) {
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("answer", JSONObject().apply {
                put("sdp", sdp.description)
                put("type", sdp.type.canonicalForm())
            })
        }
        socket?.emit("message", data)
    }

    fun sendIceCandidate(candidate: IceCandidate) {
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("candidate", JSONObject().apply {
                put("candidate", candidate.sdp)
                put("sdpMid", candidate.sdpMid)
                put("sdpMLineIndex", candidate.sdpMLineIndex)
            })
        }
        socket?.emit("message", data)
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
    }

    interface SignalingListener {
        fun onOfferReceived(description: SessionDescription)
        fun onAnswerReceived(description: SessionDescription)
        fun onIceCandidateReceived(candidate: IceCandidate)
        fun onError(error: String)
    }
}
