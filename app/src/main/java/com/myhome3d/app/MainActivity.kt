package com.myhome3d.app

import android.app.*
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private val navy = Color.rgb(7, 21, 47)
private val panel = Color.rgb(18, 40, 82)
private val blue = Color.rgb(20, 145, 255)
private val pale = Color.rgb(231, 239, 255)

class RoomData(val name: String, val kind: String) {
    val surfaces = linkedSetOf<String>()
    var width = 4.0
    var length = 4.0
    var height = 2.8
    val photos = mutableMapOf<String, String>()
    fun done() = surfaces.size
}

class MainActivity : ComponentActivity() {
    private val rooms = mutableListOf<RoomData>()
    private var selected = 0
    private var floorPlan: String? = null
    private lateinit var root: LinearLayout
    private var pendingSurface = ""
    private var pendingPhotoFile: File? = null

    private val pickPlan = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            floorPlan = uri.toString(); saveState(); renderHome()
        }
    }
    private val takePhoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && selected in rooms.indices) {
            val r = rooms[selected]
            r.surfaces.add(pendingSurface)
            pendingPhotoFile?.let { r.photos[pendingSurface] = it.absolutePath }
            saveState(); renderScanner()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadState()
        if (rooms.isEmpty()) {
            rooms.addAll(listOf(RoomData("Room 1", "Bedroom"), RoomData("Room 2", "Bedroom"), RoomData("Room 3", "Living Room"), RoomData("Kitchen", "Kitchen"), RoomData("Bathroom", "Bathroom")))
        }
        renderHome()
    }

    private fun base(title: String): LinearLayout {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(navy); setPadding(18, 18, 18, 18) }
        val scroller = ScrollView(this).apply { addView(root) }
        setContentView(scroller)
        text(root, title, 27, Color.WHITE, true)
        return root
    }

    private fun text(parent: LinearLayout, value: String, size: Int = 15, color: Int = pale, bold: Boolean = false) {
        parent.addView(TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD); setPadding(2, 7, 2, 7) })
    }
    private fun button(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply { text = label; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(blue)); setOnClickListener { action() } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 7; bottomMargin = 5 })
    }
    private fun card(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply { text = label; textSize = 16f; setTextColor(Color.WHITE); setPadding(13, 12, 13, 12); setBackgroundColor(panel) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
    }

    private fun renderHome() {
        val p = base("⌂  My Home 3D")
        text(p, "SCAN  •  BUILD  •  EXPLORE", 13, Color.LTGRAY)
        text(p, "●  OFFLINE MODE — No account, cloud or AI connection", 13, Color.GREEN, true)
        card(p, "1   FLOOR PLAN")
        text(p, if (floorPlan == null) "No plan uploaded yet" else "Floor plan selected ✓")
        button(p, if (floorPlan == null) "Upload 2D Floor Plan" else "Change Floor Plan") { pickPlan.launch("image/*") }
        card(p, "2   SELECT ROOM TO SCAN")
        rooms.forEachIndexed { i, r ->
            val status = if (r.done() == 6) "✓ Complete" else "${r.done()}/6 surfaces"
            button(p, "${r.name}  •  ${r.kind}  •  $status") { selected = i; renderRoom() }
        }
        button(p, "+ Add another room") { addRoomDialog() }
        card(p, "PROJECT")
        button(p, "Open combined 3D preview") { renderCombined() }
        text(p, "Data is saved on this phone. Exported OBJ files can be uploaded to GitHub or opened in a 3D viewer.", 12, Color.LTGRAY)
    }

    private fun renderRoom() {
        val r = rooms[selected]
        val p = base("${r.name}  •  ${r.kind}")
        button(p, "← Back to home") { renderHome() }
        text(p, "GUIDED SURFACE CAPTURE", 18, Color.WHITE, true)
        text(p, "Choose one surface, point the camera at it and take a reference photo. Repeat for all six surfaces.", 13, Color.LTGRAY)
        val names = listOf("Left Wall", "Right Wall", "Front Wall", "Back Wall", "Floor", "Ceiling")
        names.forEach { s ->
            val done = r.surfaces.contains(s)
            button(p, (if (done) "✓  " else "○  ") + s + if (done) "  • captured" else "  • capture") { capture(s) }
        }
        card(p, "SCAN PROGRESS  •  ${r.done()} / 6")
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 6; this.progress = r.done(); progressTintList = android.content.res.ColorStateList.valueOf(Color.GREEN) }
        p.addView(progress, LinearLayout.LayoutParams(-1, 18))
        button(p, "Enter room dimensions") { dimensionsDialog(r) }
        button(p, "Generate basic 3D room + OBJ") { generateRoom(r) }
        text(p, "Note: the photos are stored locally as scan references. This starter build does not infer exact geometry from photos; enter measured dimensions for the room model.", 12, Color.YELLOW)
    }

    private fun capture(surface: String) {
        pendingSurface = surface
        try {
            val dir = getExternalFilesDir("Pictures") ?: filesDir
            dir.mkdirs()
            val f = File(dir, "room${selected + 1}_${surface.replace(" ", "_")}_${System.currentTimeMillis()}.jpg")
            pendingPhotoFile = f
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", f)
            takePhoto.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Camera could not start: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun dimensionsDialog(r: RoomData) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 5, 20, 5) }
        val w = field(box, "Width (metres)", r.width.toString())
        val l = field(box, "Length (metres)", r.length.toString())
        val h = field(box, "Height (metres)", r.height.toString())
        AlertDialog.Builder(this).setTitle("${r.name} dimensions").setView(box).setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
            r.width = w.text.toString().toDoubleOrNull()?.coerceIn(1.0, 30.0) ?: r.width
            r.length = l.text.toString().toDoubleOrNull()?.coerceIn(1.0, 30.0) ?: r.length
            r.height = h.text.toString().toDoubleOrNull()?.coerceIn(1.8, 8.0) ?: r.height
            saveState(); Toast.makeText(this, "Dimensions saved", Toast.LENGTH_SHORT).show()
        }.show()
    }
    private fun field(parent: LinearLayout, label: String, value: String): EditText {
        parent.addView(TextView(this).apply { text = label })
        return EditText(this).also { it.setSingleLine(); it.inputType = 8194; it.setText(value); parent.addView(it) }
    }

    private fun addRoomDialog() {
        val input = EditText(this).apply { hint = "e.g. Study Room" }
        AlertDialog.Builder(this).setTitle("Add room").setView(input).setNegativeButton("Cancel", null).setPositiveButton("Add") { _, _ ->
            val n = input.text.toString().trim(); if (n.isNotEmpty()) { rooms.add(RoomData(n, "Custom Room")); saveState(); renderHome() }
        }.show()
    }

    private fun generateRoom(r: RoomData) {
        val file = File(filesDir, "${safe(r.name)}.obj")
        file.writeText(objFor(r))
        val p = base("3D ROOM PREVIEW")
        text(p, "${r.name}  •  ${r.width}m × ${r.length}m × ${r.height}m", 16, Color.WHITE, true)
        p.addView(RoomPreview(this, r), LinearLayout.LayoutParams(-1, 420))
        text(p, "OBJ exported locally: ${file.name}", 12, Color.GREEN)
        button(p, "Share / Export OBJ") {
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Export 3D model"))
        }
        button(p, "Back to ${r.name}") { renderRoom() }
    }

    private fun renderCombined() {
        val p = base("COMBINED HOME PREVIEW")
        text(p, "Room layout overview", 15, Color.LTGRAY)
        rooms.forEach { r -> card(p, "${r.name}  •  ${r.width} × ${r.length} × ${r.height} m  •  ${r.done()}/6 captures") }
        text(p, "This overview lists each room independently. Automatic alignment to the uploaded drawing is not implemented in this starter version.", 12, Color.YELLOW)
        button(p, "Back to home") { renderHome() }
    }

    private fun objFor(r: RoomData): String {
        val x = r.width.toFloat(); val y = r.height.toFloat(); val z = r.length.toFloat()
        return """# My Home 3D basic room box (metres)
# Dimensions: ${r.width} x ${r.length} x ${r.height}
o ${safe(r.name)}
v 0 0 0
v $x 0 0
v $x 0 $z
v 0 0 $z
v 0 $y 0
v $x $y 0
v $x $y $z
v 0 $y $z
f 1 4 3 2
f 1 2 6 5
f 2 3 7 6
f 3 4 8 7
f 4 1 5 8
f 5 6 7 8
"""
    }
    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private fun saveState() {
        val json = JSONObject(); json.put("floorPlan", floorPlan ?: "")
        val arr = JSONArray()
        rooms.forEach { r ->
            val o = JSONObject().put("name", r.name).put("kind", r.kind).put("width", r.width).put("length", r.length).put("height", r.height)
            val ss = JSONArray(); r.surfaces.forEach { ss.put(it) }; o.put("surfaces", ss)
            val photos = JSONObject(); r.photos.forEach { (k,v) -> photos.put(k,v) }; o.put("photos", photos); arr.put(o)
        }
        json.put("rooms", arr)
        getSharedPreferences("myhome3d", MODE_PRIVATE).edit().putString("project", json.toString()).apply()
    }
    private fun loadState() {
        try {
            val raw = getSharedPreferences("myhome3d", MODE_PRIVATE).getString("project", null) ?: return
            val j = JSONObject(raw); floorPlan = j.optString("floorPlan").takeIf { it.isNotBlank() }
            val a = j.getJSONArray("rooms")
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i); val r = RoomData(o.getString("name"), o.optString("kind", "Room"))
                r.width = o.optDouble("width", 4.0); r.length = o.optDouble("length", 4.0); r.height = o.optDouble("height", 2.8)
                val ss = o.optJSONArray("surfaces") ?: JSONArray(); for (k in 0 until ss.length()) r.surfaces.add(ss.getString(k))
                val ph = o.optJSONObject("photos") ?: JSONObject(); ph.keys().forEach { key -> r.photos[key] = ph.getString(key) }
                rooms.add(r)
            }
        } catch (_: Exception) { rooms.clear() }
    }
}

