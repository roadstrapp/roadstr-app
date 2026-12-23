package app.roadstr.startup

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * The one app that may ask for the map: SpellboundFit, signed by its author.
 *
 * The system vouches for the package name of a caller, not for who made it: on a phone without
 * SpellboundFit any app could be installed under that name. The signing certificate is what cannot be copied.
 */
internal object WatchCompanion {
    const val PACKAGE = "dev.spellboundfit"

    /** SHA-256 of the certificate that signs the SpellboundFit releases (`apksigner verify --print-certs`). */
    const val CERTIFICATE_SHA256 = "d9401071e134c34d3d7d2dceb09f6f28c3201936412a56d60eebb50da181bce0"

    /** [callingPackage] must come from the system (`ContentProvider.getCallingPackage`). Any doubt is a no. */
    fun isCaller(packages: PackageManager, callingPackage: String?): Boolean {
        if (callingPackage != PACKAGE) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packages.hasSigningCertificate(PACKAGE, digestBytes(), PackageManager.CERT_INPUT_SHA256)
            } else {
                signedByAuthor(legacySigners(packages))
            }
        }.getOrDefault(false)
    }

    /** True only for exactly one signer, the expected one: an extra signer is not SpellboundFit. */
    fun signedByAuthor(certificates: List<ByteArray>): Boolean {
        val only = certificates.singleOrNull() ?: return false
        return MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(only), digestBytes())
    }

    fun digestBytes(): ByteArray = CERTIFICATE_SHA256.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    // Before Android 9 this is the only way to read the signers. Its known flaw is an app that carries
    // several signatures and is judged by one of them; signedByAuthor refuses more than one.
    @Suppress("DEPRECATION")
    @SuppressLint("PackageManagerGetSignatures")
    private fun legacySigners(packages: PackageManager): List<ByteArray> =
        packages.getPackageInfo(PACKAGE, PackageManager.GET_SIGNATURES).signatures.orEmpty().map { it.toByteArray() }
}
