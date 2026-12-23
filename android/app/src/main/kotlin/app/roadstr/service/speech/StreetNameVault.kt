package app.roadstr.service.speech

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** The two keys of the street-name cache. On the phone they live in the Android Keystore. */
interface StreetNameKeys {
    /** AES-256: wraps the key of each file. */
    fun wrappingKey(): SecretKey

    /** HMAC-SHA256: turns an area into a file name. */
    fun namingKey(): SecretKey
}

/**
 * Seals the street names kept on the phone. The names say which areas somebody has been in, and so did
 * the file names, which carried the area's grid position: the content is encrypted and the file name is a
 * keyed hash, so neither tells anything without the keys.
 *
 * Each file has its own random key, wrapped by [StreetNameKeys.wrappingKey]: a list can pass a megabyte,
 * and pushing that much through the Keystore takes seconds on some phones.
 */
class StreetNameVault(private val keys: StreetNameKeys) {
    fun fileName(area: String): String {
        val mac = Mac.getInstance(MAC)
        mac.init(keys.namingKey())
        return PREFIX + mac.doFinal(area.toByteArray()).take(16).joinToString("") { "%02x".format(it) }
    }

    /** [fileName] is authenticated too, so a file renamed to stand for another area does not open. */
    fun seal(fileName: String, text: String): ByteArray {
        val fileKey = ByteArray(FILE_KEY_BYTES).also(random::nextBytes)
        try {
            val wrapped = encrypt(keys.wrappingKey(), fileName, fileKey)
            val body = encrypt(SecretKeySpec(fileKey, "AES"), fileName, text.toByteArray())
            return ByteBuffer.allocate(1 + wrapped.size + body.size).put(VERSION).put(wrapped).put(body).array()
        } finally {
            fileKey.fill(0)
        }
    }

    /** Null for anything that is not a file this vault sealed under [fileName]. */
    fun open(fileName: String, sealed: ByteArray): String? = runCatching {
        if (sealed.size < 1 + WRAPPED_BYTES + NONCE_BYTES + TAG_BYTES || sealed[0] != VERSION) return null
        val fileKey = decrypt(keys.wrappingKey(), fileName, sealed.copyOfRange(1, 1 + WRAPPED_BYTES))
        try {
            String(decrypt(SecretKeySpec(fileKey, "AES"), fileName, sealed.copyOfRange(1 + WRAPPED_BYTES, sealed.size)))
        } finally {
            fileKey.fill(0)
        }
    }.getOrNull()

    /** The cipher picks the nonce: the Keystore accepts no other way. */
    private fun encrypt(key: SecretKey, fileName: String, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(fileName.toByteArray())
        val nonce = cipher.iv
        check(nonce.size == NONCE_BYTES)
        return nonce + cipher.doFinal(plain)
    }

    private fun decrypt(key: SecretKey, fileName: String, sealed: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BYTES * 8, sealed, 0, NONCE_BYTES))
        cipher.updateAAD(fileName.toByteArray())
        return cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
    }

    companion object {
        const val PREFIX = "area-"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val MAC = "HmacSHA256"
        private const val VERSION: Byte = 2
        private const val FILE_KEY_BYTES = 32
        private const val NONCE_BYTES = 12
        private const val TAG_BYTES = 16
        private const val WRAPPED_BYTES = NONCE_BYTES + FILE_KEY_BYTES + TAG_BYTES
        private val random = SecureRandom()
    }
}
