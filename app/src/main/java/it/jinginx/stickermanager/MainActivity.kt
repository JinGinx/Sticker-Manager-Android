package it.jinginx.stickermanager

import androidx.activity.ComponentActivity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var root: LinearLayout
    private val prefs by lazy { getSharedPreferences("packs", MODE_PRIVATE) }
    private var pendingName = ""
    private var pendingAuthor = ""
    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val pack = createPack(pendingName, pendingAuthor)
        var added = 0
        uris.take(30).forEach { uri ->
            try {
                val input = contentResolver.openInputStream(uri) ?: return@forEach
                val source = input.use { BitmapFactory.decodeStream(it) } ?: return@forEach
                val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val scale = maxOf(512f/source.width, 512f/source.height)
                val w = source.width * scale; val h = source.height * scale
                val dst = Rect(((512-w)/2).toInt(), ((512-h)/2).toInt(), ((512+w)/2).toInt(), ((512+h)/2).toInt())
                canvas.drawBitmap(source, null, dst, null)
                val f = File(pack.second, "sticker_${added+1}.webp")
                var quality = 88
                var bytes = java.io.ByteArrayOutputStream()
                do {
                    bytes = java.io.ByteArrayOutputStream()
                    out.compress(Bitmap.CompressFormat.WEBP, quality, bytes)
                    quality -= 8
                } while (bytes.size() > 100 * 1024 && quality >= 32)
                f.writeBytes(bytes.toByteArray())
                source.recycle(); out.recycle(); added++
            } catch (_: Exception) { }
        }
        if (added > 0) {
            val first = File(pack.second, "sticker_1.webp")
            BitmapFactory.decodeFile(first.absolutePath)?.let { bmp ->
                val tray = Bitmap.createScaledBitmap(bmp, 96, 96, true)
                File(pack.second, "tray.png").outputStream().use { tray.compress(Bitmap.CompressFormat.PNG, 100, it) }
                tray.recycle(); bmp.recycle()
            }
            savePack(pack.first)
            render()
            Toast.makeText(this, "Creato pacchetto con $added adesivi", Toast.LENGTH_LONG).show()
        } else {
            pack.second.deleteRecursively()
            Toast.makeText(this, "Non è stato possibile leggere le immagini", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }

    private fun createPack(name: String, author: String): Pair<JSONObject, File> {
        val id = UUID.randomUUID().toString().replace("-", "").take(12)
        val dir = File(filesDir, "packs/$id").apply { mkdirs() }
        val obj = JSONObject().put("id", id).put("name", name).put("author", author).put("dir", dir.absolutePath)
        return obj to dir
    }

    private fun savePack(pack: JSONObject) {
        val arr = JSONArray(prefs.getString("list", "[]"))
        arr.put(pack); prefs.edit().putString("list", arr.toString()).apply()
        contentResolver.notifyChange(Uri.parse("content://${BuildConfig.CONTENT_PROVIDER_AUTHORITY}/metadata"), null)
    }

    private fun packs(): JSONArray = JSONArray(prefs.getString("list", "[]"))

    private fun render() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 28, 24, 24); setBackgroundColor(0xFFF6F4EF.toInt()) }
        root.addView(TextView(this).apply { text = "🎨 Sticker Manager"; textSize = 26f; setTextColor(0xFF17324D.toInt()); gravity = Gravity.CENTER; setPadding(0,0,0,16) })
        root.addView(TextView(this).apply { text = "Crea i tuoi pacchetti di adesivi"; textSize = 16f; gravity = Gravity.CENTER; setPadding(0,0,0,20) })
        root.addView(Button(this).apply { text = "＋ Crea nuovo pacchetto"; setOnClickListener { newPackDialog() } }, LinearLayout.LayoutParams(-1, -2))
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (i in 0 until packs().length()) {
            val p = packs().getJSONObject(i)
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(0xFFFFFFFF.toInt()) }
            card.addView(TextView(this).apply { text = p.optString("name"); textSize = 19f; setTextColor(0xFF17324D.toInt()) })
            card.addView(TextView(this).apply { text = "Autore: ${p.optString("author")} · ${File(p.optString("dir")).listFiles { f -> f.extension == "webp" }?.size ?: 0} adesivi"; textSize = 14f })
            card.addView(Button(this).apply { text = "Aggiungi a WhatsApp"; setOnClickListener { addToWhatsApp(p) } })
            card.addView(Button(this).apply { text = "Elimina pacchetto"; setOnClickListener { AlertDialog.Builder(this@MainActivity).setMessage("Eliminare questo pacchetto?").setNegativeButton("Annulla", null).setPositiveButton("Elimina") { _, _ -> deletePack(p); render() }.show() } })
            val lp = LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,12,0,0); list.addView(card,lp)
        }
        scroll.addView(list); root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
    }

    private fun newPackDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,8,24,0) }
        val name = EditText(this).apply { hint = "Nome del pacchetto" }
        val author = EditText(this).apply { hint = "Autore" }
        box.addView(name); box.addView(author)
        AlertDialog.Builder(this).setTitle("Nuovo pacchetto").setView(box).setNegativeButton("Annulla", null).setPositiveButton("Scegli immagini") { _, _ ->
            pendingName = name.text.toString().trim().ifBlank { "I miei adesivi" }
            pendingAuthor = author.text.toString().trim().ifBlank { "Sticker Manager" }
            picker.launch(arrayOf("image/*"))
        }.show()
    }

    private fun addToWhatsApp(p: JSONObject) {
        val count = File(p.optString("dir")).listFiles { f -> f.extension == "webp" }?.size ?: 0
        if (count !in 3..30) { AlertDialog.Builder(this).setMessage("WhatsApp richiede da 3 a 30 adesivi per pacchetto. Questo pacchetto ne contiene $count.").setPositiveButton("OK", null).show(); return }
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
            putExtra("sticker_pack_id", p.getString("id"))
            putExtra("sticker_pack_authority", BuildConfig.CONTENT_PROVIDER_AUTHORITY)
            putExtra("sticker_pack_name", p.getString("name"))
        }
        try { startActivity(intent) } catch (_: Exception) { Toast.makeText(this, "WhatsApp non trovato. Installa o aggiorna WhatsApp.", Toast.LENGTH_LONG).show() }
    }

    private fun deletePack(p: JSONObject) {
        File(p.optString("dir")).deleteRecursively()
        val old = packs(); val fresh = JSONArray()
        for (i in 0 until old.length()) if (old.getJSONObject(i).optString("id") != p.optString("id")) fresh.put(old.getJSONObject(i))
        prefs.edit().putString("list", fresh.toString()).apply()
    }
}
