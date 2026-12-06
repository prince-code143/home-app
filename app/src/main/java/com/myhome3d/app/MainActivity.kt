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
import java.util.Locale

private val navy = Color.rgb(7, 21, 47)
private val panel = Color.rgb(18, 40, 82)
private val blue = Color.rgb(20, 145, 255)
private val pale = Color.rgb(231, 239, 255)
private val muted = Color.rgb(151, 174, 207)
private val cyan = Color.rgb(37, 211, 220)
private fun rounded(color: Int, radius: Float = 22f) = android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius = radius; setStroke(1, Color.argb(35, 180, 215, 255)) }

class RoomData(var name: String, var kind: String) {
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

    private val pickPlan = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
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
            saveState(); renderRoom()
            Toast.makeText(this, "$pendingSurface photo saved", Toast.LENGTH_SHORT).show()
        } else {
            pendingPhotoFile?.delete()
            Toast.makeText(this, "Photo capture cancelled. Please try again.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadState()
        renderHome()
    }

    private fun base(title: String): LinearLayout {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(navy); setPadding(18, 20, 18, 28) }
        val scroller = ScrollView(this).apply { addView(root) }
        setContentView(scroller)
        val brand = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(14, 12, 14, 12); background = rounded(panel, 24f) }
        val mark = TextView(this).apply { text = "⌂"; textSize = 30f; setTextColor(cyan); setPadding(0,0,12,0) }
        brand.addView(mark)
        val brandText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brandText.addView(TextView(this).apply { text = "MY HOME 3D"; textSize = 12f; letterSpacing = .18f; setTextColor(cyan); setTypeface(typeface, Typeface.BOLD) })
        brandText.addView(TextView(this).apply { text = title; textSize = 19f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) })
        brand.addView(brandText, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(brand, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 })
        return root
    }
    private fun text(parent: LinearLayout, value: String, size: Int = 15, color: Int = pale, bold: Boolean = false) {
        parent.addView(TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD); setPadding(2, 7, 2, 7) })
    }
    private fun button(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply { text = label; isAllCaps = false; textSize = 14f; setTextColor(Color.WHITE); background = rounded(blue, 18f); elevation = 2f; setPadding(18, 13, 18, 13); gravity = Gravity.CENTER_VERTICAL; setOnClickListener { action() } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 6; bottomMargin = 5 })
    }
    private fun card(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply { text = label; textSize = 16f; setTextColor(Color.WHITE); setPadding(16, 15, 16, 15); background = rounded(panel, 20f) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
    }

    private fun renderHome() {
        val p = base("⌂  My Home 3D")
        text(p, "SMART SPACE DESIGN  •  SCAN  •  BUILD  •  EXPLORE", 12, cyan, true)
        text(p, "●  OFFLINE WORKSPACE     •     LOCAL PROJECT STORAGE", 11, Color.rgb(93, 225, 170), true)
        card(p, "01  /  FLOOR PLAN IMPORT")
        button(p, if (floorPlan == null) "Choose floor plan image" else "Change floor plan image") { pickPlan.launch(arrayOf("image/*")) }
        val plan = floorPlan
        if (plan != null) {
            try {
                val image = ImageView(this).apply {
                    setImageURI(Uri.parse(plan)); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.WHITE); setPadding(4,4,4,4)
                }
                p.addView(image, LinearLayout.LayoutParams(-1, 260).apply { topMargin = 8 })
                text(p, "Floor plan preview • Use the drawing as your room reference", 12, Color.LTGRAY)
            } catch (_: Exception) { text(p, "Could not display this image. Please choose it again.", 12, Color.YELLOW) }
        } else text(p, "No floor plan selected yet.", 13, Color.LTGRAY)
        card(p, "02  /  ROOM BUILDER")
        if (rooms.isEmpty()) text(p, "Your project is ready. Add rooms from your own floor plan to begin building the digital home.", 13, muted)
        rooms.forEachIndexed { i, r ->
            val status = if (r.done() == 6) "✓ Complete" else "${r.done()}/6 surfaces"
            button(p, "${r.name}  •  $status") { selected = i; renderRoom() }
            button(p, "Edit / Rename / Delete  •  ${r.name}") { manageRoom(i) }
        }
        button(p, "+ Add room") { addRoomDialog() }
        card(p, "03  /  3D HOME STUDIO")
        button(p, "Open combined home overview") { renderCombined() }
        text(p, "Room scans and dimensions are saved locally. This version makes dimension-based room models; it does not claim photo-to-accurate-3D reconstruction.", 12, Color.YELLOW)
    }

    private fun renderRoom() {
        if (selected !in rooms.indices) { renderHome(); return }
        val r = rooms[selected]
        val p = base("${r.name}  •  Room scan")
        button(p, "← Back to home") { renderHome() }
        text(p, "GUIDED SIX-SURFACE CAPTURE", 18, Color.WHITE, true)
        text(p, "Move around the room and capture each surface. The camera opens for every capture.", 13, Color.LTGRAY)
        val names = listOf("Left Wall", "Right Wall", "Front Wall", "Back Wall", "Floor", "Ceiling")
        names.forEach { s ->
            val done = r.surfaces.contains(s)
            button(p, (if (done) "✓  " else "○  ") + s + if (done) " • captured (retake)" else " • capture") { capture(s) }
            val path = r.photos[s]
            if (path != null && File(path).exists()) {
                val preview = ImageView(this).apply { setImageURI(Uri.fromFile(File(path))); adjustViewBounds = true; maxHeight = 130; scaleType = ImageView.ScaleType.CENTER_CROP }
                p.addView(preview, LinearLayout.LayoutParams(-1, 110))
            }
        }
        card(p, "SCAN COMPLETION  •  ${r.done()} / 6 SURFACES")
        p.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 6; progress = r.done(); progressTintList = android.content.res.ColorStateList.valueOf(Color.GREEN)
        }, LinearLayout.LayoutParams(-1, 18))
        button(p, "Set measured room dimensions") { dimensionsDialog(r) }
        button(p, "Create dimension-based 3D room") { generateRoom(r) }
        text(p, "Important: these are reference photos, not depth measurements. Real-world dimensions must be measured and entered for scale. Accurate automatic photo reconstruction is not included.", 12, Color.YELLOW)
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

    private fun manageRoom(index: Int) {
        val r = rooms[index]
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 5, 20, 5) }
        val name = field(box, "Room name", r.name)
        val kind = roomTypeSpinner(box, r.kind)
        AlertDialog.Builder(this).setTitle("Edit room").setView(box)
            .setNeutralButton("Delete") { _, _ ->
                AlertDialog.Builder(this).setTitle("Delete ${r.name}?").setMessage("This removes its saved scan data from this project.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                        rooms.removeAt(index); selected = 0; saveState(); renderHome()
                    }.show()
            }.setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                r.name = name.text.toString().trim().ifBlank { r.name }
                r.kind = kind.selectedItem?.toString() ?: "Other"
                saveState(); renderHome()
            }.show()
    }

    private fun dimensionsDialog(r: RoomData) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 5, 20, 5) }
        val w = field(box, "WIDTH  ·  Left to right (metres)", r.width.toString())
        val h = field(box, "HEIGHT  ·  Floor to ceiling (metres)", r.height.toString())
        val d = field(box, "DEPTH  ·  Front to back (metres)", r.length.toString())
        text(box, "Enter the measured internal room size. All values are in metres (m).", 12, muted)
        AlertDialog.Builder(this).setTitle("ROOM DIMENSIONS  /  ${r.name}").setView(box).setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
            r.width = w.text.toString().toDoubleOrNull()?.coerceIn(1.0, 30.0) ?: r.width
            r.height = h.text.toString().toDoubleOrNull()?.coerceIn(1.8, 8.0) ?: r.height
            r.length = d.text.toString().toDoubleOrNull()?.coerceIn(1.0, 30.0) ?: r.length
            saveState(); Toast.makeText(this, "Dimensions saved", Toast.LENGTH_SHORT).show()
        }.show()
    }
    private fun field(parent: LinearLayout, label: String, value: String): EditText {
        parent.addView(TextView(this).apply { text = label; textSize = 13f; setTypeface(typeface, Typeface.BOLD); setTextColor(cyan); setPadding(2, 12, 2, 3) })
        return EditText(this).also { it.setSingleLine(); it.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; it.setText(value); it.textSize = 17f; setTextColor(Color.WHITE); setHintTextColor(muted); setPadding(14, 10, 14, 10); background = rounded(panel, 14f); parent.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 5 }) }
    }

    private fun roomTypeSpinner(parent: LinearLayout, selectedValue: String): Spinner {
        parent.addView(TextView(this).apply { text = "ROOM TYPE  /  SELECT CATEGORY"; textSize = 13f; setTypeface(typeface, Typeface.BOLD); setTextColor(cyan); setPadding(2, 12, 2, 4) })
        val options = listOf("Bedroom", "Living Room", "Kitchen", "Bathroom", "Dining Room", "Balcony", "Study / Office", "Garage", "Store Room", "Corridor", "Other")
        return Spinner(this).also { spinner ->
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
            spinner.setSelection(options.indexOf(selectedValue).let { if (it < 0) options.lastIndex else it })
            parent.addView(spinner, LinearLayout.LayoutParams(-1, 52))
        }
    }

    private fun addRoomDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 5, 20, 5) }
        val name = field(box, "Room name", "")
        val kind = roomTypeSpinner(box, "Bedroom")
        AlertDialog.Builder(this).setTitle("Add a room").setView(box).setNegativeButton("Cancel", null).setPositiveButton("Add") { _, _ ->
            val n = name.text.toString().trim()
            if (n.isNotEmpty()) { rooms.add(RoomData(n, kind.selectedItem?.toString() ?: "Other")); saveState(); renderHome() }
        }.show()
    }

    private fun generateRoom(r: RoomData) {
        val file = File(filesDir, "${safe(r.name)}.obj")
        file.writeText(objFor(r))
        val p = base("3D ROOM PREVIEW")
        text(p, "${r.name}  •  WIDTH ${r.width}m  ×  HEIGHT ${r.height}m  ×  DEPTH ${r.length}m", 16, Color.WHITE, true)
        p.addView(RoomPreview(this, r), LinearLayout.LayoutParams(-1, 420))
        text(p, "OBJ saved locally: ${file.name}", 12, Color.GREEN)
        button(p, "Share / Export OBJ") {
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Export 3D model"))
        }
        button(p, "Back to room") { renderRoom() }
    }

    private fun renderCombined() {
        val p = base("COMBINED HOME OVERVIEW")
        text(p, "Saved rooms and scan status", 15, Color.LTGRAY)
        rooms.forEach { r -> card(p, "${r.name}  •  W ${r.width}m  /  H ${r.height}m  /  D ${r.length}m  •  ${r.done()}/6 captures") }
        text(p, "This is a room list, not yet a spatially aligned single-house 3D model. Room placement against the floor-plan drawing still needs to be set manually in a future version.", 12, Color.YELLOW)
        button(p, "Back to home") { renderHome() }
    }

    private fun objFor(r: RoomData): String {
        val x = r.width.toFloat(); val y = r.height.toFloat(); val z = r.length.toFloat()
        return """# My Home 3D dimension-based room (metres)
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
        super.onDraw(canvas); canvas.drawColor(Color.rgb(9, 25, 55))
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
