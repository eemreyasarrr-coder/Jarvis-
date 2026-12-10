package com.emre.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { JarvisScreen(::speak, ::handleLocalCommand, ::startWakeService, ::stopWakeService, ::askBackend) }
    }
    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.language = Locale("tr", "TR") }
    private fun speak(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }

    private fun handleLocalCommand(raw: String): String? {
        val c = raw.lowercase(Locale("tr", "TR"))
        return when {
            c.contains("saat") -> "Şu an saat " + SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date())
            c.contains("tarih") -> "Bugünün tarihi " + SimpleDateFormat("d MMMM yyyy, EEEE", Locale("tr", "TR")).format(Date())
            c.contains("ayarlar") -> { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); "Telefon ayarlarını açıyorum." }
            c.contains("youtube") -> { openApp("com.google.android.youtube"); "YouTube'u açıyorum." }
            c.contains("chrome") || c.contains("internet") -> { openApp("com.android.chrome"); "Tarayıcıyı açıyorum." }
            else -> null
        }
    }
    private fun openApp(pkg: String) { packageManager.getLaunchIntentForPackage(pkg)?.let(::startActivity) }

    private fun startWakeService() {
        val i = Intent(this, JarvisWakeService::class.java)
        ContextCompat.startForegroundService(this, i)
    }
    private fun stopWakeService() { stopService(Intent(this, JarvisWakeService::class.java)) }

    private suspend fun askBackend(baseUrl: String, appToken: String, prompt: String): String =
        withContext(Dispatchers.IO) {
            val endpoint = baseUrl.trimEnd('/') + "/chat"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection)
            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 20000
                conn.readTimeout = 60000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                if (appToken.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $appToken")
                val body = JSONObject().put("message", prompt).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val text = stream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception("Sunucu hatası ${conn.responseCode}: $text")
                JSONObject(text).optString("reply", "Yanıt alınamadı.")
            } finally { conn.disconnect() }
        }

    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}

@Composable
fun JarvisScreen(
    speak: (String) -> Unit,
    localCommand: (String) -> String?,
    startWake: () -> Unit,
    stopWake: () -> Unit,
    askAI: suspend (String, String, String) -> String
) {
    var status by remember { mutableStateOf("SİSTEM HAZIR") }
    var transcript by remember { mutableStateOf("Merhaba. Ben JARVIS.") }
    var backend by remember { mutableStateOf("") }
    var appToken by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var wakeOn by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            transcript = "Sen: $spoken"
            val local = localCommand(spoken)
            if (local != null) { transcript += "\n\nJARVIS: $local"; speak(local) }
            else if (backend.isNotBlank()) {
                busy = true; status = "YAPAY ZEKÂ DÜŞÜNÜYOR"
                scope.launch {
                    try { val answer = askAI(backend, appToken, spoken); transcript += "\n\nJARVIS: $answer"; speak(answer); status = "ÇEVRİM İÇİ" }
                    catch (e: Exception) { transcript += "\n\nBağlantı hatası: ${e.message}"; status = "BAĞLANTI HATASI" }
                    finally { busy = false }
                }
            } else { transcript += "\n\nJARVIS: Önce AI sunucu adresini ayarlamalısın."; speak("Önce yapay zekâ sunucu adresini ayarlamalısın.") }
        } else status = "KONUŞMA ALGILANAMADI"
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchSpeech(speechLauncher) else { status = "MİKROFON İZNİ GEREKLİ" }
    }
    val bg = Brush.verticalGradient(listOf(Color(0xFF071522), Color(0xFF02070D), Color(0xFF061B2B)))
    Column(Modifier.fillMaxSize().background(bg).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("J.A.R.V.I.S", color = Color(0xFF66D9FF), fontSize = 27.sp, fontWeight = FontWeight.Light, letterSpacing = 5.sp)
        Text("PERSONAL AI SYSTEM", color = Color(0xFF4A91B0), fontSize = 10.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(8.dp))
        Text(status, color = Color(0xFF73DFFF), fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(18.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(185.dp)) {
            Box(Modifier.size(180.dp).border(1.dp, Color(0xFF1C779B), CircleShape))
            Box(Modifier.size(150.dp).border(2.dp, Color(0xFF155477), CircleShape))
            Box(Modifier.size(116.dp).background(Brush.radialGradient(listOf(Color(0xFF1B7196), Color(0xFF06121E))), CircleShape).border(2.dp, Color(0xFF6ADFFF), CircleShape), contentAlignment = Alignment.Center) {
                Text("J", color = Color(0xFFB6F0FF), fontSize = 58.sp, fontWeight = FontWeight.ExtraLight)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(transcript, color = Color(0xFFC7EAF5), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f).fillMaxWidth())
        OutlinedTextField(backend, { backend = it }, label = { Text("AI sunucu adresi (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(appToken, { appToken = it }, label = { Text("Uygulama erişim anahtarı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) launchSpeech(speechLauncher)
            else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D5877))) {
            Text(if (busy) "JARVIS DÜŞÜNÜYOR..." else "🎙  JARVIS İLE KONUŞ", color = Color.White, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                if (!wakeOn) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startWake(); wakeOn = true; status = "UYANDIRMA SERVİSİ AÇIK"
                    } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else { stopWake(); wakeOn = false; status = "UYANDIRMA KAPALI" }
            }, modifier = Modifier.weight(1f)) { Text(if (wakeOn) "Hey Jarvis: Kapat" else "Hey Jarvis: Aç") }
        }
        Text("Arka plan dinleme deneysel; Android bildirim ve mikrofon servisi gerekir.", color = Color(0xFF64899A), fontSize = 9.sp)
    }
}

private fun launchSpeech(launcher: androidx.activity.result.ActivityResultLauncher<Intent>) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "JARVIS sizi dinliyor...")
    }
    launcher.launch(intent)
}
