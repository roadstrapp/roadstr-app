package app.roadstr.service.speech

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Keys made on first use in the Android Keystore; they never leave it. */
class AndroidStreetNameKeys(private val alias: String) : StreetNameKeys {
    override fun wrappingKey(): SecretKey = key("$alias.wrap", KeyProperties.KEY_ALGORITHM_AES) { name ->
        KeyGenParameterSpec.Builder(name, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
    }

    override fun namingKey(): SecretKey = key("$alias.name", KeyProperties.KEY_ALGORITHM_HMAC_SHA256) { name ->
        KeyGenParameterSpec.Builder(name, KeyProperties.PURPOSE_SIGN).build()
    }

    private fun key(name: String, algorithm: String, spec: (String) -> KeyGenParameterSpec): SecretKey =
        synchronized(LOCK) {
            val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
            (store.getKey(name, null) as? SecretKey) ?: KeyGenerator.getInstance(algorithm, KEYSTORE)
                .apply { init(spec(name)) }
                .generateKey()
        }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        val LOCK = Any()
    }
}
