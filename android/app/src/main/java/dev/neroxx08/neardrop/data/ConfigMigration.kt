package dev.neroxx08.neardrop.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import org.json.JSONObject

/**
 * Small provider that lets NearDrop and NearDrop Lite hand over the device
 * name, paired PCs and settings during a switch. Both apps are signed with
 * the same key and protect the provider with the signature permission
 * dev.neroxx08.neardrop.permission.CONFIG.
 */
class ConfigProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (method != METHOD_EXPORT) return Bundle.EMPTY
        val ctx = context ?: return Bundle.EMPTY
        val prefs = ctx.getSharedPreferences("neardrop", Context.MODE_PRIVATE)
        val json = JSONObject()
        for (key in EXPORT_KEYS) {
            when (key) {
                "accent_hue" -> if (prefs.contains(key)) {
                    json.put(key, prefs.getFloat(key, 197f).toDouble())
                }
                "update_beta", "update_auto" -> if (prefs.contains(key)) {
                    json.put(key, prefs.getBoolean(key, false))
                }
                else -> prefs.getString(key, null)?.takeIf { it.isNotBlank() }?.let { json.put(key, it) }
            }
        }
        return Bundle().apply { putString("json", json.toString()) }
    }

    companion object {
        const val METHOD_EXPORT = "export"
        val EXPORT_KEYS = listOf(
            "this_device_name",
            "phone_id",
            "devices",
            "destination_id",
            "accent_hue",
            "update_beta",
            "update_auto",
        )
    }
}

/** Copies the setup from the other NearDrop app on the first launch after a switch. */
object ConfigMigration {
    const val FULL_PACKAGE = "dev.neroxx08.neardrop"
    const val LITE_PACKAGE = "dev.neroxx08.neardrop.lite"

    fun otherPackage(context: Context): String =
        if (context.packageName == LITE_PACKAGE) FULL_PACKAGE else LITE_PACKAGE

    fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)

    /**
     * Imports the other app's config when this app has no data yet (after a
     * switch from NearDrop to NearDrop Lite or the other way around).
     * Call it before AppSettings.load().
     */
    fun importIfNeeded(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("neardrop", Context.MODE_PRIVATE)
        if (prefs.contains("phone_id") || prefs.getBoolean("setup_done", false)) return
        val other = otherPackage(app)
        if (!isInstalled(app, other)) return
        val json = runCatching {
            val result = app.contentResolver.call(
                Uri.parse("content://$other.config"),
                ConfigProvider.METHOD_EXPORT,
                null,
                null,
            )
            result?.getString("json")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return
        val editor = prefs.edit()
        obj.optString("this_device_name").takeIf { it.isNotBlank() }
            ?.let { editor.putString("this_device_name", it) }
        obj.optString("phone_id").takeIf { it.isNotBlank() }
            ?.let { editor.putString("phone_id", it) }
        obj.optString("devices").takeIf { it.isNotBlank() }
            ?.let { editor.putString("devices", it) }
        obj.optString("destination_id").takeIf { it.isNotBlank() }
            ?.let { editor.putString("destination_id", it) }
        if (obj.has("accent_hue")) {
            editor.putFloat("accent_hue", obj.optDouble("accent_hue", 197.0).toFloat())
        }
        if (obj.has("update_beta")) editor.putBoolean("update_beta", obj.optBoolean("update_beta", false))
        if (obj.has("update_auto")) editor.putBoolean("update_auto", obj.optBoolean("update_auto", false))
        editor.putBoolean("setup_done", true)
        editor.apply()
    }
}
