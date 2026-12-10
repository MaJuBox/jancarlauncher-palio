package com.rocha.jancarlauncher.voice

import java.text.Normalizer

/**
 * Comandos de voz do próprio launcher (pedido da Mayra, 2026-12-09): o botão flutuante de microfone usa o
 * reconhecimento de voz do sistema ([VoiceCommandRecognizer]) e executa o comando sem sair da tela do carro e sem
 * abrir o navegador. Não há palavra de ativação nem escuta contínua: é um toque, uma frase, uma ação.
 *
 * Comandos: "abrir painel", "tocar música", "pausar", "próxima", "abrir rádio", "mostrar consumo", "voltar à home"
 * e "falar com a Muse" (este último abre o navegador com a Muse — conversar com ela abre a tela dela, ver README).
 * Puro, testável.
 */
enum class VoiceCommand {
    OpenDash, PlayMusic, Pause, Next, OpenRadio, ShowConsumption, GoHome, TalkToMuse, Unknown,
}

object VoiceCommands {
    /** Frases que o reconhecimento costuma devolver, por comando (ordem importa: "muse" vem primeiro). */
    private val RULES: List<Pair<VoiceCommand, List<String>>> = listOf(
        VoiceCommand.TalkToMuse to listOf("falar com a muse", "fala com a muse", "muse", "conversar com a muse"),
        VoiceCommand.OpenDash to listOf("abrir painel", "painel", "velocidade", "mostrar painel", "abrir o painel"),
        VoiceCommand.PlayMusic to listOf("tocar musica", "toca musica", "tocar a musica", "musica", "tocar som", "toca som"),
        VoiceCommand.Pause to listOf("pausar", "pausa", "parar musica", "parar a musica", "parar o som"),
        VoiceCommand.Next to listOf("proxima", "proxima musica", "avancar", "passar musica", "outra musica"),
        VoiceCommand.OpenRadio to listOf("abrir radio", "radio", "abrir o radio"),
        VoiceCommand.ShowConsumption to listOf("mostrar consumo", "consumo", "quanto gastou", "quanto esta gastando", "media de consumo"),
        VoiceCommand.GoHome to listOf("voltar a home", "voltar home", "tela inicial", "inicio", "home", "voltar"),
    )

    /** Texto ouvido → comando. Sem entender = [VoiceCommand.Unknown] (o app avisa e não faz nada). */
    fun match(heard: String): VoiceCommand {
        val text = normalize(heard)
        if (text.isBlank()) return VoiceCommand.Unknown
        for ((command, phrases) in RULES) {
            if (phrases.any { text.contains(it) }) return command
        }
        return VoiceCommand.Unknown
    }

    /** Minúsculas, sem acento, espaços simples: o reconhecimento varia ("música" / "musica", "próxima" / "proxima"). */
    fun normalize(text: String): String {
        val noAccents = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noAccents.lowercase().replace(Regex("[^a-z0-9 ]"), " ").split(" ").filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Ajuda curta para o toast quando não entendeu. */
    const val HELP = "Tente: abrir painel, tocar música, pausar, próxima, abrir rádio, mostrar consumo, voltar à home, falar com a Muse"
}
