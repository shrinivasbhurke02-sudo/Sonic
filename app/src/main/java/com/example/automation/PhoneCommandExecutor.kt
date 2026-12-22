package com.example.automation

import android.Manifest
import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.core.DeviceUtils
import com.example.data.ContactMatch
import com.example.data.PendingConfirmation
import java.net.URLEncoder

sealed interface CommandOutcome {
    data class Handled(val summary: String, val success: Boolean = true) : CommandOutcome
    data class NeedsConfirmation(val confirmation: PendingConfirmation, val prompt: String) : CommandOutcome
    data object NotDeviceCommand : CommandOutcome
}

class PhoneCommandExecutor(private val context: Context) {

    fun tryHandleCommand(rawInput: String): CommandOutcome {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // Common direct app launches
        val appMap = listOf(
            "whatsapp" to Pair("WhatsApp", "com.whatsapp"),
            "instagram" to Pair("Instagram", "com.instagram.android"),
            "youtube" to Pair("YouTube", "com.google.android.youtube"),
            "facebook" to Pair("Facebook", "com.facebook.katana"),
            "spotify" to Pair("Spotify", "com.spotify.music"),
            "chrome" to Pair("Chrome", "com.android.chrome"),
            "play store" to Pair("Play Store", "com.android.vending"),
            "google maps" to Pair("Google Maps", "com.google.android.apps.maps")
        )

        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.contains("kholo")) {
            for ((keyword, pair) in appMap) {
                if (keyword in lower) {
                    return launchPackage(pair.second, pair.first)
                }
            }
            if ("camera" in lower) return openCamera(video = false)
            if ("video" in lower && "camera" in lower) return openCamera(video = true)
            if ("gallery" in lower || "photos" in lower) return openGallery()
            if ("wi-fi" in lower || "wifi" in lower) return openSettingsScreen(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
            if ("bluetooth" in lower) return openSettingsScreen(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            if ("hotspot" in lower || "tethering" in lower) return openHotspotSettings()
            if ("dialer" in lower || "phone app" in lower) return openDialer("")
            if ("settings" in lower) return openSettingsScreen(Settings.ACTION_SETTINGS, "Device Settings")

            val searchedApp = lower
                .removePrefix("open ")
                .removePrefix("launch ")
                .removeSuffix("kholo")
                .trim()
            if (searchedApp.isNotBlank()) {
                val installed = DeviceUtils.queryInstalledApps(context)
                    .firstOrNull { searchedApp in it.label.lowercase() }
                if (installed != null) {
                    return launchPackage(installed.packageName, installed.label)
                }
            }
        }

        // Flashlight
        if ("flashlight" in lower || "torch" in lower) {
            val enable = !("off" in lower || "band" in lower || "disable" in lower)
            val result = DeviceUtils.setFlashlight(context, enable)
            return result.fold(
                onSuccess = { CommandOutcome.Handled(it, true) },
                onFailure = { CommandOutcome.Handled(it.localizedMessage ?: "Flashlight unavailable.", false) }
            )
        }

        // Volume
        if ("volume" in lower) {
            val pctMatch = Regex("(\\d{1,3})\\s*%?").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            return if (pctMatch != null && ("set" in lower || "to" in lower)) {
                CommandOutcome.Handled(DeviceUtils.setMediaVolume(context, pctMatch))
            } else if ("up" in lower || "increase" in lower || "louder" in lower || "badhao" in lower) {
                CommandOutcome.Handled(DeviceUtils.adjustMediaVolume(context, true))
            } else if ("down" in lower || "decrease" in lower || "lower" in lower || "kam" in lower) {
                CommandOutcome.Handled(DeviceUtils.adjustMediaVolume(context, false))
            } else {
                CommandOutcome.NotDeviceCommand
            }
        }

        // Brightness
        if ("brightness" in lower) {
            val pctMatch = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            if (pctMatch != null) {
                return DeviceUtils.setBrightness(context, pctMatch).fold(
                    onSuccess = { CommandOutcome.Handled(it, true) },
                    onFailure = { CommandOutcome.Handled(it.localizedMessage ?: "Grant Modify System Settings permission first.", false) }
                )
            }
        }

        // Battery / Device info
        if ("battery" in lower) {
            val t = DeviceUtils.getTelemetry(context)
            val state = if (t.isCharging) "charging" else "on battery"
            return CommandOutcome.Handled("Battery is at ${t.batteryPercent}% ($state).")
        }
        if ("device info" in lower || "phone info" in lower || "my phone" in lower && "model" in lower) {
            val t = DeviceUtils.getTelemetry(context)
            return CommandOutcome.Handled(
                "Device: ${t.manufacturer} ${t.deviceModel} • Android ${t.androidVersion} (API ${t.sdkInt}) • Battery: ${t.batteryPercent}%"
            )
        }

        // Accessibility navigation & screen actions
        if (lower in setOf("go home", "home screen", "navigate home")) {
            val ok = SonicAccessibilityService.getInstance()?.performNavHome() ?: false
            return CommandOutcome.Handled(
                if (ok) "Navigated to Home screen." else "Enable SONIC AI Accessibility Service in Settings first.",
                ok
            )
        }
        if (lower in setOf("go back", "navigate back", "back")) {
            val ok = SonicAccessibilityService.getInstance()?.performNavBack() ?: false
            return CommandOutcome.Handled(
                if (ok) "Navigated Back." else "Enable SONIC AI Accessibility Service in Settings first.",
                ok
            )
        }
        if ("lock screen" in lower || "lock phone" in lower) {
            val ok = SonicAccessibilityService.getInstance()?.performLockScreen() ?: false
            return CommandOutcome.Handled(
                if (ok) "Screen locked." else "Lock screen requires Accessibility Service on Android 9+.",
                ok
            )
        }
        if ("scroll down" in lower) {
            val ok = SonicAccessibilityService.getInstance()?.scrollScreen(forward = true) ?: false
            return CommandOutcome.Handled(
                if (ok) "Scrolled down." else "Enable Accessibility Service to scroll other apps.",
                ok
            )
        }
        if ("scroll up" in lower) {
            val ok = SonicAccessibilityService.getInstance()?.scrollScreen(forward = false) ?: false
            return CommandOutcome.Handled(
                if (ok) "Scrolled up." else "Enable Accessibility Service to scroll other apps.",
                ok
            )
        }
        if (lower.startsWith("tap ") || lower.startsWith("click ")) {
            val target = text.substringAfter(' ').trim()
            val ok = SonicAccessibilityService.getInstance()?.clickByText(target) ?: false
            return CommandOutcome.Handled(
                if (ok) "Tapped \"$target\"." else "Could not find clickable \"$target\" (verify Accessibility Service is enabled).",
                ok
            )
        }

        // Media playback controls
        if (lower in setOf("pause music", "pause", "stop music", "resume music", "play music", "resume")) {
            val ok = DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return CommandOutcome.Handled(
                if (ok) "Sent play/pause media command to the active player." else "No active media session responded.",
                ok
            )
        }
        if (lower in setOf("next track", "next song", "skip song")) {
            val ok = DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            return CommandOutcome.Handled(if (ok) "Skipped to next track." else "No active player.", ok)
        }
        if (lower in setOf("previous track", "previous song", "last song")) {
            val ok = DeviceUtils.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return CommandOutcome.Handled(if (ok) "Returned to previous track." else "No active player.", ok)
        }
        if (lower.startsWith("play ") && ("spotify" in lower || "music" in lower)) {
            val query = text.substringAfter(" ", "").replace(Regex("(?i)(on spotify|spotify)"), "").trim()
            return searchSpotify(query.ifBlank { "focus music" })
        }
        if ("youtube" in lower && ("search" in lower || "play" in lower)) {
            val query = text
                .replace(Regex("(?i)(search|play|on youtube|youtube|video|for)"), "")
                .trim()
            return searchYouTube(query.ifBlank { "Android Kotlin tutorial" })
        }

        // Calls
        if (lower.startsWith("call ") || lower.contains("phone lagao")) {
            val query = text
                .replace(Regex("(?i)^call\\s+"), "")
                .replace(Regex("(?i)ko phone lagao|phone lagao"), "")
                .trim()
            if (query.isNotBlank()) {
                return prepareCall(query)
            }
        }

        // Camera photo
        if ("take photo" in lower || "take a photo" in lower || "click photo" in lower) {
            return openCamera(video = false)
        }
        if ("record video" in lower || "take video" in lower) {
            return openCamera(video = true)
        }

        // Alarms & Timers
        if ("set alarm" in lower || "alarm for" in lower) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(lower)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val ampm = timeMatch.groupValues[3].lowercase()
                if (ampm == "pm" && hour < 12) hour += 12
                if (ampm == "am" && hour == 12) hour = 0
                return setAlarm(hour, minute, "SONIC AI Alarm")
            }
        }
        if ("set timer" in lower || "timer for" in lower) {
            val mins = Regex("(\\d+)\\s*(min|minute)", RegexOption.IGNORE_CASE).find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val secs = Regex("(\\d+)\\s*(sec|second)", RegexOption.IGNORE_CASE).find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val totalSeconds = ((mins ?: 0) * 60) + (secs ?: 0)
            if (totalSeconds > 0) {
                return setTimer(totalSeconds, "SONIC Timer")
            }
        }

