package com.rocha.jancarlauncher.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutConfigTest {
    @Test fun parse_defaultsToBuiltin() {
        assertEquals(ShortcutMode.Builtin, ShortcutMode.parse(null))
        assertEquals(ShortcutMode.Builtin, ShortcutMode.parse(""))
        assertEquals(ShortcutMode.Builtin, ShortcutMode.parse("embutido"))
        assertEquals(ShortcutMode.Builtin, ShortcutMode.parse("qualquer-coisa"))
    }

    @Test fun parse_hiddenAndApp() {
        assertEquals(ShortcutMode.Hidden, ShortcutMode.parse("oculto"))
        assertEquals(ShortcutMode.App("com.spotify.music"), ShortcutMode.parse("app:com.spotify.music"))
        // "app:" sem pacote não vale.
        assertEquals(ShortcutMode.Builtin, ShortcutMode.parse("app:"))
    }

    @Test fun encode_roundTrip() {
        assertEquals("embutido", ShortcutMode.encode(ShortcutMode.Builtin))
        assertEquals("oculto", ShortcutMode.encode(ShortcutMode.Hidden))
        assertEquals("app:com.spotify.music", ShortcutMode.encode(ShortcutMode.App("com.spotify.music")))
        assertEquals(ShortcutMode.App("com.spotify.music"), ShortcutMode.parse(ShortcutMode.encode(ShortcutMode.App("com.spotify.music"))))
    }

    @Test fun catalog_hasSixShortcuts_allWithBuiltin() {
        assertEquals(6, ShortcutCatalog.all.size)
        assertEquals(listOf("radio", "music", "video", "gallery", "files", "eq"), ShortcutCatalog.all.map { it.id })
        assertTrue(ShortcutCatalog.all.all { it.builtin != null })
    }

    @Test fun forTarget_btMusicSharesMusicShortcut() {
        assertEquals("music", ShortcutCatalog.forTarget(AppTargets.BT_MUSIC)?.id)
        assertEquals("radio", ShortcutCatalog.forTarget(AppTargets.RADIO)?.id)
        assertNull(ShortcutCatalog.forTarget(AppTargets.ANDROID_AUTO))
        assertNull(ShortcutCatalog.forTarget(AppTargets.CARPLAY))
    }
}

class BuiltinFallbackTest {
    @Test fun mapsCentralTargetsToBuiltinScreens() {
        assertEquals(Builtin.Radio, BuiltinFallback.forTarget(AppTargets.RADIO))
        assertEquals(Builtin.Music, BuiltinFallback.forTarget(AppTargets.MUSIC))
        assertEquals(Builtin.Music, BuiltinFallback.forTarget(AppTargets.BT_MUSIC))
        assertEquals(Builtin.Video, BuiltinFallback.forTarget(AppTargets.VIDEO))
        assertEquals(Builtin.Gallery, BuiltinFallback.forTarget(AppTargets.GALLERY))
        assertEquals(Builtin.Files, BuiltinFallback.forTarget(AppTargets.FILES))
        assertEquals(Builtin.Eq, BuiltinFallback.forTarget(AppTargets.EQ))
    }

    @Test fun autoAndCarPlay_haveNoBuiltin() {
        // Projeção é impossível no tablet: continua dizendo "não está instalado".
        assertNull(BuiltinFallback.forTarget(AppTargets.ANDROID_AUTO))
        assertNull(BuiltinFallback.forTarget(AppTargets.CARPLAY))
        assertNull(BuiltinFallback.forTarget(AppTargets.CALLS))
    }
}
