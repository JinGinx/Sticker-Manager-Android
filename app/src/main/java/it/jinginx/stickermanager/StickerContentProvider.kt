package it.jinginx.stickermanager

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

class StickerContentProvider : ContentProvider() {
    private val authority get() = BuildConfig.CONTENT_PROVIDER_AUTHORITY
    private val matcher = UriMatcher(UriMatcher.NO_MATCH)
    override fun onCreate(): Boolean {
        matcher.addURI(authority, "metadata", 1)
        matcher.addURI(authority, "metadata/*", 2)
        matcher.addURI(authority, "stickers/*", 3)
        matcher.addURI(authority, "stickers_asset/*/*", 4)
        return true
    }
    private fun packs(): JSONArray = JSONArray(context!!.getSharedPreferences("packs", android.content.Context.MODE_PRIVATE).getString("list", "[]"))
    private fun pack(id: String): JSONObject? {
        val a = packs()
        for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") == id) return a.getJSONObject(i)
        return null
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        return when (matcher.match(uri)) {
            1, 2 -> {
                val cols = arrayOf("sticker_pack_identifier","sticker_pack_name","sticker_pack_publisher","sticker_pack_icon","android_play_store_link","ios_app_download_link","sticker_pack_publisher_email","sticker_pack_publisher_website","sticker_pack_privacy_policy_website","sticker_pack_license_agreement_website","image_data_version","whatsapp_will_not_cache_stickers","animated_sticker_pack")
                val c = MatrixCursor(cols); val all = packs()
                for (i in 0 until all.length()) {
                    val p = all.getJSONObject(i)
                    if (matcher.match(uri) == 2 && p.optString("id") != uri.lastPathSegment) continue
                    c.addRow(arrayOf(p.optString("id"),p.optString("name"),p.optString("author"),"tray.png","","","","","","","1",0,0))
                }
                c
            }
            3 -> {
                val c = MatrixCursor(arrayOf("sticker_file_name","sticker_emoji","sticker_accessibility_text"))
                val p = pack(uri.lastPathSegment ?: "") ?: return c
                File(p.optString("dir")).listFiles { f -> f.extension == "webp" }?.sortedBy { it.name }?.forEach { f -> c.addRow(arrayOf(f.name,"😀","Adesivo")) }
                c
            }
            else -> throw IllegalArgumentException("URI non supportato: $uri")
        }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        if (matcher.match(uri) != 4) return null
        val id = uri.pathSegments.getOrNull(1) ?: throw FileNotFoundException()
        val filename = uri.lastPathSegment ?: throw FileNotFoundException()
        val p = pack(id) ?: throw FileNotFoundException()
        val file = File(p.optString("dir"), filename)
        if (!file.isFile || (!filename.endsWith(".webp") && filename != "tray.png")) throw FileNotFoundException()
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        1 -> "vnd.android.cursor.dir/vnd.$authority.metadata"
        2 -> "vnd.android.cursor.item/vnd.$authority.metadata"
        3 -> "vnd.android.cursor.dir/vnd.$authority.stickers"
        4 -> if (uri.lastPathSegment == "tray.png") "image/png" else "image/webp"
        else -> "application/octet-stream"
    }
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
