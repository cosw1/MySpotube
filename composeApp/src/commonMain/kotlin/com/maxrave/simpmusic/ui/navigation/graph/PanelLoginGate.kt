package com.maxrave.simpmusic.ui.navigation.graph

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.*
import java.io.File
import kotlin.random.Random

private fun getSafeDir(): File {
    val pkgs = listOf("com.maxrave.simpmusic", "com.maxrave.simpmusic.dev", "com.maxrave.simpmusic.debug")
    for (p in pkgs) {
        for (b in listOf("/data/user/0", "/data/data")) {
            val d = File("$b/$p/files")
            if (d.exists() || d.mkdirs()) return d
        }
    }
    return File(System.getProperty("java.io.tmpdir") ?: ".")
}
private fun getOld(ctx: Any?): File {
    try {
        val m = ctx?.javaClass?.getMethod("getFilesDir")
        val dir = m?.invoke(ctx) as? File
        if (dir != null) return dir
    } catch (_: Exception) {}
    return File(System.getProperty("user.home") ?: ".")
}
private fun sFileOld(): File {
    val andDir = File("/data/data/com.maxrave.simpmusic/files")
    if (andDir.exists() || andDir.mkdirs()) return File(andDir, "myspotube_auth.dat")
    val andDev = File("/data/data/com.maxrave.simpmusic.dev/files")
    if (andDev.exists() || andDev.mkdirs()) return File(andDev, "myspotube_auth.dat")
    return File(System.getProperty("user.home") ?: ".", ".myspotube_auth")
}
private fun getVal(j: String, k: String) = Regex("\"$k\"\\s*:\\s*\"([^\"]+)\"").find(j)?.groupValues?.get(1)

@Composable
fun PanelLoginGate(content: @Composable () -> Unit) {
    val authFile = remember { File(getSafeDir(), "myspotube_active.dat") }
    val saved = remember { runCatching { authFile.readText().trim().split("|") }.getOrNull() }
    var unlocked by remember { mutableStateOf(saved != null && saved.size >= 2 && saved[0].isNotBlank()) }
    var code by remember { mutableStateOf(saved?.getOrNull(0) ?: "") }
    val devId = remember { saved?.getOrNull(1) ?: ("dev_" + Random.nextLong(100000000L, 999999999L)) }
    var expAt by remember { mutableStateOf(saved?.getOrNull(2) ?: "") }
    var banner by remember { mutableStateOf(unlocked) }
    var err by remember { mutableStateOf<String?>(null) }
    var load by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val client = remember { HttpClient(CIO) }
    val api = "https://myspotube.coswbo.com/panel/api/check_code.php"

    LaunchedEffect(unlocked) {
        while (unlocked && code.isNotEmpty()) {
            try {
                val res = client.post(api) {
                    contentType(ContentType.Application.FormUrlEncoded)
                    setBody("code=${code.trim()}&device_id=$devId&action=ping")
                }.bodyAsText()
                if (res.contains("\"ok\":true") || res.contains("\"ok\": true")) {
                    val ne = getVal(res, "expires_at")
                    if (!ne.isNullOrBlank() && ne != expAt) {
                        expAt = ne; banner = true
                        runCatching { authFile.writeText("${code.trim()}|$devId|$expAt") }
                    }
                } else if (res.contains("\"ok\":false") || res.contains("\"ok\": false")) {
                    runCatching { authFile.delete() }
                    err = if (res.contains("expired")) "Fecha vencida ($expAt). Renueve su código" else "Código vencido o bloqueado desde el panel"
                    unlocked = false
                }
            } catch (_: Exception) {}
            delay(60_000L)
        }
    }
    LaunchedEffect(banner, expAt) { if (banner) { delay(300_000L); banner = false } }

    if (unlocked) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (banner && expAt.isNotBlank()) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 36.dp).background(Color(0xE6111914), RoundedCornerShape(20.dp)).border(1.dp, Color(0xFF1ED760), RoundedCornerShape(20.dp)).padding(16.dp, 6.dp)) {
                    Text("Spotube Premium • Vence: $expAt", color = Color(0xFF1ED760), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val pulse by rememberInfiniteTransition().animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1200), RepeatMode.Reverse))
    val shake = remember { Animatable(0f) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0F0C)), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 380.dp).padding(24.dp).offset(x = shake.value.dp).border(1.5.dp, Brush.verticalGradient(listOf(Color(0xFF1ED760), Color(0xFF0D4A22))), RoundedCornerShape(24.dp)).background(Color(0xFF111914), RoundedCornerShape(24.dp)).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).scale(pulse).clip(CircleShape).background(Color(0xFF1ED760)), contentAlignment = Alignment.Center) {
                Text("≡", color = Color(0xFF0A0F0C), fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(16.dp))
            Text("Spotube Premium", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Digite su código", color = Color(0xFFB3B3B3), fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = code, onValueChange = { code = it; err = null }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF1ED760), unfocusedBorderColor = Color(0xFF284D35), focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color(0xFF1ED760)))
            if (err != null) { Spacer(Modifier.height(10.dp)); Text(err!!, color = Color(0xFFFF4B4B), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    if (code.isBlank() || load) return@Button
                    scope.launch {
                        load = true
                        try {
                            val res = client.post(api) { contentType(ContentType.Application.FormUrlEncoded); setBody("code=${code.trim()}&device_id=$devId&action=login") }.bodyAsText()
                            if (res.contains("\"ok\":true") || res.contains("\"ok\": true")) {
                                expAt = getVal(res, "expires_at") ?: "Activo"
                                runCatching { authFile.writeText("${code.trim()}|$devId|$expAt") }
                                banner = true; unlocked = true
                            } else {
                                err = when {
                                    res.contains("limit") -> "Límite de 5 dispositivos alcanzado"
                                    res.contains("expired") -> "Su código ha vencido"
                                    else -> "Código inválido o bloqueado"
                                }
                                repeat(4) { shake.animateTo(if (it % 2 == 0) 10f else -10f, tween(55)) }; shake.animateTo(0f)
                            }
                        } catch (_: Exception) { err = "Sin conexión al servidor" }
                        load = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1ED760)), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(if (load) "VERIFICANDO..." else "CONECTAR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }
}
