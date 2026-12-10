package com.sai.bt48k

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Fires whenever a Bluetooth device connects (ACL level) or when the A2DP
 * profile itself transitions to connected, then re-applies the 48 kHz codec
 * preference for the device.
 */
class BtConnectReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.enabled(context)) return

        val action = intent.action ?: return
        val a2dpNowConnected =
            action == BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED &&
                intent.getIntExtra(BluetoothA2dp.EXTRA_STATE, -1) == BluetoothA2dp.STATE_CONNECTED
        val aclConnected = action == BluetoothDevice.ACTION_ACL_CONNECTED
        if (!a2dpNowConnected && !aclConnected) return

        @Suppress("DEPRECATION")
        val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return

        val result = goAsync()
        val appContext = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        val adapter = BluetoothAdapter.getDefaultAdapter()

        if (adapter == null || !adapter.isEnabled) {
            result.finish()
            return
        }

        var done = false
        val finishOnce = Runnable {
            if (!done) {
                done = true
                result.finish()
            }
        }

        val timeout = Runnable {
            Log.w(TAG, "Timed out binding A2DP proxy for ${device.prettyName()}")
            finishOnce.run()
        }

        adapter.getProfileProxy(appContext, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                main.removeCallbacks(timeout)
                val a2dp = proxy as BluetoothA2dp
                val res = RateEnforcer.force48k(a2dp, device)
                log(res, device)
                main.postDelayed({
                    try {
                        adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp)
                    } catch (_: Exception) {
                    }
                    finishOnce.run()
                }, 250)
            }

            override fun onServiceDisconnected(profile: Int) = Unit
        }, BluetoothProfile.A2DP)

        main.postDelayed(timeout, 8000)
    }

    private fun log(res: RateEnforcer.Result, device: BluetoothDevice) {
        when (res) {
            is RateEnforcer.Result.Applied ->
                Log.i(TAG, "48 kHz applied: ${res.codecName} -> ${device.prettyName()}")
            is RateEnforcer.Result.Skipped -> Log.i(TAG, "Skipped: ${res.reason}")
            is RateEnforcer.Result.Failed -> Log.w(TAG, "Failed: ${res.message}")
        }
    }

    companion object {
        private const val TAG = "Bt48k"
    }
}
