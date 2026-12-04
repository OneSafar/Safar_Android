package com.safarparmar.app.data.remote.socket

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.safarparmar.app.BuildConfig
import com.safarparmar.app.R
import com.safarparmar.app.domain.model.MehfilPost
import dagger.hilt.android.qualifiers.ApplicationContext
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class ThoughtsPayload(
    @SerializedName("thoughts") val thoughts: List<ThoughtDto>? = null,
    @SerializedName("room")     val room: String? = null,
    @SerializedName("page")     val page: Int = 1,
    @SerializedName("hasMore")  val hasMore: Boolean = false,
)

data class ThoughtDto(
    @SerializedName("_id")            val mongoId: String? = null,
    @SerializedName("id")             val id: String? = null,
    @SerializedName("content")        val content: String? = null,
    @SerializedName("space")          val space: String? = null,
    @SerializedName("category")       val category: String? = null,
    @SerializedName("isAnonymous")    val isAnonymous: Boolean? = null,
    @SerializedName("author")         val author: ThoughtAuthorDto? = null,
    // Flat fields returned by the API at the top level
    @SerializedName("authorName")     val authorName: String? = null,
    @SerializedName("authorAvatar")   val authorAvatar: String? = null,
    @SerializedName("userId")         val userId: String? = null,
    @SerializedName("user")           val user: String? = null,
    @SerializedName("author_id")      val authorId: String? = null,
    @SerializedName("createdAt")      val createdAt: String? = null,
    // API returns relatableCount and commentsCount
    @SerializedName("relatableCount") val relatableCount: Int? = null,
    @SerializedName("reactionCount")  val reactionCount: Int? = null,
    @SerializedName("commentsCount")  val commentsCount: Int? = null,
    @SerializedName("commentCount")   val commentCount: Int? = null,
    @SerializedName("hasReacted")     val hasReacted: Boolean? = null,
    @SerializedName("userLiked")      val userLiked: Boolean? = null,
)

data class ThoughtAuthorDto(
    @SerializedName("id")     val id: String? = null,
    @SerializedName("_id")    val mongoId: String? = null,
    @SerializedName("name")   val name: String? = null,
    @SerializedName("avatar") val avatar: String? = null,
)

fun ThoughtDto.toDomain(): MehfilPost {
    // API may return name/avatar flat at top level OR nested under author
    val resolvedName   = authorName?.takeIf { it.isNotBlank() }
        ?: author?.name?.takeIf { it.isNotBlank() }
        ?: "Anonymous"
    val resolvedAvatar = authorAvatar ?: author?.avatar
    val resolvedUserId = userId?.takeIf { it.isNotBlank() }
        ?: user?.takeIf { it.isNotBlank() }
        ?: authorId?.takeIf { it.isNotBlank() }
        ?: author?.id?.takeIf { it.isNotBlank() }
        ?: author?.mongoId?.takeIf { it.isNotBlank() }
        ?: ""
    // Resolved display name: respect isAnonymous flag
    val displayName = if (isAnonymous == true) "Anonymous" else resolvedName
    // API uses relatableCount / commentsCount; fallback to reactionCount / commentCount
    val resolvedReactions = relatableCount ?: reactionCount ?: 0
    val resolvedComments  = commentsCount  ?: commentCount  ?: 0
    // API uses hasReacted; fallback to userLiked
    val resolvedLiked     = hasReacted ?: userLiked ?: false
    // space may come from category field
    val resolvedSpace     = space?.takeIf { it.isNotBlank() } ?: category ?: ""
    return MehfilPost(
        id            = id ?: mongoId ?: "",
        content       = content ?: "",
        space         = resolvedSpace,
        authorName    = displayName,
        authorAvatar  = resolvedAvatar,
        userId        = resolvedUserId,
        createdAt     = createdAt ?: "",
        reactionCount = resolvedReactions,
        commentCount  = resolvedComments,
        userLiked     = resolvedLiked,
    )
}

