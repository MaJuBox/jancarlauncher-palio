package com.rocha.jancarlauncher.system.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {
    @Test fun releaseFromLatestLocation_montaTagEApk() {
        assertEquals(
            Release("v1.18.1", "https://github.com/MaJuBox/jancarlauncher-palio/releases/download/v1.18.1/Mya-Car-1.18.1.apk"),
            UpdateRules.releaseFromLatestLocation("https://github.com/MaJuBox/jancarlauncher-palio/releases/tag/v1.18.1"),
        )
        // Location relativo, sem "v" e com barra final também valem.
        assertEquals(
            Release("v1.19.0", "https://github.com/MaJuBox/jancarlauncher-palio/releases/download/v1.19.0/Mya-Car-1.19.0.apk"),
            UpdateRules.releaseFromLatestLocation("/MaJuBox/jancarlauncher-palio/releases/tag/1.19.0/"),
        )
    }

    @Test fun releaseFromLatestLocation_invalido_isNull() {
        assertNull(UpdateRules.releaseFromLatestLocation(null))
        assertNull(UpdateRules.releaseFromLatestLocation(""))
        assertNull(UpdateRules.releaseFromLatestLocation("https://github.com/MaJuBox/jancarlauncher-palio/releases"))
        assertNull(UpdateRules.releaseFromLatestLocation("https://github.com/outro/repo/releases/tag/v1.18.1"))
        assertNull(UpdateRules.releaseFromLatestLocation("https://github.com/MaJuBox/jancarlauncher-palio/releases/tag/ultima"))
        assertNull(UpdateRules.releaseFromLatestLocation("https://api.github.com/repos/MaJuBox/jancarlauncher-palio/releases/latest"))
    }

    @Test fun isNewer_comparesNumbers() {
        assertTrue(UpdateRules.isNewer("v1.8.0", "1.7.3"))
        assertFalse(UpdateRules.isNewer("v1.7.3", "1.7.3"))
        assertTrue(UpdateRules.isNewer("v1.7.10", "1.7.9"))
        assertFalse(UpdateRules.isNewer("vX", "1.7.3"))
    }

    private val installed = ApkInfo("com.rocha.jancarlauncher", 15, setOf("aa"))

    @Test fun verdict_reasons() {
        assertEquals(Verdict.Unreadable, UpdateRules.verdict(null, installed))
        assertEquals(Verdict.OtherPackage, UpdateRules.verdict(installed.copy(pkg = "org.videolan.vlc", versionCode = 99), installed))
        assertEquals(Verdict.OtherSignature, UpdateRules.verdict(installed.copy(versionCode = 16, certSha256 = setOf("bb")), installed))
        assertEquals(Verdict.NotNewer, UpdateRules.verdict(installed, installed))
        assertEquals(Verdict.NotNewer, UpdateRules.verdict(installed.copy(versionCode = 14), installed))
        assertEquals(Verdict.Ok, UpdateRules.verdict(installed.copy(versionCode = 16), installed))
    }
}
