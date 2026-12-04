package com.aibuilt.meera.services

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast

class PhoneActions(private val context: Context) {

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    private fun start(intent: Intent) = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { toast("Could not open that: ${it.message}") }

    fun call(nameOrNumber: String) {
        val number = resolve(nameOrNumber) ?: nameOrNumber.filter { it.isDigit() || it == '+' }
        if (number.isBlank()) {
            toast("No number for $nameOrNumber")
            return
        }
        start(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(number))))
    }

    fun sms(nameOrNumber: String, body: String) {
        val number = resolve(nameOrNumber) ?: nameOrNumber.filter { it.isDigit() || it == '+' }
        start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).apply {
            putExtra("sms_body", body)
        })
    }

    fun whatsapp(nameOrNumber: String) {
        val sent = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(nameOrNumber)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        if (sent.isFailure) toast("WhatsApp isn't installed")
    }

    fun openApp(name: String) {
        val pm = context.packageManager
        val wanted = name.lowercase().trim()
        val found = pm.getInstalledApplications(0).firstOrNull {
            val label = pm.getApplicationLabel(it).toString().lowercase()
            label == wanted || label.contains(wanted)
        }
        if (found == null) {
            toast("No app called $name")
            return
        }
        runCatching { pm.getLaunchIntentForPackage(found.packageName) }
            .getOrNull()
            ?.let { start(it) }
            ?: toast("Could not open $name")
    }

    fun youtube(what: String) {
        val query = what.replace(Regex("\\bon youtube\\b", RegexOption.IGNORE_CASE), "").trim()
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://results?search_query=" + Uri.encode(query)))
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query)))
        val go = runCatching { context.startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        if (go.isFailure) start(web)
    }

    fun maps(where: String) {
        start(Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(where))))
    }

    fun search(what: String) {
        start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(what))))
    }

    fun alarm(time: String) {
        val (hour, minute) = parseClock(time)
        start(Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        })
    }

    fun timer(length: String) {
        val seconds = parseLength(length)
        start(Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        })
    }

    private fun parseClock(text: String): Pair<Int, Int> {
        val cleaned = text.lowercase().replace(".", "").trim()
        val match = Regex("(\\d{1,2})(?:[: ](\\d{2}))?").find(cleaned)
        var hour = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
        var minute = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
        if (cleaned.contains("pm") && hour < 12) hour += 12
        if (cleaned.contains("am") && hour == 12) hour = 0
        hour = hour.coerceIn(0, 23)
        minute = minute.coerceIn(0, 59)
        return hour to minute
    }

    private fun parseLength(text: String): Int {
        val cleaned = text.lowercase().trim()
        val number = Regex("\\d+").find(cleaned)?.value?.toIntOrNull() ?: 5
        return when {
            cleaned.contains("hour") -> number * 3600
            cleaned.contains("sec") -> number
            else -> number * 60
        }
    }

    fun torch(on: Boolean) {
        runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull { cam ->
                manager.getCameraCharacteristics(cam)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: run {
                toast("No torch on this phone")
                return
            }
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

    fun media(what: String) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            when (what) {
                "play" -> audio.dispatchMediaKeyEvent(
                    android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PLAY)
                )
                "pause" -> audio.dispatchMediaKeyEvent(
                    android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE)
                )
                "next" -> audio.dispatchMediaKeyEvent(
                    android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
                )
            }
        }
    }

    fun back() = MeeraAccessibilityService.instance?.pressBack() ?: toast("Turn on Meera's accessibility service")
    fun home() = MeeraAccessibilityService.instance?.pressHome() ?: toast("Turn on Meera's accessibility service")
    fun recents() = MeeraAccessibilityService.instance?.pressRecents() ?: toast("Turn on Meera's accessibility service")
    fun lock() = MeeraAccessibilityService.instance?.lock() ?: toast("Accessibility service is off")
    fun screenshot() = MeeraAccessibilityService.instance?.screenshot() ?: toast("Accessibility service is off")
    fun type(text: String) = MeeraAccessibilityService.instance?.typeText(text) ?: toast("Accessibility service is off")

    fun settings() = start(Intent(Settings.ACTION_SETTINGS))
    fun locationSettings() = start(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun wifi(on: Boolean) = start(Intent(Settings.ACTION_WIFI_SETTINGS))
    fun bluetooth(on: Boolean) = start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun data(on: Boolean) = start(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
    fun hotspot(on: Boolean) = start(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun dnd(on: Boolean) = start(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    fun rotation() = start(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun brightness(up: Boolean) {
        start(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        toast(if (up) "Brightness up in display settings" else "Brightness down in display settings")
    }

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
