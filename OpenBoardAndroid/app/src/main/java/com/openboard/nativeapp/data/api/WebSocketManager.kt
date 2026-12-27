package com.openboard.nativeapp.data.api

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.gson.Gson
import com.openboard.nativeapp.data.local.SessionManager
import com.openboard.nativeapp.data.model.WsMessage
import okhttp3.*

/**
 * WebSocket 管理器，处理长连接生命周期、心跳与重连
 */
object WebSocketManager {
    private const val TAG = "WebSocketManager"
    private val client = OkHttpClient.Builder()
        .pingInterval(30, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private var webSocket: WebSocket? = null
    
    interface WsListener {
        fun onMessage(msg: WsMessage)
    }

    private val listeners = mutableListOf<WsListener>()
    var isConnected = false
    private val handler = Handler(Looper.getMainLooper())
    private val reconnectRunnable = Runnable { connect() }

    /** 手动断开（退出登录 / 切服务器）后不再自动重连 */
    @Volatile private var manualClosed = false
    @Volatile private var reconnectAttempt = 0

    fun addListener(l: WsListener) {
        synchronized(listeners) {
            if (!listeners.contains(l)) listeners.add(l)
        }
    }

    fun removeListener(l: WsListener) {
        synchronized(listeners) {
            listeners.remove(l)
        }
    }

    fun connect() {
        val token = SessionManager.token
        if (token.isNullOrEmpty()) {
            Log.w(TAG, "No token found, skipping WS connection")
            return
        }

        closeSocket()
        manualClosed = false

        val baseUrl = RetrofitClient.getBaseUrl()
        val wsUrl = when {
            baseUrl.startsWith("https://") -> baseUrl.replace("https://", "wss://")
            baseUrl.startsWith("http://") -> baseUrl.replace("http://", "ws://")
            else -> "ws://$baseUrl"
        } + "ws/$token"

        Log.d(TAG, "Connecting to WebSocket: $wsUrl")
        val request = Request.Builder().url(wsUrl).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (WebSocketManager.webSocket !== webSocket) return
                Log.d(TAG, "WebSocket connection opened")
                isConnected = true
                reconnectAttempt = 0
                handler.removeCallbacks(reconnectRunnable)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d(TAG, "Received message: $text")
                try {
                    val msg = gson.fromJson(text, WsMessage::class.java)
                    synchronized(listeners) {
                        for (l in listeners) {
                            l.onMessage(msg)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing WS message: ${e.message}")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (WebSocketManager.webSocket !== webSocket) return
                Log.d(TAG, "WebSocket connection closed: $reason")
                isConnected = false
                triggerReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (WebSocketManager.webSocket !== webSocket) return
                Log.e(TAG, "WebSocket failure: ${t.message}")
                isConnected = false
                triggerReconnect()
            }
        })
    }

    fun send(json: String) {
        webSocket?.send(json)
    }

    fun disconnect() {
        manualClosed = true
        reconnectAttempt = 0
        closeSocket()
    }

    /**
     * 只关连接，不动 reconnectAttempt。
     * 之前 connect() 直接调 disconnect()，而 disconnect() 会把计数清零，
     * 于是每次重连都把退避打回 2 秒 —— 指数退避形同虚设，弱网下每 2 秒敲一次服务器。
     */
    private fun closeSocket() {
        handler.removeCallbacks(reconnectRunnable)
        webSocket?.close(1000, "Normal closure")
        webSocket = null
        isConnected = false
    }

    /**
     * 断线重连调度：全局只保留一个待执行的 runnable，并按 2s→4s→8s→16s→30s 退避。
     * 原先固定 5 秒无限重试，弱网下会持续打服务器；手动断开后也必须彻底停下。
     */
    private fun triggerReconnect() {
        if (manualClosed) return
        if (SessionManager.token.isNullOrEmpty()) return
        handler.removeCallbacks(reconnectRunnable)
        val delay = minOf(30_000L, 2_000L shl minOf(reconnectAttempt, 4))
        reconnectAttempt++
        Log.d(TAG, "Reconnect in ${delay}ms (attempt $reconnectAttempt)")
        handler.postDelayed(reconnectRunnable, delay)
    }
}
