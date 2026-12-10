package com.rocha.jancarlauncher.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * Reconhecimento de voz do sistema, sem tela: [SpeechRecognizer] (não a activity de reconhecimento, que abriria um
 * diálogo por cima do launcher). Uma escuta por vez, em pt-BR; o tablet tem internet, que é o que o reconhecimento
 * do Google usa. Sem palavra de ativação e sem escuta contínua: só escuta enquanto o botão está no modo "ouvindo".
 *
 * Falha (sem serviço de voz no aparelho, sem internet, sem microfone) = [onError] com texto curto, sem travar nada.
 */
class VoiceCommandRecognizer(context: Context) {
    private val appContext = context.applicationContext

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    /** Uma escuta: [onResult] recebe o melhor texto ouvido; [onError] recebe o motivo curto. */
    fun listen(onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (!isAvailable()) {
            onError("reconhecimento de voz indisponível neste aparelho")
            return
        }
        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
        if (recognizer == null) {
            onError("não foi possível ligar o microfone")
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("pt", "BR").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                recognizer.destroy()
                if (heard.isBlank()) onError("não ouvi nada") else onResult(heard)
            }

            override fun onError(error: Int) {
                recognizer.destroy()
                Log.i(TAG, "voz: erro $error")
                onError(when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "não entendi"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "não ouvi nada"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "sem internet para reconhecer a voz"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "microfone sem permissão"
                    else -> "não foi possível ouvir"
                })
            }

            override fun onReadyForSpeech(params: Bundle) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle) {}
            override fun onEvent(eventType: Int, params: Bundle) {}
        })
        runCatching { recognizer.startListening(intent) }.onFailure {
            recognizer.destroy()
            onError("não foi possível ligar o microfone")
        }
    }

    private companion object {
        const val TAG = "VoiceCommand"
    }
}
