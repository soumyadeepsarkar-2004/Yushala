package com.yushala.app.audio

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Android USB / Bluetooth MIDI keyboard listener.
 * Maps incoming Note-On messages directly into Yushala's live audio engine.
 */
class MidiInputManager(
    context: Context,
    private val onNoteOn: (midiNote: Int, velocity: Int) -> Unit,
    private val onDeviceStatus: (String) -> Unit
) {
    private val midiManager: MidiManager? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
        } else null

    private var openDevice: MidiDevice? = null
    private var outputPort: MidiOutputPort? = null
    private val handler = Handler(Looper.getMainLooper())

    fun startScanning() {
        val mgr = midiManager ?: run {
            onDeviceStatus("MIDI not supported on this device")
            return
        }
        val infos = mgr.devices
        if (infos.isEmpty()) {
            onDeviceStatus("No USB/BT MIDI keyboard connected")
            return
        }
        connectFirst(mgr, infos.first())
    }

    private fun connectFirst(mgr: MidiManager, info: MidiDeviceInfo) {
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI Device"
        mgr.openDevice(info, { device ->
            if (device == null) {
                onDeviceStatus("Could not open $name")
                return@openDevice
            }
            openDevice = device
            val port = device.openOutputPort(0)
            outputPort = port
            port?.connect(object : MidiReceiver() {
                override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                    if (count >= 3) {
                        val status = msg[offset].toInt() and 0xF0
                        if (status == 0x90) { // Note On
                            val note = msg[offset + 1].toInt() and 0x7F
                            val vel = msg[offset + 2].toInt() and 0x7F
                            if (vel > 0) {
                                handler.post { onNoteOn(note, vel) }
                            }
                        }
                    }
                }
            })
            onDeviceStatus("Connected: $name")
        }, handler)
    }

    fun close() {
        try {
            outputPort?.close()
            openDevice?.close()
        } catch (_: Exception) {
        }
        outputPort = null
        openDevice = null
    }
}