@Singleton
class MehfilSocketManager @Inject constructor(
    private val gson: Gson,
    @ApplicationContext private val context: Context,
) {
    private var socket: Socket? = null
    private var pendingRoom: String = "ALL"
    private var activeUserId: String? = null

    // ALL flows declared FIRST — before any usage in connect()
    private val _onlineCount    = MutableStateFlow(0)
    val onlineCount = _onlineCount.asStateFlow()

    private val _thoughtsEvent  = MutableSharedFlow<ThoughtsPayload>(extraBufferCapacity = 8)
    val thoughtsEvent = _thoughtsEvent.asSharedFlow()

    private val _thoughtCreated = MutableSharedFlow<MehfilPost>(extraBufferCapacity = 8)
    val thoughtCreated = _thoughtCreated.asSharedFlow()

    private val _reactionUpdated = MutableSharedFlow<Triple<String, Int, Boolean>>(extraBufferCapacity = 8)
    val reactionUpdated = _reactionUpdated.asSharedFlow()

    // DM events
    data class DmEvent(
        val type: String,
        val fromUserId: String = "",
        val fromUserName: String = "",
        val fromUserAvatar: String? = null,
        val roomId: String = "",
        val requestId: String = "",
        val message: String = "",
        val pendingList: List<String> = emptyList(),
        val errorCode: String = "",
        val restored: Boolean = false,
        val clientMessageId: String = "",
    )
    private val _dmEvent = MutableSharedFlow<DmEvent>(replay = 1, extraBufferCapacity = 16)
    val dmEvent = _dmEvent.asSharedFlow()

    // Live session events
    data class LiveChatMessage(
        val userId: String,
        val name: String,
        val text: String,
        val sentAt: String,
        /** True for the person presenting — the live-chat equivalent of a channel owner. */
        val isHost: Boolean,
    )
    data class LiveStatusChange(
        val sessionId: String,
        val status: String, // "live" | "ended"
        val youtubeEmbedUrl: String?,
        val youtubeVideoId: String?,
        val recordingVideoId: String?,
    )
    private val _liveMessage = MutableSharedFlow<LiveChatMessage>(extraBufferCapacity = 64)
    val liveMessage = _liveMessage.asSharedFlow()

    private val _liveStatusChanged = MutableSharedFlow<LiveStatusChange>(extraBufferCapacity = 8)
    val liveStatusChanged = _liveStatusChanged.asSharedFlow()

    /** Server's verdict on whether the composer should be usable right now. */
    data class LiveChatState(
        val sessionId: String,
        val isChatOpen: Boolean,
        val cooldownSeconds: Int,
    )

    /** How many distinct people are watching a live session right now. */
    data class LiveViewerCount(
        val sessionId: String,
        val count: Int,
    )

    /** A live:error carrying the server's code, so the UI can react to it rather than only show it. */
    data class LiveError(
        val message: String,
        val code: String?,
        val retryAfterMs: Long,
    )

    // replay = 1: the server answers live:join almost immediately, often before the
    // ViewModel's collector is running. Without a replay the composer would sit
    // closed until the next status change, so the latest verdict is kept.
    private val _liveChatState = MutableSharedFlow<LiveChatState>(replay = 1, extraBufferCapacity = 8)
    val liveChatState = _liveChatState.asSharedFlow()

    // replay = 1 for the same reason as chat state: the count is broadcast the
    // instant we join, usually before the ViewModel is collecting.
    private val _liveViewerCount = MutableSharedFlow<LiveViewerCount>(replay = 1, extraBufferCapacity = 8)
    val liveViewerCount = _liveViewerCount.asSharedFlow()

    private val _liveError = MutableSharedFlow<LiveError>(extraBufferCapacity = 8)
    val liveError = _liveError.asSharedFlow()

    private val _connected = MutableStateFlow(false)
    val connected = _connected.asStateFlow()

    @Synchronized
    fun connect(token: String, userId: String, userName: String, userAvatar: String?, initialRoom: String = "ALL") {
        pendingRoom = initialRoom

        val existingSocket = socket
        if (existingSocket != null && activeUserId == userId) {
            android.util.Log.d(
                "MehfilSocket",
                "Reusing existing socket for user=$userId connected=${existingSocket.connected()}",
            )
            if (existingSocket.connected()) {
                joinRoomAndLoad(initialRoom)
            } else {
                // Socket.IO connect() is idempotent while a connection attempt
                // is already in progress, and restarts an exhausted attempt.
                existingSocket.connect()
            }
            return
        }

        if (existingSocket != null) {
            disposeSocketLocked()
        }

        val serverRoot = BuildConfig.BASE_URL
            .removeSuffix("/")
            .let { if (it.endsWith("/api")) it.dropLast(4) else it }

        val opts = IO.Options.builder()
            .setPath("/socket.io")
            .setExtraHeaders(mapOf("Authorization" to listOf("Bearer $token")))
            .setAuth(mapOf("token" to token))
            .setReconnection(true)
            .setReconnectionAttempts(10)
            .setReconnectionDelay(2000L)
            .build()

        try {
            android.util.Log.d("MehfilSocket", "Connecting to $serverRoot/mehfil  user=$userId  room=$initialRoom")
            val newSocket = IO.socket(URI.create("$serverRoot/mehfil"), opts)
            socket = newSocket
            activeUserId = userId
            newSocket.apply {

                on(Socket.EVENT_CONNECT) {
                    _connected.tryEmit(true)
                    android.util.Log.d("MehfilSocket", "Connected ✓  emitting register → joinRoom($pendingRoom) → loadThoughts")
                    val reg = JSONObject().apply {
                        put("id", userId)
                        put("name", userName)
                        put("avatar", userAvatar ?: "")
                    }
                    emit("register", reg)
                    val room = pendingRoom
                    emit("joinRoom", JSONObject().put("room", room))
                    emit("loadThoughts", JSONObject().apply {
                        put("page", 1)
                        put("limit", 50)
                        put("room", room)
                    })
                }

                on(Socket.EVENT_CONNECT_ERROR) { args ->
                    _connected.tryEmit(false)
                    android.util.Log.e("MehfilSocket", "Connect error: ${args.firstOrNull()}")
                }
                on(Socket.EVENT_DISCONNECT) { args ->
                    _connected.tryEmit(false)
                    android.util.Log.w("MehfilSocket", "Disconnected: ${args.firstOrNull()}")
                }

                on("onlineCount") { args ->
                    try {
                        val count = when (val raw = args.firstOrNull()) {
                            is Int  -> raw
                            is Long -> raw.toInt()
                            else    -> raw?.toString()?.toIntOrNull() ?: 0
                        }
                        android.util.Log.d("MehfilSocket", "onlineCount → $count")
                        _onlineCount.tryEmit(count)
                    } catch (_: Exception) {}
                }

                on("thoughts") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val payload = gson.fromJson(raw, ThoughtsPayload::class.java)
                        android.util.Log.d("MehfilSocket", "thoughts ← page=${payload.page}  count=${payload.thoughts?.size ?: 0}  hasMore=${payload.hasMore}")
                        _thoughtsEvent.tryEmit(payload)
                    } catch (_: Exception) {}
                }

                on("thoughtCreated") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val dto = gson.fromJson(raw, ThoughtDto::class.java)
                        android.util.Log.d("MehfilSocket", "thoughtCreated ← id=${dto.id ?: dto.mongoId}")
                        _thoughtCreated.tryEmit(dto.toDomain())
                    } catch (_: Exception) {}
                }
                on("thoughtAccepted") { _dmEvent.tryEmit(DmEvent("post_saved")) }
                on("thoughtRejected") { args ->
                    val message = runCatching {
                        JSONObject(args.firstOrNull()?.toString().orEmpty()).optString("message")
                    }.getOrDefault("")
                    _dmEvent.tryEmit(DmEvent("post_error", message = message.ifBlank { context.getString(R.string.mehfil_share_failed) }))
                }

                on("reactionUpdated") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val thoughtId     = obj.optString("thoughtId")
                        // API emits relatableCount; fallback to reactionCount
                        val reactionCount = if (obj.has("relatableCount")) obj.optInt("relatableCount") else obj.optInt("reactionCount")
                        // API emits hasReacted; fallback to userLiked
                        val userLiked     = if (obj.has("hasReacted")) obj.optBoolean("hasReacted") else obj.optBoolean("userLiked")
                        android.util.Log.d("MehfilSocket", "reactionUpdated ← thoughtId=$thoughtId  count=$reactionCount")
                        _reactionUpdated.tryEmit(Triple(thoughtId, reactionCount, userLiked))
                    } catch (_: Exception) {}
                }

                // DM events
                on("dm:request_sent") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val toUserId  = obj.optString("toUserId")
                        val requestId = obj.optString("requestId")
                        val queued    = obj.optBoolean("queued", false)
                        android.util.Log.d("MehfilSocket", "dm:request_sent ← toUserId=$toUserId requestId=$requestId queued=$queued")
                        _dmEvent.tryEmit(DmEvent("request_sent", fromUserId = toUserId, message = requestId))
                    } catch (_: Exception) {}
                }
                on("dm:incoming_request") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val fromUserId   = obj.optString("fromUserId")
                        val fromUserName = obj.optString("fromUserName").ifBlank { fromUserId }
                        val fromUserAvatar = obj.optString("fromUserAvatar").takeIf { it.isNotBlank() }
                        val requestId    = obj.optString("requestId")
                        android.util.Log.d("MehfilSocket", "dm:incoming_request ← from=$fromUserId name=$fromUserName requestId=$requestId")
                        _dmEvent.tryEmit(DmEvent("incoming_request", fromUserId = fromUserId, fromUserName = fromUserName, fromUserAvatar = fromUserAvatar, requestId = requestId))
                    } catch (_: Exception) {}
                }
                on("dm:opened") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val roomId        = obj.optString("roomId")
                        val otherUserId   = obj.optString("otherUserId")
                        val otherUserName = obj.optString("otherUserName").ifBlank { otherUserId }
                        val otherUserAvatar = obj.optString("otherUserAvatar").takeIf { it.isNotBlank() }
                        val restored = obj.optBoolean("restored", false)
                        android.util.Log.d("MehfilSocket", "dm:opened ← roomId=$roomId other=$otherUserName")
                        _dmEvent.tryEmit(DmEvent("opened", fromUserId = otherUserId, fromUserName = otherUserName, fromUserAvatar = otherUserAvatar, roomId = roomId, restored = restored))
                    } catch (_: Exception) {}
                }
                on("dm:sync_pending") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val arr = JSONObject(raw).optJSONArray("pending")
                        val list = mutableListOf<String>()
                        if (arr != null) for (i in 0 until arr.length()) list.add(arr.optString(i))
                        android.util.Log.d("MehfilSocket", "dm:sync_pending ← ${list.size} pending")
                        _dmEvent.tryEmit(DmEvent("sync_pending", pendingList = list))
                    } catch (_: Exception) {}
                }
                on("dm:accepted") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj           = JSONObject(raw)
                        // Server sends otherUserId/otherUserName/roomId on the requester side
                        val otherUserId   = obj.optString("otherUserId").ifBlank { obj.optString("fromUserId") }
                        val otherUserName = obj.optString("otherUserName").ifBlank { otherUserId }
                        val otherUserAvatar = obj.optString("otherUserAvatar").takeIf { it.isNotBlank() }
                        val roomId        = obj.optString("roomId")
                        android.util.Log.d("MehfilSocket", "dm:accepted ← other=$otherUserId name=$otherUserName roomId=$roomId")
                        _dmEvent.tryEmit(DmEvent("accepted", fromUserId = otherUserId, fromUserName = otherUserName, fromUserAvatar = otherUserAvatar, roomId = roomId))
                    } catch (_: Exception) {}
                }
                on("dm:declined") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val fromUserId = JSONObject(raw).optString("fromUserId")
                        _dmEvent.tryEmit(DmEvent("declined", fromUserId = fromUserId))
                    } catch (_: Exception) {}
                }
                on("dm:message") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val fromUserId   = obj.optString("fromUserId")
                        val fromUserName = obj.optString("fromUserName").ifBlank { fromUserId }
                        val fromUserAvatar = obj.optString("fromUserAvatar").takeIf { it.isNotBlank() }
                        val roomId       = obj.optString("roomId")
                        // Server sends "text", fallback to "message" for safety
                        val message = obj.optString("text").ifBlank { obj.optString("message") }
                        val clientMessageId = obj.optString("clientMessageId")
                        android.util.Log.d("MehfilSocket", "dm:message ← from=$fromUserId name=$fromUserName roomId=$roomId text=$message")
                        _dmEvent.tryEmit(DmEvent("message", fromUserId = fromUserId, fromUserName = fromUserName, fromUserAvatar = fromUserAvatar, roomId = roomId, message = message, clientMessageId = clientMessageId))
                    } catch (_: Exception) {}
                }
                on("dm:error") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val msg = obj.optString("message")
                        val code = obj.optString("code")
                        val clientMessageId = obj.optString("clientMessageId")
                        android.util.Log.w("MehfilSocket", "dm:error ← $msg")
                        _dmEvent.tryEmit(DmEvent("error", message = msg, errorCode = code, clientMessageId = clientMessageId))
                    } catch (_: Exception) {}
                }
                on("dm:user_left") {
                    _dmEvent.tryEmit(DmEvent("room_closed", message = context.getString(R.string.mehfil_other_ended_chat)))
                }
                on("dm:user_offline") {
                    _dmEvent.tryEmit(DmEvent("peer_offline"))
                }

                // Live session events
                on("live:message") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val name = obj.optString("name").ifBlank { context.getString(R.string.common_student) }
                        val text = obj.optString("text")
                        val sentAt = obj.optString("sentAt")
                        android.util.Log.d("MehfilSocket", "live:message ← $name: $text")
                        _liveMessage.tryEmit(
                            LiveChatMessage(
                                userId = obj.optString("userId"),
                                name = name,
                                text = text,
                                sentAt = sentAt,
                                isHost = obj.optBoolean("isHost", false),
                            ),
                        )
                    } catch (_: Exception) {}
                }

                on("live:status_changed") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val sessionId = obj.optString("sessionId")
                        val status = obj.optString("status")
                        val embedUrl = obj.optString("youtubeEmbedUrl").takeIf { it.isNotBlank() }
                        val videoId = obj.optString("youtubeVideoId").takeIf { it.isNotBlank() }
                        val recordingId = obj.optString("recordingVideoId").takeIf { it.isNotBlank() }
                        android.util.Log.d("MehfilSocket", "live:status_changed ← sessionId=$sessionId status=$status")
                        _liveStatusChanged.tryEmit(LiveStatusChange(
                            sessionId = sessionId,
                            status = status,
                            youtubeEmbedUrl = embedUrl,
                            youtubeVideoId = videoId,
                            recordingVideoId = recordingId,
                        ))
                    } catch (_: Exception) {}
                }

                on("live:chat_state") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val sessionId = obj.optString("sessionId")
                        val isChatOpen = obj.optBoolean("isChatOpen", false)
                        android.util.Log.d("MehfilSocket", "live:chat_state ← $sessionId open=$isChatOpen")
                        _liveChatState.tryEmit(
                            LiveChatState(
                                sessionId = sessionId,
                                isChatOpen = isChatOpen,
                                cooldownSeconds = obj.optInt("cooldownSeconds", 0),
                            ),
                        )
                    } catch (_: Exception) {}
                }

                on("live:viewers") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val sessionId = obj.optString("sessionId")
                        val count = obj.optInt("count", 0).coerceAtLeast(0)
                        android.util.Log.d("MehfilSocket", "live:viewers ← $sessionId count=$count")
                        _liveViewerCount.tryEmit(LiveViewerCount(sessionId = sessionId, count = count))
                    } catch (_: Exception) {}
                }

                on("live:error") { args ->
                    try {
                        val raw = args.firstOrNull()?.toString() ?: return@on
                        val obj = JSONObject(raw)
                        val msg = obj.optString("message")
                        val code = obj.optString("code").takeIf { it.isNotBlank() }
                        android.util.Log.w("MehfilSocket", "live:error ← [$code] $msg")
                        _liveError.tryEmit(
                            LiveError(
                                message = msg,
                                code = code,
                                retryAfterMs = obj.optLong("retryAfterMs", 0L),
                            ),
                        )
                    } catch (_: Exception) {}
                }

                connect()
            }
            // Ask server for any pending DM requests on (re)connect
            socket?.on(Socket.EVENT_CONNECT) {
                socket?.emit("dm:sync_pending", JSONObject())
            }
        } catch (e: Exception) {
            android.util.Log.e("MehfilSocket", "Socket init failed: ${e.message}")
            disposeSocketLocked()
            _connected.tryEmit(false)
        }
    }

    fun joinRoomAndLoad(room: String, limit: Int = 50) {
        pendingRoom = room
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "joinRoomAndLoad → room=$room")
        s.emit("joinRoom", JSONObject().put("room", room))
        s.emit("loadThoughts", JSONObject().apply {
            put("page", 1)
            put("limit", limit)
            put("room", room)
        })
    }

    fun loadThoughts(room: String, page: Int, limit: Int = 50) {
        val s = socket ?: return
        if (!s.connected()) return
        s.emit("loadThoughts", JSONObject().apply {
            put("page", page)
            put("limit", limit)
            put("room", room)
        })
    }

    fun emitNewThought(content: String, room: String, isAnonymous: Boolean = false): Boolean {
        val s = socket ?: return false
        if (!s.connected()) return false
        s.emit("newThought", JSONObject().apply {
            put("content", content)
            put("room", room)
            put("isAnonymous", isAnonymous)
        })
        return true
    }

    fun emitToggleReaction(thoughtId: String) {
        val s = socket ?: return
        if (!s.connected()) return
        s.emit("toggleReaction", JSONObject().put("thoughtId", thoughtId))
    }

    fun emitDmRequest(targetUserId: String, contextPostId: String = "", contextPreview: String = "") {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "dm:request → toUserId=$targetUserId")
        val payload = JSONObject().put("toUserId", targetUserId)
        if (contextPostId.isNotEmpty()) {
            payload.put("context", JSONObject().apply {
                put("type", "post")
                put("id", contextPostId)
                put("preview", contextPreview.take(60))
            })
        }
        s.emit("dm:request", payload)
    }

    fun emitDmMessage(roomId: String, text: String, clientMessageId: String) {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "dm:message → roomId=$roomId text=$text")
        s.emit("dm:message", JSONObject().apply {
            put("roomId", roomId)
            put("text", text)
            put("clientMessageId", clientMessageId)
        })
    }

    fun emitDmAccept(requestId: String, fromUserId: String = "") {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "dm:accept → requestId=$requestId fromUserId=$fromUserId")
        val payload = JSONObject()
        if (requestId.isNotBlank()) payload.put("requestId", requestId)
        if (fromUserId.isNotBlank()) {
            payload.put("fromUserId", fromUserId)
            payload.put("userId", fromUserId)
        }
        s.emit("dm:accept", payload)
    }

    fun emitDmLeaveRoom(roomId: String) {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "dm:leave_room → roomId=$roomId")
        s.emit("dm:leave_room", JSONObject().put("roomId", roomId))
    }

    fun emitDmDecline(requestId: String, fromUserId: String = "") {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "dm:decline → requestId=$requestId fromUserId=$fromUserId")
        val payload = JSONObject()
        if (requestId.isNotBlank()) payload.put("requestId", requestId)
        if (fromUserId.isNotBlank()) {
            payload.put("fromUserId", fromUserId)
            payload.put("userId", fromUserId)
        }
        s.emit("dm:decline", payload)
    }

    fun emitLiveJoin(sessionId: String) {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "live:join → sessionId=$sessionId")
        s.emit("live:join", JSONObject().put("sessionId", sessionId))
    }

    fun emitLiveMessage(sessionId: String, name: String, text: String) {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "live:message → sessionId=$sessionId name=$name")
        s.emit("live:message", JSONObject().apply {
            put("sessionId", sessionId)
            put("name", name)
            put("text", text)
        })
    }

    fun emitLiveLeave(sessionId: String) {
        val s = socket ?: return
        if (!s.connected()) return
        android.util.Log.d("MehfilSocket", "live:leave → sessionId=$sessionId")
        s.emit("live:leave", JSONObject().put("sessionId", sessionId))
    }

    fun isConnected() = socket?.connected() == true

    @Synchronized
    fun disconnect() {
        android.util.Log.d("MehfilSocket", "disconnect()")
        disposeSocketLocked()
        _connected.tryEmit(false)
    }

    private fun disposeSocketLocked() {
        socket?.off()
        socket?.disconnect()
        socket = null
        activeUserId = null
    }
}
