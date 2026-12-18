package com.example.network

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.util.concurrent.ConcurrentHashMap

data class VoiceChatUiState(
    val isVoiceEnabled: Boolean = true,
    val isMicMuted: Boolean = false,
    val hasMicPermission: Boolean = false,
    val isCloudActive: Boolean = false,
    val connectedPeerCount: Int = 0,
    val statusTextTr: String = "Sesli sohbet hazır"
)

/**
 * Free P2P WebRTC voice chat (max 4 players -> 3 peer connections per device).
 * Uses Firebase Realtime Database solely for lightweight SDP / ICE signaling (Spark plan).
 * - Automatically connects when entering a room (once RECORD_AUDIO permission is granted).
 * - Players can toggle microphone mute or completely close voice chat at any time.
 */
class VoiceChatManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(VoiceChatUiState())
    val state: StateFlow<VoiceChatUiState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private val peers = ConcurrentHashMap<String, PeerConnection>()
    private val initiatedPeers = ConcurrentHashMap.newKeySet<String>()
    private val appliedRemoteSdp = ConcurrentHashMap<String, String>()
    private val appliedIceKeys = ConcurrentHashMap.newKeySet<String>()

    private var currentRoomCode: String = ""
    private var currentSelfUid: String = ""
    private var rtcRef: DatabaseReference? = null
    private var inboxListener: ChildEventListener? = null
    private var isCloudMode: Boolean = false

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    fun setPermissionGranted(granted: Boolean) {
        _state.update {
            it.copy(
                hasMicPermission = granted,
                statusTextTr = when {
                    !granted -> "Mikrofon izni kapalı"
                    !isCloudMode -> "Yerel mod (canlı ses için Firebase)"
                    !it.isVoiceEnabled -> "Sesli sohbet kapalı"
                    it.isMicMuted -> "Mikrofon sessizde"
                    else -> "Sesli sohbet açık"
                }
            )
        }
    }

    fun joinRoomVoice(roomCode: String, selfUid: String, cloudBackend: Boolean) {
        if (currentRoomCode == roomCode && currentSelfUid == selfUid) return
        leaveRoomVoice()

        currentRoomCode = roomCode
        currentSelfUid = selfUid
        isCloudMode = cloudBackend

        val st = _state.value
        if (!cloudBackend || !st.hasMicPermission || !st.isVoiceEnabled) {
            _state.update {
                it.copy(
                    isCloudActive = cloudBackend,
                    connectedPeerCount = 0,
                    statusTextTr = when {
                        !st.isVoiceEnabled -> "Sesli sohbet kapalı"
                        !st.hasMicPermission -> "Mikrofon izni gerekli"
                        else -> "Yerel mod (ses hazır)"
                    }
                )
            }
            return
        }

        try {
            // Keep WebRTC lazy until another player joins the room so creating a solo lobby
            // never triggers native audio initialization or hijacks speakerphone mode prematurely.
            val root = FirebaseDatabase.getInstance().getReference("rooms").child(roomCode).child("rtc")
            rtcRef = root
            val inbox = root.child(selfUid)
            val listener = object : ChildEventListener {
                override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                    handleSignal(snapshot)
                }

                override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                    handleSignal(snapshot)
                }

                override fun onChildRemoved(snapshot: DataSnapshot) = Unit
                override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) = Unit
                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "RTC signaling cancelled: ${error.message}")
                }
            }
            inboxListener = listener
            inbox.addChildEventListener(listener)

            _state.update {
                it.copy(
                    isCloudActive = true,
                    statusTextTr = if (it.isMicMuted) "Mikrofon sessizde" else "Sesli sohbet hazır"
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "joinRoomVoice failed: ${t.message}", t)
            teardownConnectionsOnly()
            _state.update {
                it.copy(
                    isCloudActive = false,
                    statusTextTr = "Sesli sohbet başlatılamadı"
                )
            }
        }
    }

    fun syncPeers(memberUids: Set<String>) {
        if (!isCloudMode || currentRoomCode.isEmpty() || !_state.value.isVoiceEnabled || !_state.value.hasMicPermission) {
            return
        }
        val activeOthers = memberUids.filter { it != currentSelfUid && it.isNotBlank() }.toSet()

        // Tear down disconnected peers
        peers.keys.filter { it !in activeOthers }.forEach { leftUid ->
            peers.remove(leftUid)?.close()
            initiatedPeers.remove(leftUid)
            appliedRemoteSdp.remove(leftUid)
            appliedIceKeys.removeAll { it.startsWith("$leftUid:") }
        }

        if (activeOthers.isEmpty()) {
            updatePeerCount()
            return
        }

        if (!ensureWebRtcInitialized()) {
            _state.update { it.copy(statusTextTr = "Sesli sohbet bu cihazda kullanılamıyor") }
            return
        }
        enableVoiceAudioRouting()

        // Connect to new peers (lexicographically lower UID sends initial offer to avoid glare)
        activeOthers.forEach { peerUid ->
            if (!peers.containsKey(peerUid)) {
                runCatching {
                    val pc = createPeerConnection(peerUid) ?: return@runCatching
                    if (currentSelfUid < peerUid && initiatedPeers.add(peerUid)) {
                        createAndSendOffer(peerUid, pc)
                    }
                }.onFailure { err ->
                    Log.e(TAG, "syncPeers error for $peerUid: ${err.message}", err)
                }
            }
        }
        updatePeerCount()
    }

    fun toggleMicMute() {
        val nextMuted = !_state.value.isMicMuted
        localAudioTrack?.setEnabled(!nextMuted && _state.value.isVoiceEnabled)
        _state.update {
            it.copy(
                isMicMuted = nextMuted,
                statusTextTr = when {
                    !it.isVoiceEnabled -> "Sesli sohbet kapalı"
                    nextMuted -> "Mikrofon sessizde"
                    else -> "Sesli sohbet açık"
                }
            )
        }
    }

    fun toggleVoiceEnabled() {
        val nextEnabled = !_state.value.isVoiceEnabled
        _state.update {
            it.copy(
                isVoiceEnabled = nextEnabled,
                statusTextTr = when {
                    !nextEnabled -> "Sesli sohbet kapalı"
                    !it.hasMicPermission -> "Mikrofon izni gerekli"
                    !isCloudMode -> "Yerel mod (ses hazır)"
                    it.isMicMuted -> "Mikrofon sessizde"
                    else -> "Sesli sohbet açık"
                }
            )
        }
        if (nextEnabled) {
            val code = currentRoomCode
            val uid = currentSelfUid
            if (code.isNotEmpty() && uid.isNotEmpty() && isCloudMode && _state.value.hasMicPermission) {
                currentRoomCode = ""
                joinRoomVoice(code, uid, cloudBackend = true)
            }
        } else {
            teardownConnectionsOnly()
        }
    }

    fun leaveRoomVoice() {
        teardownConnectionsOnly()
        currentRoomCode = ""
        currentSelfUid = ""
        _state.update {
            it.copy(
                connectedPeerCount = 0,
                isCloudActive = false
            )
        }
    }

    fun release() {
        leaveRoomVoice()
        runCatching { localAudioTrack?.dispose() }
        runCatching { localAudioSource?.dispose() }
        runCatching { factory?.dispose() }
        localAudioTrack = null
        localAudioSource = null
        factory = null
    }

    private fun teardownConnectionsOnly() {
        inboxListener?.let { listener ->
            if (currentRoomCode.isNotEmpty() && currentSelfUid.isNotEmpty()) {
                rtcRef?.child(currentSelfUid)?.removeEventListener(listener)
            }
        }
        inboxListener = null
        rtcRef = null
        peers.values.forEach { runCatching { it.close() } }
        peers.clear()
        initiatedPeers.clear()
        appliedRemoteSdp.clear()
        appliedIceKeys.clear()
        localAudioTrack?.setEnabled(false)
        restoreAudioRouting()
        _state.update { it.copy(connectedPeerCount = 0) }
    }

    private fun ensureWebRtcInitialized(): Boolean {
        if (factory != null) {
            localAudioTrack?.setEnabled(!_state.value.isMicMuted && _state.value.isVoiceEnabled)
            return true
        }
        return try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val createdFactory = PeerConnectionFactory.builder().createPeerConnectionFactory()
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val source = createdFactory.createAudioSource(audioConstraints)
            val track = createdFactory.createAudioTrack("kesif_audio_$currentSelfUid", source)
            track.setEnabled(!_state.value.isMicMuted && _state.value.isVoiceEnabled)

            factory = createdFactory
            localAudioSource = source
            localAudioTrack = track
            true
        } catch (t: Throwable) {
            Log.e(TAG, "WebRTC initialization failed: ${t.message}", t)
            false
        }
    }

    private fun createPeerConnection(peerUid: String): PeerConnection? {
        val f = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        val pc = f.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                val payload = mapOf(
                    "kind" to "ice",
                    "sdpMid" to candidate.sdpMid,
                    "sdpMLineIndex" to candidate.sdpMLineIndex,
                    "sdp" to candidate.sdp,
                    "ts" to System.currentTimeMillis()
                )
                rtcRef?.child(peerUid)?.child(currentSelfUid)?.child("ice_${System.nanoTime()}")?.setValue(payload)
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                updatePeerCount()
            }

            override fun onSignalingChange(s: PeerConnection.SignalingState) = Unit
            override fun onIceConnectionChange(s: PeerConnection.IceConnectionState) {
                updatePeerCount()
            }
            override fun onIceConnectionReceivingChange(b: Boolean) = Unit
            override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) = Unit
            override fun onIceCandidatesRemoved(arr: Array<out IceCandidate>) = Unit
            override fun onAddStream(stream: MediaStream) = Unit
            override fun onRemoveStream(stream: MediaStream) = Unit
            override fun onDataChannel(dc: DataChannel) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {
                receiver.track()?.setEnabled(true)
            }
        }) ?: return null

        localAudioTrack?.let { track ->
            pc.addTrack(track, listOf("kesif_stream_$currentSelfUid"))
        }
        peers[peerUid] = pc
        return pc
    }

    private fun createAndSendOffer(peerUid: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription) {
                pc.setLocalDescription(SimpleSdpObserver(), desc)
                val offerMap = mapOf(
                    "type" to "offer",
                    "sdp" to desc.description,
                    "ts" to System.currentTimeMillis()
                )
                rtcRef?.child(peerUid)?.child(currentSelfUid)?.updateChildren(offerMap)
            }
        }, constraints)
    }

    private fun handleSignal(snapshot: DataSnapshot) {
        val senderUid = snapshot.key ?: return
        if (senderUid == currentSelfUid || !_state.value.isVoiceEnabled || !_state.value.hasMicPermission) return
        if (!ensureWebRtcInitialized()) return
        enableVoiceAudioRouting()
        val pc = peers[senderUid] ?: createPeerConnection(senderUid) ?: return

        val type = snapshot.child("type").getValue(String::class.java)
        val sdp = snapshot.child("sdp").getValue(String::class.java)
        val sdpKey = if (type != null && sdp != null) "$type:${sdp.hashCode()}" else null
        if (type == "offer" && sdp != null && appliedRemoteSdp[senderUid] != sdpKey) {
            appliedRemoteSdp[senderUid] = sdpKey!!
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, sdp)
            pc.setRemoteDescription(object : SimpleSdpObserver() {
                override fun onSetSuccess() {
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                    }
                    pc.createAnswer(object : SimpleSdpObserver() {
                        override fun onCreateSuccess(answerDesc: SessionDescription) {
                            pc.setLocalDescription(SimpleSdpObserver(), answerDesc)
                            val answerMap = mapOf(
                                "type" to "answer",
                                "sdp" to answerDesc.description,
                                "ts" to System.currentTimeMillis()
                            )
                            rtcRef?.child(senderUid)?.child(currentSelfUid)?.updateChildren(answerMap)
                        }
                    }, constraints)
                }
            }, remoteOffer)
        } else if (type == "answer" && sdp != null && appliedRemoteSdp[senderUid] != sdpKey) {
            appliedRemoteSdp[senderUid] = sdpKey!!
            val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
            pc.setRemoteDescription(SimpleSdpObserver(), remoteAnswer)
        }

        // Process newly arrived ICE candidates attached under sender node
        snapshot.children.forEach { child ->
            val key = child.key ?: return@forEach
            if (key.startsWith("ice_") && appliedIceKeys.add("$senderUid:$key")) {
                val candSdp = child.child("sdp").getValue(String::class.java) ?: return@forEach
                val mid = child.child("sdpMid").getValue(String::class.java) ?: "0"
                val lineIdx = (child.child("sdpMLineIndex").getValue(Long::class.java) ?: 0L).toInt()
                pc.addIceCandidate(IceCandidate(mid, lineIdx, candSdp))
            }
        }
    }

    private fun updatePeerCount() {
        val connected = peers.values.count {
            it.iceConnectionState() == PeerConnection.IceConnectionState.CONNECTED ||
                it.iceConnectionState() == PeerConnection.IceConnectionState.COMPLETED
        }
        _state.update { it.copy(connectedPeerCount = connected) }
    }

    @Suppress("DEPRECATION")
    private fun enableVoiceAudioRouting() {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = true
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioRouting() {
        runCatching {
            audioManager.isSpeakerphoneOn = false
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set failure: $error")
        }
    }

    companion object {
        private const val TAG = "KesifVoiceRTC"
    }
}
