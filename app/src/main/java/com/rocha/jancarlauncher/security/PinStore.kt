package com.rocha.jancarlauncher.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

/**
 * Contagem de tentativas erradas e bloqueio temporário do PIN da área técnica — lógica pura, sem Android, para
 * poder testar sem emulador. O [PinStore] persiste uma instância desta classe nas preferências.
 */
class PinAttempts(
    var failures: Int = 0,
    var lockedUntilMs: Long = 0L,
) {
    companion object {
        /** Tentativas erradas seguidas até bloquear. */
        const val MAX_FAILURES = 5
        /** Duração do bloqueio depois da 5ª tentativa errada. */
        const val LOCKOUT_MS = 5 * 60_000L
    }

    /** `true` enquanto o bloqueio estiver valendo (o instante já passou = bloqueio expirado). */
    fun isLockedOut(nowMs: Long): Boolean = nowMs < lockedUntilMs

    /** Segundos que faltam para o bloqueio acabar; 0 = sem bloqueio. */
    fun remainingLockoutSeconds(nowMs: Long): Long =
        if (nowMs >= lockedUntilMs) 0 else (lockedUntilMs - nowMs + 999) / 1000

    /** Tentativas que ainda restam antes do bloqueio. */
    fun remainingAttempts(): Int = (MAX_FAILURES - failures).coerceAtLeast(0)

    /** Acertou: zera tudo. */
    fun recordSuccess() {
        failures = 0
        lockedUntilMs = 0L
    }

    /**
     * Errou: soma uma tentativa e, na [MAX_FAILURES]ª seguida, trava por [LOCKOUT_MS]. Se o bloqueio anterior já
     * expirou, a contagem recomeça do zero. Retorna `true` quando este erro acabou de travar.
     */
    fun recordFailure(nowMs: Long): Boolean {
        if (lockedUntilMs != 0L && nowMs >= lockedUntilMs) {
            failures = 0
            lockedUntilMs = 0L
        }
        failures++
        return if (failures >= MAX_FAILURES) {
            lockedUntilMs = nowMs + LOCKOUT_MS
            true
        } else {
            false
        }
    }
}

/**
 * PIN da área técnica (Modo Técnico, etapa 4 do PROJETO-MYA-CAR.md), guardado de forma protegida:
 *
 * - Chave AES-256/GCM no AndroidKeyStore (alias [KEY_ALIAS], sem autenticação de usuário — a central não tem
 *   biometria nem tela de bloqueio; a proteção é contra leitura do arquivo de preferências, não contra quem tem o
 *   tablet desbloqueado). A chave nunca sai do Keystore.
 * - O PIN cifrado (IV de 12 bytes + criptograma, Base64) fica em SharedPreferences privado ([PREFS_NAME]); o PIN em
 *   texto claro nunca é gravado em disco.
 * - PIN inicial [DEFAULT_PIN], gravado (cifrado) na primeira utilização.
 * - Bloqueio após 5 tentativas erradas, por 5 minutos (contador + instante do bloqueio persistidos).
 *
 * O PIN NUNCA aparece em log, relatório, toast ou tela — nem o digitado, nem o guardado, nem o inicial.
 */
class PinStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** `true` = o PIN digitado confere (e zera a contagem de erros); `false` = errado ou bloqueado. */
    fun verify(pin: String): Boolean {
        val now = System.currentTimeMillis()
        val attempts = loadAttempts()
        if (attempts.isLockedOut(now)) return false
        val current = readPinOrResetDefault()
        val ok = MessageDigest.isEqual(
            pin.toByteArray(Charsets.UTF_8),
            current.toByteArray(Charsets.UTF_8),
        )
        if (ok) attempts.recordSuccess() else attempts.recordFailure(now)
        saveAttempts(attempts)
        return ok
    }

    /**
     * Troca o PIN: só com o PIN atual correto (uma tentativa errada aqui também conta para o bloqueio) e com o novo
     * PIN entre [MIN_PIN_LEN] e [MAX_PIN_LEN] caracteres. O PIN antigo errado não apaga o atual.
     */
    fun changePin(oldPin: String, newPin: String): Boolean {
        if (newPin.length !in MIN_PIN_LEN..MAX_PIN_LEN) return false
        if (!verify(oldPin)) return false
        storePin(newPin)
        return true
    }

    /** `true` enquanto o bloqueio por tentativas erradas estiver valendo. */
    fun isLockedOut(): Boolean = loadAttempts().isLockedOut(System.currentTimeMillis())

    /** Segundos que faltam para o bloqueio acabar; 0 = sem bloqueio. */
    fun remainingLockoutSeconds(): Long = loadAttempts().remainingLockoutSeconds(System.currentTimeMillis())

    /** Tentativas que ainda restam antes do bloqueio (5 no total). */
    fun remainingAttempts(): Int = loadAttempts().remainingAttempts()

    private fun loadAttempts(): PinAttempts {
        val now = System.currentTimeMillis()
        val attempts = PinAttempts(
            failures = prefs.getInt(KEY_FAILURES, 0),
            lockedUntilMs = prefs.getLong(KEY_LOCKED_UNTIL, 0L),
        )
        // Bloqueio expirado: a contagem recomeça (senão ficaria em 0 tentativas sem estar bloqueado).
        if (attempts.lockedUntilMs != 0L && now >= attempts.lockedUntilMs) {
            attempts.recordSuccess()
            saveAttempts(attempts)
        }
        return attempts
    }

    private fun saveAttempts(a: PinAttempts) {
        prefs.edit().putInt(KEY_FAILURES, a.failures).putLong(KEY_LOCKED_UNTIL, a.lockedUntilMs).apply()
    }

    /** PIN atual decifrado; sem nada guardado (1ª vez) ou com a chave perdida, volta ao PIN inicial. */
    private fun readPinOrResetDefault(): String {
        val stored = prefs.getString(KEY_PIN_CIPHER, null)
        if (stored == null) {
            storePin(DEFAULT_PIN)
            return DEFAULT_PIN
        }
        return runCatching { decrypt(stored) }.getOrElse {
            // Chave do Keystore perdida ou dado corrompido: recria tudo com o PIN inicial (e registra, sem o PIN).
            Log.w(TAG, "não consegui decifrar o PIN guardado; voltando ao PIN inicial")
            runCatching { deleteKey() }
            storePin(DEFAULT_PIN)
            DEFAULT_PIN
        }
    }

    private fun storePin(pin: String) {
        prefs.edit().putString(KEY_PIN_CIPHER, encrypt(pin)).apply()
    }

    private fun encrypt(pin: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv // GCM: 12 bytes, gerado pelo Cipher
        val out = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + out, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES) { "PIN cifrado curto demais" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(GCM_TAG_BITS, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).toString(Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        getKey()?.let { return it }
        val spec = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(spec)
        return gen.generateKey()
    }

    private fun getKey(): SecretKey? {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun deleteKey() {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        ks.deleteEntry(KEY_ALIAS)
    }

    companion object {
        private const val TAG = "PinStore"
        private const val PREFS_NAME = "tech_pin"
        private const val KEY_PIN_CIPHER = "pin_cipher"
        private const val KEY_FAILURES = "failures"
        private const val KEY_LOCKED_UNTIL = "locked_until"
        private const val KEY_ALIAS = "mya_car_tech_pin"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val GCM_TAG_BITS = 128

        /** PIN inicial (PROJETO-MYA-CAR.md §4): vale até o mecânico trocar em "Alterar PIN". */
        const val DEFAULT_PIN = "mya123"
        const val MIN_PIN_LEN = 4
        const val MAX_PIN_LEN = 8
    }
}
