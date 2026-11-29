package app.roadstr.storage

import app.roadstr.core.search.SearchHistoryProtocol
import app.roadstr.migration.LegacySnapshotLimits
import app.roadstr.migration.LegacyStorageContract
import app.roadstr.migration.LegacyStorageSnapshot
import app.roadstr.migration.MigrationMarker
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex

internal const val NATIVE_PUBLIC_SNAPSHOT_FILE = "native_snapshot_v1.bin"
internal const val NATIVE_MIGRATION_MARKER_FILE = "native_snapshot_v1.complete"
internal const val NATIVE_STAGE_SUFFIX = ".stage"
internal const val NATIVE_BACKUP_SUFFIX = ".backup"

class NativePersistenceException(message: String) : IllegalStateException(message)

internal class NativeFileStoreAccess {
    var acceptedUiRevision = -1L
    val flushMutex by lazy { Mutex() }

    companion object {
        private val stores = HashMap<String, NativeFileStoreAccess>()

        @Synchronized
        fun forPath(directory: File, fileName: String): NativeFileStoreAccess =
            stores.getOrPut(File(directory, fileName).canonicalPath, ::NativeFileStoreAccess)
    }
}

/**
 * App-private, recoverable single-file replacement.
 *
 * The staged file is fsynced before a same-directory rename. The previous
 * active file remains as a backup until the replacement has been reopened and
 * validated. A restart with only a backup restores it; a restart with both
 * files keeps the valid active value or rolls back to the valid backup.
 */
internal class RecoverableAtomicFile(
    private val directory: File,
    fileName: String,
    private val maxBytes: Int,
    private val validator: (ByteArray) -> Unit,
) {
    private val active = File(directory, fileName)
    private val stage = File(directory, fileName + NATIVE_STAGE_SUFFIX)
    private val backup = File(directory, fileName + NATIVE_BACKUP_SUFFIX)

    init {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\')) {
            throw NativePersistenceException("Native persistence file name is invalid")
        }
        if (maxBytes <= 0) {
            throw NativePersistenceException("Native persistence size limit is invalid")
        }
    }

    fun stage(bytes: ByteArray) = guarded("Native persistence staging failed") {
        if (bytes.isEmpty() || bytes.size > maxBytes) fail("Native persistence value is invalid")
        validator(bytes)
        ensureDirectory()
        FileOutputStream(stage, false).use { output ->
            output.write(bytes)
            output.flush()
            output.fd.sync()
        }
        readValidated(stage)
    }

    fun commit() = guarded("Native persistence commit failed") {
        ensureDirectory()
        if (!stage.isFile) fail("Native persistence has no staged value")
        readValidated(stage)

        if (backup.exists()) {
            if (readIfValid(active) == null && readIfValid(backup) != null) {
                restoreBackup()
            } else if (!backup.delete()) {
                fail("Native persistence backup cleanup failed")
            }
        }

        val hadActive = active.exists()
        if (hadActive && !active.isFile) fail("Native persistence active value is invalid")
        if (hadActive && !active.renameTo(backup)) {
            fail("Native persistence backup creation failed")
        }
        if (!stage.renameTo(active)) {
            if (hadActive) restoreBackup()
            fail("Native persistence activation failed")
        }

        try {
            readValidated(active)
        } catch (error: Exception) {
            if (!active.delete() && active.exists()) {
                fail("Native persistence rollback failed")
            }
            if (hadActive) restoreBackup()
            throw error
        }

        if (backup.exists() && !backup.delete()) {
            fail("Native persistence backup cleanup failed")
        }
    }

    fun hasCommittedValue(): Boolean = active.exists() || backup.exists()

    fun read(): ByteArray? = guarded("Native persistence read failed") {
        ensureDirectory()
        recoverAndRead()
    }

    private fun recoverAndRead(): ByteArray? {
        if (!active.exists()) {
            if (!backup.exists()) return null
            val recovered = readValidated(backup)
            if (!backup.renameTo(active)) fail("Native persistence recovery failed")
            return recovered
        }
        if (!backup.exists()) return readValidated(active)

        val current = readIfValid(active)
        if (current != null) {
            // The validated active value remains authoritative even if stale backup cleanup fails.
            backup.delete()
            return current
        }
        val previous = readValidated(backup)
        restoreBackup()
        return previous
    }

    private fun readIfValid(file: File): ByteArray? = try {
        readValidated(file)
    } catch (_: Exception) {
        null
    }

    private fun restoreBackup() {
        if (!backup.isFile || !backup.renameTo(active)) {
            fail("Native persistence rollback failed")
        }
    }

    private fun readValidated(file: File): ByteArray {
        if (!file.isFile) fail("Native persistence value is unavailable")
        val expectedLength = file.length()
        if (expectedLength <= 0 || expectedLength > maxBytes) {
            fail("Native persistence value is invalid")
        }

        val bytes = ByteArrayOutputStream(expectedLength.toInt()).use { output ->
            FileInputStream(file).use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) fail("Native persistence value is too large")
                    output.write(buffer, 0, count)
                }
            }
            output.toByteArray()
        }
        if (bytes.size.toLong() != expectedLength || file.length() != expectedLength) {
            fail("Native persistence value changed while reading")
        }
        validator(bytes)
        return bytes
    }

    private fun ensureDirectory() {
        if (directory.exists()) {
            if (!directory.isDirectory) fail("Native persistence directory is invalid")
            return
        }
        if (!directory.mkdirs() && !directory.isDirectory) {
            fail("Native persistence directory creation failed")
        }
    }

    private inline fun <T> guarded(message: String, block: () -> T): T = try {
        block()
    } catch (error: NativePersistenceException) {
        throw error
    } catch (_: Exception) {
        throw NativePersistenceException(message)
    }

    private fun fail(message: String): Nothing = throw NativePersistenceException(message)
}

