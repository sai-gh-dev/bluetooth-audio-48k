package com.sai.bt48k

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothCodecStatus
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context

/**
 * Forces the negotiated A2DP codec sample rate to 48 kHz using the public
 * [BluetoothA2dp.setCodecConfigPreference] API (Android 13+).
 */
object RateEnforcer {

    sealed class Result {
        data class Applied(val codecName: String) : Result()
        data class Skipped(val reason: String) : Result()
        data class Failed(val message: String) : Result()
    }

    fun force48k(a2dp: BluetoothA2dp, device: BluetoothDevice): Result {
        return try {
            val status: BluetoothCodecStatus = a2dp.getCodecStatus(device)
                ?: return Result.Skipped("No codec status yet for ${device.prettyName()}")

            val current = status.codecConfig
            val type = current.codecType
            val codecName = codecName(type)

            val localRates = status.codecsLocalCapabilities
                .firstOrNull { it.codecType == type }
                ?.sampleRates ?: current.sampleRate

            if (localRates and BluetoothCodecConfig.SAMPLE_RATE_48000 == 0) {
                return Result.Skipped(
                    "$codecName cannot negotiate 48 kHz (rates: ${sampleRateLabel(localRates)})"
                )
            }

            if (current.sampleRate == BluetoothCodecConfig.SAMPLE_RATE_48000) {
                return Result.Skipped("$codecName already at 48 kHz")
            }

            val preference = BluetoothCodecConfig.Builder()
                .setCodecType(type)
                .setSampleRate(BluetoothCodecConfig.SAMPLE_RATE_48000)
                .build()

            a2dp.setCodecConfigPreference(device, preference)
            Result.Applied(codecName)
        } catch (e: SecurityException) {
            Result.Failed("BLUETOOTH_CONNECT not granted: ${e.message}")
        } catch (e: Exception) {
            Result.Failed("${e.javaClass.simpleName}: ${e.message}")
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

    fun sampleRateLabel(mask: Int): String {
        val rates = mutableListOf<String>()
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_44100 != 0) rates.add("44.1")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_48000 != 0) rates.add("48")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_88200 != 0) rates.add("88.2")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_96000 != 0) rates.add("96")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_176400 != 0) rates.add("176.4")
        if (mask and BluetoothCodecConfig.SAMPLE_RATE_192000 != 0) rates.add("192")
        return if (rates.isEmpty()) "0x${mask.toString(16)}" else rates.joinToString("/") + " kHz"
    }

    fun connectedA2dpDevice(context: Context, callback: (BluetoothA2dp?, BluetoothDevice?) -> Unit) {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            callback(null, null)
            return
        }
        adapter.getProfileProxy(context.applicationContext, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val a2dp = proxy as BluetoothA2dp
                callback(a2dp, a2dp.connectedDevices.firstOrNull())
            }

            override fun onServiceDisconnected(profile: Int) = Unit
        }, BluetoothProfile.A2DP)
    }

    fun BluetoothDevice.prettyName(): String = try {
        name ?: address
    } catch (e: SecurityException) {
        address
    }
}
