package com.riven.amethyst

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class LocalHttpServer(private val context: Context, private val token: String, private val onReady: (Int) -> Unit) {
    private val TAG = "LocalHttpServer"
    private var serverSocket: ServerSocket? = null
    private var port = 0
    private var running = false
    private val executor = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(Dispatchers.IO)

    fun start() {
        scope.launch {
            try {
                serverSocket = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress("127.0.0.1", 0)) }
                port = serverSocket!!.localPort
                running = true
                Log.i(TAG, "Server started on port $port")
                Handler(Looper.getMainLooper()).post { onReady(port) }
                while (running && serverSocket != null && !serverSocket!!.isClosed) {
                    try {
                        val client = serverSocket!!.accept()
                        executor.execute { handleClient(client) }
                    } catch (e: Exception) { if (running) Log.e(TAG, "Accept error", e) }
                }
            } catch (e: Exception) { Log.e(TAG, "Server start failed", e) }
        }
    }

    fun stop() { running = false; try { serverSocket?.close() } catch (e: Exception) { Log.e(TAG, "Error stopping server", e) }; executor.shutdown() }
    fun getPort() = port
    fun getToken() = token

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.setSoTimeout(5000)
            val input = client.getInputStream()
            val output = client.getOutputStream()
            val request = readRequest(input) ?: return
            val response = routeRequest(request)
            writeResponse(output, response)
        }
    }

    private data class HttpRequest(val method: String, val path: String, val headers: Map<String, String>, val body: String?, val query: Map<String, String>)
    private data class HttpResponse(val status: Int, val headers: Map<String, String>, val body: ByteArray)

    private fun readRequest(input: java.io.InputStream): HttpRequest? {
        val reader = java.io.BufferedReader(java.io.InputStreamReader(input, StandardCharsets.UTF_8))
        val requestLine = reader.readLine() ?: return null
        val parts = requestLine.split(" ")
        if (parts.size < 3) return null
        val method = parts[0]
        val fullPath = parts[1]
        val (path, queryString) = fullPath.split("?", limit = 2).let { (it.first(), it.getOrElse(1) { "" }) }
        val query = parseQuery(queryString)
        val headers = mutableMapOf<String, String>()
        var line: String
        while (true) {
            line = reader.readLine()
            if (line == null || line.isEmpty()) break
            val idx = line.indexOf(':')
            if (idx > 0) headers[line.substring(0, idx).lowercase()] = line.substring(idx + 1).trim()
        }
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        var body: String? = null
        if (contentLength > 0) {
            val bodyBytes = ByteArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val n = input.read(bodyBytes, read, contentLength - read)
                if (n <= 0) break
                read += n
            }
            body = String(bodyBytes, 0, read, StandardCharsets.UTF_8)
        }
        return HttpRequest(method, path, headers, body, query)
    }

    private fun parseQuery(qs: String): Map<String, String> = qs.split("&").filter { it.isNotEmpty() }
        .associate { val p = it.split("=", limit = 2); p[0] to p.getOrElse(1) { "" } }
        .mapValues { (_, v) -> Uri.decode(v) }

    private fun routeRequest(request: HttpRequest): HttpResponse {
        return try {
            if (request.path.startsWith("/api/") && request.headers["x-riven-token"] != token) {
                return HttpResponse(403, mapOf(), "{\"error\": \"Unauthorized\"}".toByteArray())
            }
            when {
                request.path == "/" -> serveIndex()
                request.path == "/api/state" -> apiState()
                request.path == "/api/instances" -> apiInstances(request)
                request.path.startsWith("/api/instances/") -> apiInstance(request)
                request.path == "/api/account" -> apiAccount()
                request.path == "/api/versions" -> apiVersions()
                request.path == "/api/forge/supported" -> apiForgeSupported()
                request.path.startsWith("/api/") -> HttpResponse(404, mapOf("Content-Type" to "application/json"), "{\"error\": \"Not found\"}".toByteArray())
                request.path.startsWith("/skin/") -> HttpResponse(404, mapOf(), "".toByteArray())
                request.path.startsWith("/instance-icon/") -> HttpResponse(404, mapOf(), "".toByteArray())
                request.path == "/favicon.ico" -> serveFavicon()
                else -> serveStaticFile(request)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Request error: ${request.method} ${request.path}", e)
            HttpResponse(500, mapOf("Content-Type" to "application/json"), "{\"error\": \"Internal server error\"}".toByteArray())
        }
    }

    private fun serveIndex(): HttpResponse {
        val html = context.assets.open("web/index.html").bufferedReader().use { it.readText() }.replace("__RIVEN_TOKEN__", token)
        return HttpResponse(200, mapOf("Content-Type" to "text/html; charset=utf-8"), html.toByteArray(StandardCharsets.UTF_8))
    }

    private fun serveStaticFile(request: HttpRequest): HttpResponse {
        val path = request.path.removePrefix("/")
        return try {
            val bytes = context.assets.open("web/$path").readBytes()
            HttpResponse(200, mapOf("Content-Type" to getMimeType(path)), bytes)
        } catch (e: Exception) { HttpResponse(404, mapOf("Content-Type" to "application/json"), "{\"error\": \"Not found\"}".toByteArray()) }
    }

    private fun getMimeType(path: String): String = when {
        path.endsWith(".html") -> "text/html; charset=utf-8"
        path.endsWith(".js") -> "application/javascript; charset=utf-8"
        path.endsWith(".css") -> "text/css; charset=utf-8"
        path.endsWith(".json") -> "application/json; charset=utf-8"
        path.endsWith(".png") -> "image/png"
        path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".ico") -> "image/x-icon"
        path.endsWith(".woff2") -> "font/woff2"
        else -> "application/octet-stream"
    }

    private fun apiState(): HttpResponse {
        val account = RivenApplication.getInstance().accountRepository.getPrimary()
        val json = JsonObject(mapOf(
            "status" to JsonPrimitive("Ready"), "progress" to JsonPrimitive(0.0), "preparing" to JsonPrimitive(null),
            "running" to JsonArray(emptyList()), "account" to JsonObject(mapOf(
                "has_session" to JsonPrimitive(account != null), "name" to JsonPrimitive(account?.username ?: "Player"),
                "mode" to JsonPrimitive(account?.type ?: "offline"), "offline_name" to JsonPrimitive(account?.username ?: "Player")
            )),
            "theme" to JsonPrimitive("aqua"), "accent" to JsonPrimitive("#22d3ee"), "lang" to JsonPrimitive("tr"),
            "game_theme" to JsonPrimitive("auto"), "ui_accent" to JsonPrimitive("#22d3ee"),
            "ui_glass" to JsonPrimitive(62), "ui_hud" to JsonPrimitive(true),
            "update" to JsonObject(mapOf("state" to JsonPrimitive("idle"))),
            "app_version" to JsonPrimitive("1.0.0"), "mobile" to JsonPrimitive(true), "crash" to JsonPrimitive(null)
        ))
        return HttpResponse(200, mapOf("Content-Type" to "application/json"), json.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun apiInstances(request: HttpRequest): HttpResponse = when (request.method) {
        "GET" -> HttpResponse(200, mapOf("Content-Type" to "application/json"), JsonObject(mapOf("instances" to JsonArray(emptyList()))).toString().toByteArray(StandardCharsets.UTF_8))
        "POST" -> HttpResponse(200, mapOf("Content-Type" to "application/json"), "{\"instance\":{}}".toByteArray())
        else -> HttpResponse(405, mapOf(), "".toByteArray())
    }

    private fun apiInstance(request: HttpRequest): HttpResponse = HttpResponse(404, mapOf(), "".toByteArray())
    private fun apiAccount(): HttpResponse {
        val account = RivenApplication.getInstance().accountRepository.getPrimary()
        val json = account?.let { JsonObject(mapOf("has_session" to JsonPrimitive(true), "name" to JsonPrimitive(it.username), "mode" to JsonPrimitive(it.type), "offline_name" to JsonPrimitive(it.username), "client_id" to JsonPrimitive(""), "client_id_baked" to JsonPrimitive(false), "keyring" to JsonPrimitive(true))) }
            ?: JsonObject(mapOf("has_session" to JsonPrimitive(false), "name" to JsonPrimitive("Player"), "mode" to JsonPrimitive("offline"), "offline_name" to JsonPrimitive("Player"), "client_id" to JsonPrimitive(""), "client_id_baked" to JsonPrimitive(false), "keyring" to JsonPrimitive(true)))
        return HttpResponse(200, mapOf("Content-Type" to "application/json"), json.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun apiVersions(): HttpResponse {
        val versions = listOf("1.21.11", "1.21.10", "1.21.9", "1.21.8", "1.21.7", "1.21.6", "1.21.5", "1.21.4", "1.21.3", "1.21.2", "1.21.1", "1.21", "1.20.6", "1.20.4", "1.20.1", "1.20", "1.19.4", "1.19.2", "1.18.2", "1.17.1", "1.16.5", "1.12.2")
        val json = JsonObject(mapOf("versions" to JsonArray(versions.map { JsonPrimitive(it) }), "default" to JsonPrimitive("1.21.11")))
        return HttpResponse(200, mapOf("Content-Type" to "application/json"), json.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun apiForgeSupported(): HttpResponse {
        val versions = listOf("1.21.11", "1.21.10", "1.21.9", "1.21.8", "1.21.7", "1.21.6", "1.21.5", "1.21.4", "1.21.3", "1.21.2", "1.21.1", "1.21", "1.20.6", "1.20.4", "1.20.1", "1.20", "1.19.4", "1.19.2", "1.18.2", "1.17.1", "1.16.5")
        val json = JsonObject(mapOf("versions" to JsonArray(versions.map { JsonPrimitive(it) })))
        return HttpResponse(200, mapOf("Content-Type" to "application/json"), json.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun serveFavicon(): HttpResponse = try {
        HttpResponse(200, mapOf("Content-Type" to "image/png"), context.assets.open("web/favicon-512.png").readBytes())
    } catch (e: Exception) { HttpResponse(404, mapOf(), "".toByteArray()) }

    private fun writeResponse(output: OutputStream, response: HttpResponse) {
        val statusLine = "HTTP/1.1 ${response.status} ${getStatusText(response.status)}\r\n"
        val headers = response.headers.toMutableMap().apply { put("Content-Length", response.body.size.toString()); put("Connection", "close"); put("X-Content-Type-Options", "nosniff") }
        val headerString = headers.entries.joinToString("\r\n") { "${it.key}: ${it.value}" }
        output.write("$statusLine$headerString\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        output.write(response.body); output.flush()
    }

    private fun getStatusText(code: Int): String = when (code) {
        200 -> "OK"; 206 -> "Partial Content"; 301 -> "Moved Permanently"; 302 -> "Found"; 304 -> "Not Modified"
        400 -> "Bad Request"; 401 -> "Unauthorized"; 403 -> "Forbidden"; 404 -> "Not Found"; 405 -> "Method Not Allowed"
        413 -> "Payload Too Large"; 416 -> "Range Not Satisfiable"; 500 -> "Internal Server Error"; 502 -> "Bad Gateway"; 503 -> "Service Unavailable"
        else -> "Unknown"
    }
}