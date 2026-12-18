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

private fun sessionFile(): File = File(System.getProperty("user.home") ?: "/data/data/com.maxrave.simpmusic/files", ".myspotube_auth")
private fun extractField(json: String, key: String): String? = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)

@Composable
fun PanelLoginGate(content: @Composable () -> Unit) {
    val saved = remember { runCatching { sessionFile().readText().split("|") }.getOrNull() }
    var unlocked by remember { mutableStateOf(saved != null && saved.size >= 2) }
    var code by remember { mutableStateOf(saved?.getOrNull(0) ?: "") }
    val devId = remember { saved?.getOrNull(1) ?: ("dev_" + Random.nextLong(100000000L, 999999999L)) }
    var expiresAt by remember { mutableStateOf(saved?.getOrNull(2) ?: "") }
    var showBanner by remember { mutableStateOf(unlocked) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val client = remember { HttpClient(CIO) }
    val api = "https://myspotube.coswbo.com/panel/api/check_code.php"

    LaunchedEffect(unlocked) {
        if (unlocked && code.isNotEmpty()) {
            launch {
                while (unlocked) {
                    try {
                        val res = client.post(api) {
                            contentType(ContentType.Application.FormUrlEncoded)
                            setBody("code=${code.trim()}&device_id=$devId&action=ping")
                        }.bodyAsText()
                        if (res.contains("\"ok\":true") || res.contains("\"ok\": true")) {
                            val newExp = extractField(res, "expires_at")
                            if (!newExp.isNullOrBlank()) {
                                if (newExp != expiresAt) { expiresAt = newExp; showBanner = true }
                                runCatching { sessionFile().parentFile?.mkdirs(); sessionFile().writeText("${code.trim()}|$devId|$expiresAt") }
                            }
                        } else if (res.contains("\"ok\":false") || res.contains("\"ok\": false")) {
                            runCatching { sessionFile().delete() }
                            errorMsg = "Tu suscripción venció o fue desactivada"
                            unlocked = false
                        }
                    } catch (_: Exception) {}
                    delay(120_000L)
                }
            }
        }
    }

    LaunchedEffect(showBanner, expiresAt) {
        if (showBanner) { delay(300_000L); showBanner = false }
    }
    if (unlocked) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (showBanner && expiresAt.isNotBlank()) {
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = 36.dp)
                        .background(Color(0xE6111914), RoundedCornerShape(20.dp))
                        .border(1.dp, Color(0xFF1ED760), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("Spotube Premium • Vence: $expiresAt", color = Color(0xFF1ED760), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val pulse by rememberInfiniteTransition().animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1200), RepeatMode.Reverse))
    val shake = remember { Animatable(0f) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0F0C)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 380.dp).padding(24.dp).offset(x = shake.value.dp)
                .border(1.5.dp, Brush.verticalGradient(listOf(Color(0xFF1ED760), Color(0xFF0D4A22))), RoundedCornerShape(24.dp))
                .background(Color(0xFF111914), RoundedCornerShape(24.dp)).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(84.dp).scale(pulse).clip(CircleShape).background(Color(0xFF1ED760)), contentAlignment = Alignment.Center) {
                Text("≡", color = Color(0xFF0A0F0C), fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(16.dp))
            Text("Spotube Premium", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(if (expiresAt.isNotBlank()) "Último vencimiento: $expiresAt" else "Digite su código", color = Color(0xFFB3B3B3), fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = code, onValueChange = { code = it; errorMsg = null }, singleLine = true,
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF1ED760), unfocusedBorderColor = Color(0xFF284D35),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color(0xFF1ED760)
                )
            )
            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMsg!!, color = Color(0xFFFF4B4B), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    if (code.isBlank() || loading) return@Button
                    scope.launch {
                        loading = true
                        try {
                            val res = client.post(api) {
                                contentType(ContentType.Application.FormUrlEncoded)
                                setBody("code=${code.trim()}&device_id=$devId&action=login")
                            }.bodyAsText()
                            if (res.contains("\"ok\":true") || res.contains("\"ok\": true")) {
                                val exp = extractField(res, "expires_at") ?: "Activo"
                                expiresAt = exp
                                runCatching { sessionFile().parentFile?.mkdirs(); sessionFile().writeText("${code.trim()}|$devId|$exp") }
                                showBanner = true
                                unlocked = true
                            } else {
                                errorMsg = if (res.contains("limit")) "Límite de 5 dispositivos alcanzado" else "Código inválido o vencido"
                                repeat(4) { shake.animateTo(if (it % 2 == 0) 10f else -10f, tween(55)) }; shake.animateTo(0f)
                            }
                        } catch (_: Exception) { errorMsg = "Sin conexión al servidor" }
                        loading = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1ED760)),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (loading) "VERIFICANDO..." else "CONECTAR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
