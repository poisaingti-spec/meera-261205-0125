package com.aibuilt.meera.services

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast

class PhoneActions(private val context: Context) {

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun call(nameOrNumber: String) {
        val number = resolve(nameOrNumber) ?: nameOrNumber.filter { it.isDigit() || it == '+' }
        if (number.isBlank()) { toast("No number for $nameOrNumber"); return }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { toast("Could not call: ${it.message}") }
    }

    fun sms(nameOrNumber: String, body: String) {
        val number = resolve(nameOrNumber) ?: nameOrNumber.filter { it.isDigit() || it == '+' }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).apply {
                    putExtra("sms_body", body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure { toast("Could not text: ${it.message}") }
    }

    fun openApp(name: String) {
        val pm = context.packageManager
        val wanted = name.lowercase().trim()
        val found = pm.getInstalledApplications(0).firstOrNull {
            val label = pm.getApplicationLabel(it).toString().lowercase()
            label == wanted || label.contains(wanted)
        }
        if (found == null) { toast("No app called $name"); return }
        runCatching {
            context.startActivity(pm.getLaunchIntentForPackage(found.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { toast("Could not open $name") }
    }

    fun torch(on: Boolean) {
        runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull { cam ->
                manager.getCameraCharacteristics(cam)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return toast("No torch on this phone")
            manager.setTorchMode(id, on)
        }.onFailure { toast("Torch failed") }
    }

    fun volume(up: Boolean) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
        }
    }

    fun back() = MeeraAccessibilityService.instance?.pressBack() ?: toast("Turn on Meera's accessibility service")
    fun home() = MeeraAccessibilityService.instance?.pressHome() ?: toast("Turn on Meera's accessibility service")
    fun recents() = MeeraAccessibilityService.instance?.pressRecents() ?: toast("Turn on Meera's accessibility service")
    fun type(text: String) = MeeraAccessibilityService.instance?.typeText(text) ?: toast("Accessibility service is off")

    private fun resolve(name: String): String? = runCatching {
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME),
            null, null, null
        )
        cursor?.use {
            while (it.moveToNext()) {
                val display = it.getString(1)?.lowercase().orEmpty()
                if (display.contains(name.lowercase().trim())) return it.getString(0)
            }
        }
        null
    }.getOrNull()
}
