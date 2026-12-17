package ir.mehrdad32.jobber.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import ir.mehrdad32.jobber.domain.TranslatedJob
import ir.mehrdad32.jobber.domain.needsEnglishTranslation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class JobTranslator(context: Context) {
    private val prefs = context.getSharedPreferences("jobber_translation_v1", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val lazyClient = lazy {
        Translation.getClient(TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.PERSIAN).build())
    }
    private val client by lazyClient
    private var initialized = false

    suspend fun translate(title: String, description: String, requirements: String): TranslatedJob =
        mutex.withLock {
            suspend fun field(text: String): String {
                if (text.isBlank()) return text
                return text.split('\n').map { line ->
                    if (!needsEnglishTranslation(line)) line else translateLine(line)
                }.joinToString("\n")
            }
            TranslatedJob(field(title), field(description), field(requirements))
        }

    private suspend fun translateLine(line: String): String {
        val key = MessageDigest.getInstance("SHA-256").digest(line.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        prefs.getString(key, null)?.let { return it }
        if (!initialized) {
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitResult()
            initialized = true
        }
        val translated = buildList {
            var rest = line
            while (rest.length > 2000) {
                val split = rest.lastIndexOf(' ', 2000).takeIf { it > 0 } ?: 2000
                add(client.translate(rest.substring(0, split)).awaitResult())
                rest = rest.substring(split).trimStart()
            }
            if (rest.isNotBlank()) add(client.translate(rest).awaitResult())
        }.joinToString(" ")
        if (translated.isNotBlank()) {
            val editor = prefs.edit()
            val keys = prefs.all.keys
            if (keys.size >= 300) keys.take(50).forEach { editor.remove(it) }
            editor.putString(key, translated).apply()
        }
        return translated.ifBlank { line }
    }

    fun close() { if (lazyClient.isInitialized()) client.close() }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
    addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
