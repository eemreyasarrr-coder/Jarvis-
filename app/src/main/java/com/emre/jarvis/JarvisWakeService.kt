package com.emre.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import android.os.Bundle
import android.util.Log
import java.util.Locale

class JarvisWakeService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private var running = false
    private val channelId = "jarvis_wake_channel"

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(71, notification("Hey Jarvis dinleme servisi açık"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        beginListening()
        return START_STICKY
    }

    private fun beginListening() {
        if (!running) return
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { if (running) beginListening() }
                override fun onResults(results: Bundle?) {
                    val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (heard.lowercase(Locale("tr", "TR")).contains("hey jarvis")) {
                        val launch = packageManager.getLaunchIntentForPackage(packageName)
                        val pending = launch?.let { PendingIntent.getActivity(this@JarvisWakeService, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
                        val n = NotificationCompat.Builder(this@JarvisWakeService, channelId)
                            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                            .setContentTitle("JARVIS seni duydu")
                            .setContentText("Asistanı açmak için dokun.")
                            .setContentIntent(pending).setAutoCancel(true).build()
                        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(72, n)
                    }
                    if (running) beginListening()
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer?.startListening(i)
        } catch (e: Exception) {
            Log.e("JarvisWake", "Speech recognition could not start", e)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "JARVIS arka plan dinleme", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun notification(text: String): Notification =
        NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS AI").setContentText(text).setOngoing(true).build()

    override fun onDestroy() {
        running = false
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
