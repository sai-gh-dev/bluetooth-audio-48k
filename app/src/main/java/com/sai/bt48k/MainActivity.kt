package com.sai.bt48k

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val permissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) refresh() else statusText.text = getString(R.string.no_permission)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.status)
        findViewById<Button>(R.id.refresh).setOnClickListener {
            if (hasPermission()) refresh() else permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }

        if (hasPermission()) refresh() else {
            statusText.text = getString(R.string.need_permission)
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasPermission()) refresh()
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        statusText.text = getString(R.string.probing)
        CodecReader.connectedA2dpDevices(this) { a2dp, devices ->
            val text = buildString {
                if (a2dp == null || devices.isEmpty()) {
                    appendLine(getString(R.string.no_device))
                } else {
                    devices.forEach { device ->
                        val info = CodecReader.read(a2dp, device)
                        appendLine(getString(R.string.device_line, info.deviceName))
                        appendLine("   " + info.detail)
                        appendLine()
                    }
                }
                appendLine(getString(R.string.hint_96))
                appendLine()
                appendLine(getString(R.string.guide_title))
                appendLine(getString(R.string.guide_steps))
            }
            runOnUiThread { statusText.text = text }
        }
    }
}
