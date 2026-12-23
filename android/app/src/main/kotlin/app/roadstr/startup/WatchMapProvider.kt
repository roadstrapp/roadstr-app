package app.roadstr.startup

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/**
 * The trip, for the map on a SpellboundOS watch. SpellboundFit asks while the watch shows the map and
 * carries the answer over Bluetooth (docs/WATCH_MAP.md).
 *
 * Nothing is pushed and nothing is kept: with no trip, or with the setting off, every call answers null.
 */
class WatchMapProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val packages = context?.packageManager
        // The name is checked by the system against the caller's uid, the author by the certificate.
        if (packages == null || !WatchCompanion.isCaller(packages, callingPackage)) {
            throw SecurityException("Not the watch companion")
        }
        if (method != METHOD) return null
        val runtime = NativeGuidanceRuntimeHolder.peek() ?: return null
        val answer = runtime.watchMap(heldScene = extras?.getInt(KEY_SCENE_ID, -1) ?: -1) ?: return null
        return Bundle().apply {
            putInt(KEY_SCENE_ID, answer.sceneId)
            putByteArray(KEY_POSITION, answer.position)
            answer.scene?.let { putByteArray(KEY_SCENE, it) }
        }
    }

    // Only call() exists: there is no table behind this provider.
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0

    private companion object {
        const val METHOD = "map"
        const val KEY_SCENE_ID = "scene_id"
        const val KEY_SCENE = "scene"
        const val KEY_POSITION = "position"
    }
}