        // Maps / Nearby
        if ("navigate to " in lower || "directions to " in lower || "nearby " in lower) {
            val query = text
                .replace(Regex("(?i)(navigate to|directions to|search|find|on maps)"), "")
                .trim()
            return openMapsSearch(query)
        }

        return CommandOutcome.NotDeviceCommand
    }

    fun launchPackage(packageName: String, appLabel: String): CommandOutcome {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return CommandOutcome.Handled(
                "$appLabel is not installed on this device (package: $packageName).",
                false
            )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Opened $appLabel.")
        }.getOrElse {
            CommandOutcome.Handled("Could not launch $appLabel: ${it.localizedMessage}", false)
        }
    }

    fun openSettingsScreen(action: String, label: String): CommandOutcome {
        return runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            CommandOutcome.Handled("Opened $label.")
        }.getOrElse {
            CommandOutcome.Handled("Unable to open $label on this device.", false)
        }
    }

    fun openHotspotSettings(): CommandOutcome {
        val explicit = Intent().apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(explicit)
            CommandOutcome.Handled("Opened Hotspot & Tethering settings.")
        }.getOrElse {
            openSettingsScreen(Settings.ACTION_WIRELESS_SETTINGS, "Wireless Settings")
        }
    }

    fun openCamera(video: Boolean): CommandOutcome {
        val action = if (video) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            val label = if (video) "video camera" else "camera"
            CommandOutcome.Handled("Handed off to device $label app. Verify capture inside the camera app.")
        }.getOrElse {
            CommandOutcome.Handled("No compatible camera app found.", false)
        }
    }

    fun openGallery(): CommandOutcome {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Opened Gallery.")
        }.getOrElse {
            CommandOutcome.Handled("No Gallery app available.", false)
        }
    }

    fun searchSpotify(query: String): CommandOutcome {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage("com.spotify.music")
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Sent Spotify request for \"$query\". Confirm playback in Spotify.")
        }.getOrElse {
            CommandOutcome.Handled("Spotify is not installed or could not handle the search.", false)
        }
    }

    fun searchYouTube(query: String): CommandOutcome {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(appIntent)
            CommandOutcome.Handled("Opened YouTube search results for \"$query\".")
        }.getOrElse {
            CommandOutcome.Handled("Could not open YouTube search.", false)
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String): CommandOutcome {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val hh = hour.toString().padStart(2, '0')
            val mm = minute.toString().padStart(2, '0')
            CommandOutcome.Handled("Handed off alarm for $hh:$mm to your Clock app. Confirm in Clock.")
        }.getOrElse {
            CommandOutcome.Handled("No compatible Clock app found to set alarms.", false)
        }
    }

    fun setTimer(seconds: Int, label: String): CommandOutcome {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Handed off ${seconds}s timer to your Clock app. Confirm in Clock.")
        }.getOrElse {
            CommandOutcome.Handled("No compatible Clock app found to set timers.", false)
        }
    }

    fun openMapsSearch(query: String): CommandOutcome {
        val uri = Uri.parse("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Opened Google Maps for \"$query\". Verify destination in Maps.")
        }.getOrElse {
            val webIntent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(webIntent)
                CommandOutcome.Handled("Opened maps search for \"$query\".")
            }.getOrElse {
                CommandOutcome.Handled("No Maps application available.", false)
            }
        }
    }

    fun searchContacts(query: String): List<ContactMatch> {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return emptyList()

        val results = mutableListOf<ContactMatch>()
        val selection = if (query.isBlank()) null else {
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        }
        val selectionArgs = if (query.isBlank()) null else arrayOf("%$query%")

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone._ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.TYPE
            ),
            selection,
            selectionArgs,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )
        cursor?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
            val nameIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
            while (c.moveToNext() && results.size < 25) {
                val number = c.getString(numIdx).orEmpty().trim()
                val name = c.getString(nameIdx).orEmpty().trim()
                val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                    context.resources,
                    c.getInt(typeIdx),
                    "Phone"
                ).toString()
                if (name.isNotBlank() && number.isNotBlank()) {
                    results.add(ContactMatch(c.getString(idIdx), name, number, label))
                }
            }
        }
        return results.distinctBy { "${it.displayName.lowercase()}|${it.phoneNumber.filter(Char::isDigit)}" }
    }

    fun prepareCall(query: String): CommandOutcome {
        val matches = searchContacts(query)
        return when {
            matches.isEmpty() -> {
                val digitsOnly = query.filter { it.isDigit() || it == '+' }
                if (digitsOnly.length >= 6) {
                    CommandOutcome.NeedsConfirmation(
                        PendingConfirmation.PlaceCall(
                            ContactMatch("raw", query, digitsOnly, "Dialed number")
                        ),
                        "Confirm calling $digitsOnly?"
                    )
                } else {
                    CommandOutcome.Handled(
                        "No saved contact matched \"$query\" (or Contacts permission is not granted).",
                        false
                    )
                }
            }
            matches.size == 1 -> CommandOutcome.NeedsConfirmation(
                PendingConfirmation.PlaceCall(matches.first()),
                "Confirm calling ${matches.first().displayName} (${matches.first().phoneNumber})?"
            )
            else -> CommandOutcome.NeedsConfirmation(
                PendingConfirmation.ChooseContactForCall(query, matches),
                "Found ${matches.size} matching contacts for \"$query\". Choose safely before calling."
            )
        }
    }

    fun placeConfirmedCall(phoneNumber: String): CommandOutcome {
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        return if (hasCallPerm) {
            runCatching {
                val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                CommandOutcome.Handled("Initiated call to $phoneNumber.")
            }.getOrElse {
                openDialer(phoneNumber)
            }
        } else {
            openDialer(phoneNumber)
        }
    }

    fun openDialer(phoneNumber: String): CommandOutcome {
        val uri = if (phoneNumber.isNotBlank()) Uri.parse("tel:${Uri.encode(phoneNumber)}") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled("Opened phone dialer${if (phoneNumber.isNotBlank()) " for $phoneNumber" else ""}.")
        }.getOrElse {
            CommandOutcome.Handled("Could not open phone dialer.", false)
        }
    }

    @SuppressLint("MissingPermission")
    fun answerIncomingCall(): CommandOutcome {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ANSWER_PHONE_CALLS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return CommandOutcome.Handled("Grant ANSWER_PHONE_CALLS permission in Settings to answer calls.", false)
        }
        return runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            @Suppress("DEPRECATION")
            tm.acceptRingingCall()
            CommandOutcome.Handled("Requested TelecomManager to accept incoming call.")
        }.getOrElse {
            CommandOutcome.Handled("Answering incoming call is not supported here: ${it.localizedMessage}", false)
        }
    }

    fun openWhatsAppDraft(phoneNumber: String?, messageText: String): CommandOutcome {
        val encodedMsg = URLEncoder.encode(messageText, "UTF-8")
        val targetPackage = when {
            isPackageInstalled("com.whatsapp") -> "com.whatsapp"
            isPackageInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> return CommandOutcome.Handled("WhatsApp is not installed on this device.", false)
        }

        val cleanedDigits = phoneNumber?.filter(Char::isDigit).orEmpty()
        val intent = if (cleanedDigits.length >= 8) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$cleanedDigits&text=$encodedMsg"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, messageText)
            }
        }.apply {
            setPackage(targetPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            CommandOutcome.Handled(
                "Prepared WhatsApp draft. Verify recipient and tap Send in WhatsApp — delivery is not assumed until confirmed."
            )
        }.getOrElse {
            CommandOutcome.Handled("Failed to open WhatsApp draft: ${it.localizedMessage}", false)
        }
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }
}