/** Durable public half of the native migration snapshot. */
class FileNativePublicSnapshotStore(directory: File) : NativePublicSnapshotStore {
    private val file = RecoverableAtomicFile(
        directory = directory,
        fileName = NATIVE_PUBLIC_SNAPSHOT_FILE,
        maxBytes = LegacySnapshotLimits.MAX_ENVELOPE_BYTES,
        validator = { NativeSnapshotRecordCodec.decode(it) },
    )

    override fun stage(encodedRecord: ByteArray) {
        file.stage(encodedRecord.copyOf())
    }

    override fun commit() {
        file.commit()
    }

    override fun read(): ByteArray? = file.read()?.copyOf()
}

/**
 * Completion is bound to the verified public record. The encrypted stores may be edited after
 * migration, so their contents are checked when sealing the marker and excluded from its digest.
 */
class FileSnapshotBoundMigrationMarker(
    directory: File,
    private val publicStore: NativePublicSnapshotStore,
    private val secretVerifier: NativeSecretCommitmentVerifier,
    private val searchHistoryVerifier: NativeSearchHistoryMigrationStore? = null,
    private val savedPlacesVerifier: NativeSavedPlacesMigrationStore? = null,
    private val activityVerifier: NativeActivityMigrationStore? = null,
    private val pendingReportVerifier: NativePendingReportMigrationStore? = null,
) : MigrationMarker {
    private val stores = listOfNotNull(
        searchHistoryVerifier?.let { HISTORY to it },
        savedPlacesVerifier?.let { SAVED_PLACES to it },
        activityVerifier?.let { ACTIVITY to it },
        pendingReportVerifier?.let { PENDING_REPORTS to it },
    )
    private val configuredStores = stores.fold(0) { mask, (bit, _) -> mask or bit }
    private val marker = RecoverableAtomicFile(
        directory = directory,
        fileName = NATIVE_MIGRATION_MARKER_FILE,
        maxBytes = MARKER_BYTES,
        validator = { markerVersion(it) },
    )

    override fun isComplete(): Boolean = try {
        val bytes = marker.read()
        if (bytes == null || markerVersion(bytes) != 6) {
            false
        } else {
            val storedStores = bytes.last().toInt()
            (storedStores and configuredStores) == configuredStores && verifiedPublic(bytes) != null
        }
    } catch (_: RuntimeException) {
        false
    }

    override fun upgradeCompletedMigration(readLegacy: () -> LegacyStorageSnapshot?): Boolean {
        val bytes = try {
            marker.read()
        } catch (_: RuntimeException) {
            return false
        } ?: return false
        val publicBytes = verifiedPublic(bytes) ?: return false
        val previousStores = when (markerVersion(bytes)) {
            2 -> HISTORY
            3 -> SAVED_PLACES
            4 -> ACTIVITY
            5 -> PENDING_REPORTS
            6 -> bytes.last().toInt()
            else -> 0
        }
        val missingStores = stores.filter { (bit, store) ->
            previousStores and bit == 0 && !store.hasCommittedValue()
        }
        if (missingStores.isNotEmpty()) {
            val legacy = readLegacy()?.ordinaryValues.orEmpty()
            for ((bit, store) in missingStores) importMissingStore(bit, store, legacy)
        }
        seal(publicBytes, previousStores or configuredStores)
        return true
    }

    override fun markComplete() {
        val publicBytes = publicStore.read()
            ?: throw NativePersistenceException("Native public snapshot is unavailable")
        val record = NativeSnapshotRecordCodec.decode(publicBytes)
        if (!secretVerifier.matches(record.secureValueDigests) ||
            stores.any { (_, store) -> store.committedCiphertextDigest() == null }
        ) throw NativePersistenceException("Committed native migration data is unavailable")
        seal(publicBytes, configuredStores)
    }

    private fun verifiedPublic(bytes: ByteArray): ByteArray? {
        val publicBytes = try {
            publicStore.read()
        } catch (_: RuntimeException) {
            return null
        } ?: return null
        val record = try {
            NativeSnapshotRecordCodec.decode(publicBytes)
        } catch (_: RuntimeException) {
            return null
        }
        // Versions 2–5 included mutable ciphertext in the digest. After a normal edit
        // the old digest cannot be reproduced. The record has its own checksum and the
        // protected commitments still prove that both halves of the import were written.
        val version = markerVersion(bytes)
        if (version == 1 || version == 6) {
            val saved = bytes.copyOfRange(MAGIC_SIZE, LEGACY_MARKER_BYTES)
            val expected = if (version == 6) {
                sealedDigest(publicBytes, bytes.last())
            } else {
                sha256(publicBytes)
            }
            if (!MessageDigest.isEqual(saved, expected)) return null
        }
        return publicBytes.takeIf { secretVerifier.matches(record.secureValueDigests) }
    }

    private fun importMissingStore(bit: Int, store: NativeMigrationStore, legacy: Map<String, String>) {
        when (bit) {
            HISTORY -> (store as NativeSearchHistoryMigrationStore).run {
                val value = legacy[SearchHistoryProtocol.STORAGE_KEY]
                stageLegacy(value)
                commitStaged()
                verifyLegacy(value)
            }
            SAVED_PLACES -> (store as NativeSavedPlacesMigrationStore).run {
                val favorites = legacy[NativeSnapshotRecord.SAVED_FAVORITES_KEY]
                val parking = legacy[NativeSnapshotRecord.SAVED_PARKING_KEY]
                stageLegacy(favorites, parking)
                commitStaged()
                verifyLegacy(favorites, parking)
            }
            ACTIVITY -> (store as NativeActivityMigrationStore).run {
                val values = legacy.filterKeys(LegacyStorageContract::isDynamicKey)
                stageLegacy(values)
                commitStaged()
                verifyLegacy(values)
            }
            PENDING_REPORTS -> (store as NativePendingReportMigrationStore).run {
                val value = legacy[NativeSnapshotRecord.PENDING_REPORTS_KEY]
                stageLegacy(value)
                commitStaged()
                verifyLegacy(value)
            }
        }
    }

    private fun seal(publicBytes: ByteArray, stores: Int) {
        val mask = stores.toByte()
        marker.stage("RSTRMIG6".toByteArray(Charsets.US_ASCII) + sealedDigest(publicBytes, mask) + mask)
        marker.commit()
    }

    private companion object {
        const val HISTORY = 1
        const val SAVED_PLACES = 2
        const val ACTIVITY = 4
        const val PENDING_REPORTS = 8
        const val MAGIC_SIZE = 8
        const val LEGACY_MARKER_BYTES = MAGIC_SIZE + 32
        const val MARKER_BYTES = LEGACY_MARKER_BYTES + 1

        fun markerVersion(bytes: ByteArray): Int {
            val magic = bytes.take(MAGIC_SIZE).toByteArray().toString(Charsets.US_ASCII)
            return when {
                bytes.size == LEGACY_MARKER_BYTES && magic in LEGACY_MAGICS -> magic.last().digitToInt()
                bytes.size == MARKER_BYTES && magic == "RSTRMIG6" && bytes.last().toInt() in 0..15 -> 6
                else -> throw NativePersistenceException("Native migration marker is invalid")
            }
        }

        val LEGACY_MAGICS = (1..5).map { "RSTRMIG$it" }.toSet()

        fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

        fun sealedDigest(bytes: ByteArray, mask: Byte): ByteArray =
            MessageDigest.getInstance("SHA-256").apply { update(mask) }.digest(bytes)
    }
}
