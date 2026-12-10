package com.rocha.jancarlauncher.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandsTest {
    @Test fun match_understandsAllCommands() {
        assertEquals(VoiceCommand.OpenDash, VoiceCommands.match("abrir painel"))
        assertEquals(VoiceCommand.OpenDash, VoiceCommands.match("mostrar o painel"))
        assertEquals(VoiceCommand.PlayMusic, VoiceCommands.match("tocar música"))
        assertEquals(VoiceCommand.PlayMusic, VoiceCommands.match("toca uma música aí"))
        assertEquals(VoiceCommand.Pause, VoiceCommands.match("pausar"))
        assertEquals(VoiceCommand.Pause, VoiceCommands.match("pausa a música"))
        assertEquals(VoiceCommand.Next, VoiceCommands.match("próxima"))
        assertEquals(VoiceCommand.Next, VoiceCommands.match("avançar"))
        assertEquals(VoiceCommand.OpenRadio, VoiceCommands.match("abrir rádio"))
        assertEquals(VoiceCommand.ShowConsumption, VoiceCommands.match("mostrar consumo"))
        assertEquals(VoiceCommand.ShowConsumption, VoiceCommands.match("quanto tá gastando?"))
        assertEquals(VoiceCommand.GoHome, VoiceCommands.match("voltar à home"))
        assertEquals(VoiceCommand.GoHome, VoiceCommands.match("tela inicial"))
        assertEquals(VoiceCommand.TalkToMuse, VoiceCommands.match("falar com a Muse"))
        assertEquals(VoiceCommand.TalkToMuse, VoiceCommands.match("Muse"))
    }

    @Test fun match_unknown_isUnknown() {
        assertEquals(VoiceCommand.Unknown, VoiceCommands.match(""))
        assertEquals(VoiceCommand.Unknown, VoiceCommands.match("abrir a porta"))
        assertEquals(VoiceCommand.Unknown, VoiceCommands.match("que horas são"))
    }

    @Test fun normalize_stripsAccentsAndPunctuation() {
        assertEquals("proxima musica", VoiceCommands.normalize("Próxima, música!"))
        assertEquals("falar com a muse", VoiceCommands.normalize("  Falar   com a Muse? "))
    }
}
