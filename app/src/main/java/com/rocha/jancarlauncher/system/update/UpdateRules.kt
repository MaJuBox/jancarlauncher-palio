package com.rocha.jancarlauncher.system.update

/** Última release do GitHub: a tag (ex.: "v1.8.0") e o link do `.apk`. */
data class Release(val tag: String, val apkUrl: String)

/** O que importa de um APK para decidir se pode instalar por cima. */
data class ApkInfo(val pkg: String, val versionCode: Long, val certSha256: Set<String>)

enum class Verdict { Ok, Unreadable, OtherPackage, OtherSignature, NotNewer }

/** Regras puras da atualização sem ADB (GitHub ou pendrive). */
object UpdateRules {
    private val TAG_LOCATION = Regex(
        """^(?:https://github\.com)?/MaJuBox/jancarlauncher-palio/releases/tag/(v?\d+(?:\.\d+)*)/?$""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Monta a release a partir do `Location` do redirecionamento de
     * `https://github.com/MaJuBox/jancarlauncher-palio/releases/latest`
     * (ex.: `.../releases/tag/v1.18.1`). Sem API do GitHub: a API pública limita por IP
     * (403 "API rate limit exceeded") e a consulta falhava mesmo havendo release nova.
     * O APK segue o padrão de nome das releases oficiais: `Mya-Car-<versão>.apk`.
     * `null` se o Location não for a página de uma tag de versão deste repositório.
     */
    fun releaseFromLatestLocation(location: String?): Release? {
        val raw = location?.trim()?.substringBefore('?')?.substringBefore('#') ?: return null
        val tag = TAG_LOCATION.matchEntire(raw)?.groupValues?.get(1) ?: return null
        val version = tag.removePrefix("v").removePrefix("V")
        if (numbers(version) == null) return null
        val normalizedTag = "v$version"
        return Release(
            normalizedTag,
            "https://github.com/MaJuBox/jancarlauncher-palio/releases/download/$normalizedTag/Mya-Car-$version.apk",
        )
    }

    /** A tag remota é mais nova que a versão instalada? Tag que não é número = não. */
    fun isNewer(remoteTag: String, installedName: String): Boolean {
        val r = numbers(remoteTag) ?: return false
        val i = numbers(installedName) ?: return true
        for (k in 0 until maxOf(r.size, i.size)) {
            val a = r.getOrElse(k) { 0 }
            val b = i.getOrElse(k) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Só instala o mesmo app, com a mesma assinatura e versão maior (nunca volta versão nem troca de chave). */
    fun verdict(archive: ApkInfo?, installed: ApkInfo): Verdict = when {
        archive == null -> Verdict.Unreadable
        archive.pkg != installed.pkg -> Verdict.OtherPackage
        archive.certSha256.isEmpty() || archive.certSha256 != installed.certSha256 -> Verdict.OtherSignature
        archive.versionCode <= installed.versionCode -> Verdict.NotNewer
        else -> Verdict.Ok
    }

    private fun numbers(v: String): List<Int>? =
        v.trim().removePrefix("v").removePrefix("V").split('.').map { it.toIntOrNull() ?: return null }
}
