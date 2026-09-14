package com.assist.remote.support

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
            LogManager.addLog("Signaling", "Attempting to connect to: $serverUrl", LogType.NETWORK)
            
            val opts = IO.Options()
            opts.reconnection = true
            opts.forceNew = true
            opts.transports = arrayOf("websocket", "polling")
            opts.timeout = 10000 // 10 seconds timeout for initial connection
            
            // Bypass ngrok/render browser warning
            val headers = mutableMapOf<String, List<String>>()
            headers["ngrok-skip-browser-warning"] = listOf("true")
            headers["User-Agent"] = listOf("Mozilla/5.0")
            opts.extraHeaders = headers

            socket = IO.socket(serverUrl, opts)
            
            socket?.on(Socket.EVENT_CONNECT) {
                LogManager.addLog("Signaling", "CONNECTED successfully to server", LogType.SUCCESS)
                LogManager.addLog("Signaling", "Emitting 'join' for room: $roomId", LogType.NETWORK)
                socket?.emit("join", roomId)
            }

            socket?.on(Socket.EVENT_CONNECT_ERROR) { args ->
                val err = args?.getOrNull(0)
                LogManager.addLog("Signaling", "CONNECTION ERROR: $err", LogType.ERROR)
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

            socket?.on("new-peer") { args ->
                val data = args[0] as JSONObject
                val peerId = data.optString("id", "unknown")
                LogManager.addLog("Signaling", "NEW PEER joined: $peerId", LogType.INFO)
                listener.onNewPeerReceived(peerId)
            }

            socket?.on(Socket.EVENT_DISCONNECT) {
                LogManager.addLog("Signaling", "DISCONNECTED from server", LogType.INFO)
            }

            socket?.connect()
        } catch (e: URISyntaxException) {
            LogManager.addLog("Signaling", "Invalid server URL: ${e.message}", LogType.ERROR)
            listener.onError("Invalid URL: ${e.message}")
        }
    }

    private fun handleMessage(data: JSONObject) {
        try {
            when {
                data.optString("type") == "refresh" -> {
                    LogManager.addLog("Signaling", "INCOMING: Peer refresh requested", LogType.NETWORK)
                    listener.onRefreshRequested()
                }
                data.has("offer") -> {
                    LogManager.addLog("Signaling", "INCOMING: Offer received from peer", LogType.NETWORK)
                    val offer = data.getJSONObject("offer")
                    val sdp = SessionDescription(
                        SessionDescription.Type.fromCanonicalForm(offer.getString("type")),
                        offer.getString("sdp")
                    )
                    listener.onOfferReceived(sdp)
                }
                data.has("answer") -> {
                    LogManager.addLog("Signaling", "INCOMING: Answer received from peer", LogType.NETWORK)
                    val answer = data.getJSONObject("answer")
                    val sdp = SessionDescription(
                        SessionDescription.Type.fromCanonicalForm(answer.getString("type")),
                        answer.getString("sdp")
                    )
                    listener.onAnswerReceived(sdp)
                }
                data.has("candidate") -> {
                    val candidate = data.getJSONObject("candidate")
                    val sdp = candidate.getString("candidate")
                    Log.d("ICE-REMOTE", candidate.getString("candidate"))
                    LogManager.addLog("Signaling", "INCOMING: ICE Candidate received (${sdp.take(30)}...)", LogType.NETWORK)
                    val iceCandidate = IceCandidate(
                        candidate.getString("sdpMid"),
                        candidate.getInt("sdpMLineIndex"),
                        sdp
                    )
                    listener.onIceCandidateReceived(iceCandidate)
                }
            }
        } catch (e: Exception) {
            LogManager.addLog("Signaling", "Error parsing message: ${e.message}", LogType.ERROR)
        }
    }

    fun sendOffer(sdp: SessionDescription) {
        LogManager.addLog("Signaling", "OUTGOING: Sending Offer to room $roomId", LogType.NETWORK)
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("offer", JSONObject().apply {
                put("sdp", sdp.description)
                put("type", sdp.type.canonicalForm())
            })
        }
        socket?.emit("message", data)
    }

    fun sendAnswer(sdp: SessionDescription) {
        LogManager.addLog("Signaling", "OUTGOING: Sending Answer to room $roomId", LogType.NETWORK)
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
        LogManager.addLog("Signaling", "OUTGOING: Sending ICE Candidate to peer", LogType.NETWORK)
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
        fun onNewPeerReceived(peerId: String)
        fun onRefreshRequested()
        fun onError(error: String)
    }
}
