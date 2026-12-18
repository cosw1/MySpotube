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
import kotlin.random.Random

@Composable
fun PanelLoginGate(content: @Composable () -> Unit) {
    var unlocked by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val devId = remember { "dev_" + Random.nextLong(100000000L, 999999999L) }
    val scope = rememberCoroutineScope()
    val client = remember { HttpClient(CIO) }
    val api = "https://myspotube.coswbo.com/panel/api/check_code.php"

    LaunchedEffect(unlocked, code) {
        while (unlocked && code.isNotEmpty()) {
            delay(120_000L)
            try {
                client.post(api) {
                    contentType(ContentType.Application.FormUrlEncoded)
                    setBody("code=${code.trim()}&device_id=$devId&action=ping")
                }
            } catch (_: Exception) {}
        }
    }
    if (unlocked) { content(); return }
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
            Text("Digite su código", color = Color(0xFFB3B3B3), fontSize = 15.sp)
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
                                unlocked = true
                            } else {
                                errorMsg = if (res.contains("limit")) "Límite de 5 dispositivos alcanzado" else "Código inválido o vencido"
                                repeat(4) { shake.animateTo(if (it % 2 == 0) 10f else -10f, tween(55)) }; shake.animateTo(0f)
                            }
                        } catch (_: Exception) {
                            errorMsg = "Sin conexión al servidor"
                        }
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
