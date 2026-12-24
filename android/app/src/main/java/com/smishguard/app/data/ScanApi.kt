package com.smishguard.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Talks to server.py on your PC. Throws IOException when the server can't be reached. */
object ScanApi {
    suspend fun checkLink(baseUrl: String, url: String): JSONObject = withContext(Dispatchers.IO) {
        val conn = open(baseUrl, "/scan-link").apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            doOutput = true
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(JSONObject().put("url", url).toString().toByteArray()) }
            val stream = if (conn.responseCode == 400) conn.errorStream else conn.inputStream
            JSONObject(stream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    suspend fun scan(baseUrl: String, text: String): ScanResult = withContext(Dispatchers.IO) {
        val conn = open(baseUrl, "/scan").apply {
            requestMethod = "POST"
            doOutput = true
            readTimeout = 30_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(JSONObject().put("text", text).toString().toByteArray()) }
            if (conn.responseCode != 200) throw IOException("Server returned ${conn.responseCode}")
            ScanResult.fromJson(conn.inputStream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }

    /** Returns the server's one-line description, e.g. "AI active: 3 traditional + 4 neural models". */
    suspend fun health(baseUrl: String): String = withContext(Dispatchers.IO) {
        val conn = open(baseUrl, "/health").apply { requestMethod = "GET"; readTimeout = 10_000 }
        try {
            if (conn.responseCode != 200) throw IOException("Server returned ${conn.responseCode}")
            JSONObject(conn.inputStream.bufferedReader().readText()).optString("detail", "Connected").replace("ML active", "AI active")
        } finally {
            conn.disconnect()
        }
    }

    /** Community totals from the server's /stats endpoint. */
    suspend fun stats(baseUrl: String): GlobalStats = withContext(Dispatchers.IO) {
        val conn = open(baseUrl, "/stats").apply { requestMethod = "GET"; readTimeout = 10_000 }
        try {
            if (conn.responseCode != 200) throw IOException("Server returned ${conn.responseCode}")
            GlobalStats.fromJson(conn.inputStream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }

    private fun open(baseUrl: String, path: String): HttpURLConnection {
        val conn = URL(baseUrl.trim().trimEnd('/') + path).openConnection() as HttpURLConnection
        conn.connectTimeout = 5_000
        return conn
    }
}
