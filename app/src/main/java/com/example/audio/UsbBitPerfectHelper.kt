package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import com.example.util.WalkmanDiagnostics

/**
 * Android 14+ (API 34) USB DAC Bit-Perfect mixer helper.
 * Safely requests [AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT] when a USB DAC is attached
 * and Pure Direct + USB Direct Rate are enabled, falling back cleanly when unsupported.
 */
object UsbBitPerfectHelper {

    fun syncBitPerfectMixer(
        context: Context,
        enableBitPerfect: Boolean,
        targetSampleRateHz: Int = 48_000,
        audioAttributes: AudioAttributes
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val usbDevices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            if (usbDevices.isEmpty()) return false

            var applied = false
            for (device in usbDevices) {
                if (enableBitPerfect) {
                    val supported = am.getSupportedMixerAttributes(device)
                    val bitPerfectAttr = supported.firstOrNull { attr ->
                        attr.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                            (targetSampleRateHz <= 0 || attr.format.sampleRate == targetSampleRateHz)
                    } ?: supported.firstOrNull {
                        it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                    }

                    if (bitPerfectAttr != null) {
                        val ok = am.setPreferredMixerAttributes(audioAttributes, device, bitPerfectAttr)
                        if (ok) {
                            applied = true
                            WalkmanDiagnostics.log(
                                "USB_DAC",
                                "Bit-perfect mixer active: ${bitPerfectAttr.format.sampleRate}Hz ${formatEncodingLabel(bitPerfectAttr.format.encoding)}"
                            )
                        }
                    }
                } else {
                    am.clearPreferredMixerAttributes(audioAttributes, device)
                }
            }
            applied
        } catch (t: Throwable) {
            WalkmanDiagnostics.log("USB_DAC", "Bit-perfect mixer skipped: ${t.message}")
            false
        }
    }

    private fun formatEncodingLabel(encoding: Int): String = when (encoding) {
        AudioFormat.ENCODING_PCM_16BIT -> "16-bit"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
        AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
        AudioFormat.ENCODING_PCM_FLOAT -> "32-bit Float"
        else -> "enc=$encoding"
    }
}
