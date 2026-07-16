# Implementation Plan - Fix Signaling and Connection Issues (Using ngrok)

The project is currently failing to connect because of a port mismatch and the lack of handling for new peers joining a room. We will also optimize the setup for **ngrok** as requested.

## User Review Required

> [!IMPORTANT]
> **Steps to start the signaling server with ngrok:**
> 1. Open a terminal in `C:/Users/HP/AndroidStudioProjects/anydesk3/signaling-server/`.
> 2. Run `node server.js`.
> 3. Open a **second** terminal and run `ngrok http 3001`.
> 4. Copy the `https://...` URL from ngrok.
> 5. Paste this URL into the **Signaling Server URL** field in the Android app.

## Proposed Changes

### Android App

#### [MainActivity.kt](file:///C:/Users/HP/AndroidStudioProjects/anydesk3/app/src/main/java/com/example/anydesk3/MainActivity.kt)

- Update the default `serverUrl` port from `3000` to `3001`.
- Implement `onNewPeerReceived` in the `SignalingListener` to trigger a new WebRTC Offer if the device is already sharing its screen. This ensures that peers joining later (like a viewer joining an active stream) can still establish a connection.

#### [SignalingClient.kt](file:///C:/Users/HP/AndroidStudioProjects/anydesk3/app/src/main/java/com/example/anydesk3/SignalingClient.kt)

- Add `onNewPeerReceived(peerId: String)` to the `SignalingListener` interface.
- Add a Socket.io event listener for the `"new-peer"` event and propagate it to the listener.

## Verification Plan

### Automated Tests
- I will verify the code changes using `analyze_file` to ensure no syntax errors are introduced.

### Manual Verification
1. **Run Signaling Server**:
    - Execute `node C:/Users/HP/AndroidStudioProjects/anydesk3/signaling-server/server.js`.
    - Verify it prints "Signaling server running on port 3001".
2. **Start ngrok**:
    - Run `ngrok http 3001`.
3. **Launch App**:
    - Deploy the app to a device.
    - Paste the ngrok URL into the app.
    - Click "Connect" and verify the Status changes to "Ready" or "Connected" in the console.
4. **Test Stream**:
    - Share the screen on one device.
    - Connect from a second device (or web browser if available) using the same Meeting ID.
    - Verify the video stream appears.
