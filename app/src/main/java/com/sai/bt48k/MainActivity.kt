package com.sai.bt48k

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var enableSwitch: androidx.appcompat.widget.SwitchCompat
    private lateinit var applyButton: Button

    private val permissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.status)
        enableSwitch = findViewById(R.id.enable_switch)
        applyButton = findViewById(R.id.apply_now)

        enableSwitch.isChecked = Prefs.enabled(this)
        enableSwitch.setOnCheckedChangeListener { _, checked -> Prefs.setEnabled(this, checked) }

        applyButton.setOnClickListener { forceNow() }

        if (!hasPermission()) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        if (!hasPermission()) {
            statusText.text = getString(R.string.status_no_permission)
            applyButton.isEnabled = false
            return
        }
        applyButton.isEnabled = true
        statusText.text = getString(R.string.status_probing)
        RateEnforcer.connectedA2dpDevice(this) { a2dp, device ->
            runOnUiThread {
                if (a2dp == null || device == null) {
                    statusText.text = getString(R.string.status_no_device)
                    return@runOnUiThread
                }
                statusText.text = describe(a2dp, device)
            }
        }
    }

    private fun describe(a2dp: BluetoothA2dp, device: BluetoothDevice): String {
        val status = try {
            a2dp.getCodecStatus(device)
        } catch (e: Exception) {
            null
        }
        val current = status?.codecConfig
        return buildString {
            appendLine(getString(R.string.status_device, device.prettyName()))
            if (current != null) {
                appendLine(
                    getString(
                        R.string.status_codec,
                        RateEnforcer.codecName(current.codecType),
                        RateEnforcer.sampleRateLabel(current.sampleRate)
                    )
                )
                val remote = status.codecsRemoteCapabilities
                    .firstOrNull { it.codecType == current.codecType }?.sampleRates ?: 0
                appendLine(getString(R.string.status_remote_rates, RateEnforcer.sampleRateLabel(remote)))
            } else {
                appendLine(getString(R.string.status_no_codec))
            }
            appendLine(getString(R.string.status_hint))
        }
    }

    private fun forceNow() {
        if (!hasPermission()) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        statusText.text = getString(R.string.status_applying)
        RateEnforcer.connectedA2dpDevice(this) { a2dp, device ->
            val result = if (a2dp == null || device == null) {
                RateEnforcer.Result.Skipped(getString(R.string.status_no_device_short))
            } else {
                RateEnforcer.force48k(a2dp, device)
            }
            runOnUiThread {
                statusText.text = when (result) {
                    is RateEnforcer.Result.Applied ->
                        getString(R.string.result_applied, result.codecName)
                    is RateEnforcer.Result.Skipped ->
                        getString(R.string.result_skipped, result.reason)
                    is RateEnforcer.Result.Failed ->
                        getString(R.string.result_failed, result.message)
                }
                refresh()
            }
        }
    }
}
