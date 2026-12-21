package com.zhmed.rustyfiles

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import org.json.JSONArray
import java.io.File

class MainActivity : Activity() {
    private lateinit var pathView: TextView
    private lateinit var listView: ListView
    private var currentDir: File = Environment.getExternalStorageDirectory()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(24, 48, 24, 24)
        }

        val header = TextView(this).apply {
            text = NativeBridge.version()
            setTextColor(Color.parseColor("#FF8C42"))
            textSize = 18f
        }

        pathView = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(0, 8, 0, 12)
        }

        val upBtn = Button(this).apply {
            text = "⬆ Up One Folder"
            setOnClickListener {
                currentDir.parentFile?.let {
                    currentDir = it
                    loadDir()
                }
            }
        }

        listView = ListView(this)
        root.addView(header)
        root.addView(pathView)
        root.addView(upBtn)
        root.addView(listView)
        setContentView(root)

        ensureStoragePermission()
        loadDir()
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
        val items = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            items.add(arr.getString(i))
        }
        items.sort()

        listView.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            items
        )
        listView.setOnItemClickListener { _, _, position, _ ->
            val target = File(currentDir, items[position])
            if (target.isDirectory) {
                currentDir = target
                loadDir()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadDir()
    }
}
