package com.zhmed.rustyfiles

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import java.io.File
import java.util.Locale

data class RfItem(
    val name: String,
    val isDir: Boolean,
    val isHidden: Boolean,
    val size: Long,
    val ext: String
)

class MainActivity : Activity() {
    private val bgDark = Color.parseColor("#0F1115")
    private val bgPanel = Color.parseColor("#171A21")
    private val bgHover = Color.parseColor("#222631")
    private val accent = Color.parseColor("#FF8C42")
    private val textPrimary = Color.parseColor("#E6EAF2")
    private val textMuted = Color.parseColor("#8B93A7")

    private var currentDir: File = Environment.getExternalStorageDirectory()
    private var showHidden = false
    private var searchQuery = ""
    private var sidebarVisible = false
    private var allItems: List<RfItem> = emptyList()

    private lateinit var pathView: TextView
    private lateinit var statusView: TextView
    private lateinit var sidebar: LinearLayout
    private lateinit var listView: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgDark)
        }

        // Top PC-style toolbar
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(bgPanel)
            setPadding(16, 40, 16, 16)
        }

        val menuBtn = makeToolbarButton("☰") {
            sidebarVisible = !sidebarVisible
            sidebar.visibility = if (sidebarVisible) View.VISIBLE else View.GONE
        }
        val upBtn = makeToolbarButton("↑") {
            currentDir.parentFile?.let {
                currentDir = it
                loadDir()
            }
        }
        val title = TextView(this).apply {
            text = " ${NativeBridge.version()}"
            setTextColor(accent)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hiddenBtn = makeToolbarButton("👁") {
            showHidden = !showHidden
            renderList()
        }
        val refreshBtn = makeToolbarButton("↻") { loadDir() }

        toolbar.addView(menuBtn)
        toolbar.addView(upBtn)
        toolbar.addView(title)
        toolbar.addView(hiddenBtn)
        toolbar.addView(refreshBtn)

        // Path + Search bar
        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#13161C"))
            setPadding(20, 10, 20, 12)
        }
        pathView = TextView(this).apply {
            setTextColor(textMuted)
            textSize = 12f
            setSingleLine(true)
        }
        val searchBox = EditText(this).apply {
            hint = "Filter current folder..."
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            textSize = 13f
            setPadding(20, 12, 20, 12)
            background = GradientDrawable().apply {
                setColor(bgHover)
                cornerRadius = 12f
            }
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    searchQuery = s?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""
                    renderList()
                }
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            })
        }
        barRow.addView(pathView)
        barRow.addView(searchBox)

        // Middle split: optional PC sidebar + file list
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgPanel)
            setPadding(12, 16, 12, 16)
            layoutParams = LinearLayout.LayoutParams(260, ViewGroup.LayoutParams.MATCH_PARENT)
            visibility = View.GONE
        }
        val extRoot = Environment.getExternalStorageDirectory()
        addPlace("Internal", extRoot)
        addPlace("Download", File(extRoot, "Download"))
        addPlace("Documents", File(extRoot, "Documents"))
        addPlace("Pictures", File(extRoot, "Pictures"))
        addPlace("Music", File(extRoot, "Music"))

        listView = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            dividerHeight = 0
        }

        content.addView(sidebar)
        content.addView(listView)

        // Status bar (bottom, like PC)
        statusView = TextView(this).apply {
            setBackgroundColor(bgPanel)
            setTextColor(textMuted)
            textSize = 11f
            setPadding(20, 10, 20, 18)
        }

        root.addView(toolbar)
        root.addView(barRow)
        root.addView(content)
        root.addView(statusView)
        setContentView(root)

        ensureStoragePermission()
        loadDir()
    }

    private fun makeToolbarButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textPrimary)
            textSize = 17f
            gravity = Gravity.CENTER
            setPadding(22, 8, 22, 8)
            background = GradientDrawable().apply {
                setColor(bgHover)
                cornerRadius = 10f
            }
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.setMargins(6, 0, 6, 0)
            layoutParams = lp
            setOnClickListener { onClick() }
        }
    }

    private fun addPlace(label: String, dir: File) {
        val btn = TextView(this).apply {
            text = "📁  $label"
            setTextColor(textPrimary)
            textSize = 13f
            setPadding(16, 18, 16, 18)
            setOnClickListener {
                if (dir.exists()) {
                    currentDir = dir
                    sidebarVisible = false
                    sidebar.visibility = View.GONE
                    loadDir()
                }
            }
        }
        sidebar.addView(btn)
    }

    private fun ensureStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun loadDir() {
        pathView.text = currentDir.absolutePath
        val rawJson = NativeBridge.listDir(currentDir.absolutePath)
        val arr = JSONArray(rawJson)
        val parsed = mutableListOf<RfItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            parsed.add(
                RfItem(
                    name = obj.getString("name"),
                    isDir = obj.getBoolean("is_dir"),
                    isHidden = obj.getBoolean("is_hidden"),
                    size = obj.getLong("size"),
                    ext = obj.optString("ext", "")
                )
            )
        }
        allItems = parsed
        renderList()
    }

    private fun renderList() {
        val filtered = allItems.filter {
            (showHidden || !it.isHidden) &&
                (searchQuery.isEmpty() || it.name.lowercase(Locale.ROOT).contains(searchQuery))
        }

        statusView.text = "${filtered.size} items  •  ${if (showHidden) "Hidden shown" else "Hidden off"}  •  ARM64 Rust core"

        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int = filtered.size
            override fun getItem(position: Int): Any = filtered[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val item = filtered[position]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(24, 18, 24, 18)
                    setBackgroundColor(if (position % 2 == 0) bgDark else Color.parseColor("#12151B"))
                }
                val icon = TextView(this@MainActivity).apply {
                    text = when {
                        item.isDir -> "📁"
                        item.ext in listOf("mp3", "wav", "flac", "ogg", "m4a") -> "🎵"
                        item.ext in listOf("png", "jpg", "jpeg", "webp", "gif") -> "🖼️"
                        item.ext in listOf("mp4", "mkv", "webm") -> "🎬"
                        item.ext in listOf("zip", "rar", "7z", "tar", "gz", "cbz") -> "📦"
                        item.ext == "apk" -> "🤖"
                        item.ext in listOf("rs", "py", "kt", "java", "js", "json", "xml", "md", "txt") -> "📄"
                        else -> "▫️"
                    }
                    textSize = 18f
                    setPadding(0, 0, 20, 0)
                }
                val nameCol = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val nameTv = TextView(this@MainActivity).apply {
                    text = item.name
                    setTextColor(if (item.isDir) Color.parseColor("#FFD2A8") else textPrimary)
                    textSize = 14f
                    setTypeface(null, if (item.isDir) Typeface.BOLD else Typeface.NORMAL)
                }
                val metaTv = TextView(this@MainActivity).apply {
                    text = if (item.isDir) "Folder" else "${item.ext.uppercase(Locale.ROOT).ifEmpty { "FILE" }}  •  ${formatSize(item.size)}"
                    setTextColor(textMuted)
                    textSize = 11f
                }
                nameCol.addView(nameTv)
                nameCol.addView(metaTv)
                row.addView(icon)
                row.addView(nameCol)
                return row
            }
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            val item = filtered[position]
            val target = File(currentDir, item.name)
            if (target.isDirectory) {
                currentDir = target
                loadDir()
            } else {
                showDetails(item, target)
            }
        }

        listView.setOnItemLongClickListener { _, _, position, _ ->
            val item = filtered[position]
            val target = File(currentDir, item.name)
            AlertDialog.Builder(this)
                .setTitle(item.name)
                .setItems(arrayOf("Details", "Delete")) { _, which ->
                    if (which == 0) {
                        showDetails(item, target)
                    } else if (which == 1) {
                        if (target.isDirectory) target.deleteRecursively() else target.delete()
                        loadDir()
                    }
                }
                .show()
            true
        }
    }

    private fun showDetails(item: RfItem, file: File) {
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setMessage("Path: ${file.absolutePath}\nType: ${if (item.isDir) "Folder" else item.ext}\nSize: ${formatSize(item.size)}")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb)
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
    }

    override fun onResume() {
        super.onResume()
        loadDir()
    }
}