private class RoomPreview(context: Context, private val room: RoomData) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(9, 25, 55))
        val cx = width * .5f; val cy = height * .57f
        val sx = (width * .12f / maxOf(room.width, room.length, 3.0)).toFloat()
        val a = room.width.toFloat() * sx * 1.3f; val b = room.length.toFloat() * sx * 1.3f; val h = room.height.toFloat() * sx * 1.7f
        val top = Path().apply { moveTo(cx, cy - b); lineTo(cx + a, cy - b * .5f); lineTo(cx, cy); lineTo(cx - a, cy - b * .5f); close() }
        val left = Path().apply { moveTo(cx - a, cy - b * .5f); lineTo(cx, cy); lineTo(cx, cy + h); lineTo(cx - a, cy - b * .5f + h); close() }
        val right = Path().apply { moveTo(cx + a, cy - b * .5f); lineTo(cx, cy); lineTo(cx, cy + h); lineTo(cx + a, cy - b * .5f + h); close() }
        paint.color = Color.rgb(205, 222, 244); canvas.drawPath(top, paint)
        paint.color = Color.rgb(93, 143, 205); canvas.drawPath(left, paint)
        paint.color = Color.rgb(43, 94, 157); canvas.drawPath(right, paint)
        paint.color = Color.WHITE; paint.textSize = 30f; paint.textAlign = Paint.Align.CENTER
        canvas.drawText(room.name, cx, height - 35f, paint)
        paint.textSize = 20f; canvas.drawText(String.format(Locale.US, "%.1fm × %.1fm × %.1fm", room.width, room.length, room.height), cx, height - 8f, paint)
    }
}
