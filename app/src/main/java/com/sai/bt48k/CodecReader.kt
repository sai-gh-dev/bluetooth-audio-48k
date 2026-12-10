package com.sai.bt48k

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothCodecStatus
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context

/**
 * Reads the negotiated A2DP codec and sample rate of connected devices.
 *
 * BluetoothA2dp.getCodecStatus() is a @SystemApi, so it is invoked
 * reflectively: on most devices it resolves (hidden-API greylist), and when a
 * build blocks it we degrade to a clear message instead of failing.
 */
object CodecReader {

    data class Info(val deviceName: String, val detail: String)

    fun connectedA2dpDevices(context: Context, callback: (BluetoothA2dp?, List<BluetoothDevice>) -> Unit) {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            callback(null, emptyList())
            return
        }
        adapter.getProfileProxy(context.applicationContext, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val a2dp = proxy as BluetoothA2dp
                val devices = try {
                    a2dp.connectedDevices
                } catch (e: SecurityException) {
                    emptyList<BluetoothDevice>()
                }
                callback(a2dp, devices)
            }

            override fun onServiceDisconnected(profile: Int) = Unit
        }, BluetoothProfile.A2DP)
    }

    fun read(a2dp: BluetoothA2dp, device: BluetoothDevice): Info {
        val name = device.prettyName()
        return try {
            val method = BluetoothA2dp::class.java
                .getMethod("getCodecStatus", BluetoothDevice::class.java)
            val status = method.invoke(a2dp, device) as? BluetoothCodecStatus
            val config = status?.codecConfig
            if (config == null) {
                Info(name, "pas encore d'information codec (écoutez un son puis actualisez)")
            } else {
                val remoteRates = status.codecsRemoteCapabilities
                    .firstOrNull { it.codecType == config.codecType }
                    ?.sampleRate ?: 0
                Info(
                    name,
                    "${codecName(config.codecType)} @ ${rateLabel(config.sampleRate)}" +
                        " — accepté par l'appareil : ${rateLabel(remoteRates)}"
                )
            }
        } catch (e: Exception) {
            Info(
                name,
                "lecture bloquée par Android (API système). Vérifiez avec : " +
                    "adb shell dumpsys bluetooth_manager | grep -i -A3 codec"
            )
        }
    }

    fun codecName(type: Int): String = when (type) {
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_SBC -> "SBC"
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_AAC -> "AAC"
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX -> "aptX"
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX_HD -> "aptX HD"
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC -> "LDAC"
        BluetoothCodecConfig.SOURCE_CODEC_TYPE_LC3 -> "LC3"
        else -> "codec #$type"
    }

    fun rateLabel(mask: Int): String {
        val rates = mutableListOf<String>()
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_44100 != 0) rates.add("44,1")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_48000 != 0) rates.add("48")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_88200 != 0) rates.add("88,2")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_96000 != 0) rates.add("96")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_176400 != 0) rates.add("176,4")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_192000 != 0) rates.add("192")
        return if (rates.isEmpty()) "inconnu (0x${mask.toString(16)})" else rates.joinToString("/") + " kHz"
    }

    fun BluetoothDevice.prettyName(): String = try {
        name ?: address
    } catch (e: SecurityException) {
        address
    }
}
