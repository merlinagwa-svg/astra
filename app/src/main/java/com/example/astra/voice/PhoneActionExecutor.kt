package com.example.astra.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.astra.navigation.AstraRoute

sealed class PhoneCommand {
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : PhoneCommand()
    data class SetTimer(val seconds: Int, val label: String) : PhoneCommand()
    data class OpenSettings(val action: String, val label: String) : PhoneCommand()
    data class OpenApp(val target: String) : PhoneCommand()
    data class DialNumber(val phoneNumber: String) : PhoneCommand()
    data class DraftSms(val recipient: String, val message: String) : PhoneCommand()
    data class DraftEmail(val recipient: String, val subject: String) : PhoneCommand()
    data class OpenMaps(val query: String) : PhoneCommand()
    data class WebSearch(val query: String, val youtube: Boolean) : PhoneCommand()
    data class CreateTask(val title: String) : PhoneCommand()
    data class CreateNote(val content: String) : PhoneCommand()
    data class OpenDivision(val route: String, val label: String) : PhoneCommand()
}

data class CommandExecutionResult(
    val handled: Boolean,
    val spokenReply: String,
    val actionLabel: String = "",
    val navigateToRoute: String? = null
)

object PhoneActionParser {

    fun parse(rawInput: String): PhoneCommand? {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // 1. Timers (e.g., "set a timer for 10 minutes", "timer 30 seconds", "timer for 1 hour")
        if (lower.contains("timer")) {
            parseTimerSeconds(lower)?.let { seconds ->
                val label = "ASTRA Timer"
                return PhoneCommand.SetTimer(seconds, label)
            }
        }

        // 2. Alarms (e.g., "set an alarm for 7:30 am", "wake me up at 6 pm", "alarm for 8")
        if (lower.contains("alarm") || lower.startsWith("wake me")) {
            parseAlarmTime(lower)?.let { (hour, minute) ->
                return PhoneCommand.SetAlarm(hour, minute, "ASTRA Alarm")
            }
        }

        // 3. Dialer (always ACTION_DIAL — never auto-calls without confirmation)
        val callRegex = Regex("^(?:call|dial|phone)\\s+([+0-9][0-9\\s\\-()]{2,20})$", RegexOption.IGNORE_CASE)
        callRegex.find(text)?.let { match ->
            val number = match.groupValues[1].trim()
            return PhoneCommand.DialNumber(number)
        }

        // 4. Draft SMS (e.g., "text 5551234 saying hello there")
        val smsRegex = Regex("^(?:text|sms|message)\\s+([+0-9\\-()]+)(?:\\s+(?:saying|that)\\s+(.+))?$", RegexOption.IGNORE_CASE)
        smsRegex.find(text)?.let { match ->
            val number = match.groupValues[1].trim()
            val body = match.groupValues[2].trim()
            return PhoneCommand.DraftSms(number, body)
        }

        // 5. Draft Email
        val emailRegex = Regex("^email\\s+([^\\s@]+@[^\\s@]+\\.[^\\s@]+)(?:\\s+(?:about|subject)\\s+(.+))?$", RegexOption.IGNORE_CASE)
        emailRegex.find(text)?.let { match ->
            return PhoneCommand.DraftEmail(match.groupValues[1].trim(), match.groupValues[2].trim())
        }

        // 6. Maps / Navigation
        val navRegex = Regex("^(?:navigate to|directions to|take me to|find on maps)\\s+(.+)$", RegexOption.IGNORE_CASE)
        navRegex.find(text)?.let { match ->
            return PhoneCommand.OpenMaps(match.groupValues[1].trim())
        }

        // 7. YouTube / Web Search
        val ytRegex = Regex("^(?:search youtube for|play on youtube|youtube search)\\s+(.+)$", RegexOption.IGNORE_CASE)
        ytRegex.find(text)?.let { match ->
            return PhoneCommand.WebSearch(match.groupValues[1].trim(), youtube = true)
        }
        val webRegex = Regex("^(?:search the web for|search google for|google|web search)\\s+(.+)$", RegexOption.IGNORE_CASE)
        webRegex.find(text)?.let { match ->
            return PhoneCommand.WebSearch(match.groupValues[1].trim(), youtube = false)
        }

        // 8. ASTRA Nexus Tasks & Notes
        val taskRegex = Regex("^(?:add task|create task|new task|remind me to)\\s+(.+)$", RegexOption.IGNORE_CASE)
        taskRegex.find(text)?.let { match ->
            val title = match.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            if (title.isNotBlank()) return PhoneCommand.CreateTask(title)
        }
        val noteRegex = Regex("^(?:take a note|create note|add note|save note|note down)\\s+(.+)$", RegexOption.IGNORE_CASE)
        noteRegex.find(text)?.let { match ->
            val content = match.groupValues[1].trim()
            if (content.isNotBlank()) return PhoneCommand.CreateNote(content)
        }

        // 9. System Settings
        if (lower.contains("wi-fi") || lower.contains("wifi")) {
            return PhoneCommand.OpenSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
        }
        if (lower.contains("bluetooth") && (lower.contains("open") || lower.contains("setting"))) {
            return PhoneCommand.OpenSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
        }
        if (lower.contains("airplane mode") && (lower.contains("open") || lower.contains("setting") || lower.contains("turn"))) {
            return PhoneCommand.OpenSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS, "Airplane Mode Settings")
        }
        if (lower.contains("display settings") || (lower.contains("brightness") && lower.contains("setting"))) {
            return PhoneCommand.OpenSettings(Settings.ACTION_DISPLAY_SETTINGS, "Display Settings")
        }
        if (lower.contains("sound settings") || (lower.contains("volume") && lower.contains("setting"))) {
            return PhoneCommand.OpenSettings(Settings.ACTION_SOUND_SETTINGS, "Sound Settings")
        }
        if (lower.contains("battery settings") || lower.contains("battery saver")) {
            return PhoneCommand.OpenSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery Settings")
        }
        if (lower.contains("location settings")) {
            return PhoneCommand.OpenSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Location Settings")
        }

        // 10. Open ASTRA Divisions or Common Apps
        val openRegex = Regex("^(?:open|launch|go to)\\s+(.+)$", RegexOption.IGNORE_CASE)
        openRegex.find(text)?.let { match ->
            val target = match.groupValues[1].trim().lowercase().removeSuffix(" app").trim()
            return when (target) {
                "chat", "intelligence" -> PhoneCommand.OpenDivision(AstraRoute.CHAT, "Intelligence Chat")
                "council", "ai council" -> PhoneCommand.OpenDivision(AstraRoute.COUNCIL, "AI Council")
                "arena", "model arena" -> PhoneCommand.OpenDivision(AstraRoute.ARENA, "Model Arena")
                "research" -> PhoneCommand.OpenDivision(AstraRoute.RESEARCH, "Research")
                "agents" -> PhoneCommand.OpenDivision(AstraRoute.AGENTS, "Agents")
                "studio" -> PhoneCommand.OpenDivision(AstraRoute.STUDIO, "Studio")
                "nexus", "tasks", "notes" -> PhoneCommand.OpenDivision(AstraRoute.NEXUS, "Nexus")
                "memory", "knowledge" -> PhoneCommand.OpenDivision(AstraRoute.MEMORY, "Knowledge Memory")
                "developer", "dev" -> PhoneCommand.OpenDivision(AstraRoute.DEVELOPER, "Developer")
                "gaming", "games" -> PhoneCommand.OpenDivision(AstraRoute.GAMING, "Gaming")
                "labs" -> PhoneCommand.OpenDivision(AstraRoute.LABS, "Labs")
                "control" -> PhoneCommand.OpenDivision(AstraRoute.CONTROL, "Control")
                "security" -> PhoneCommand.OpenDivision(AstraRoute.SECURITY, "Security")
                "providers", "api keys" -> PhoneCommand.OpenDivision(AstraRoute.PROVIDERS, "Providers")
                "settings", "phone settings" -> PhoneCommand.OpenSettings(Settings.ACTION_SETTINGS, "Settings")
                else -> PhoneCommand.OpenApp(target)
            }
        }

        return null
    }

    internal fun parseTimerSeconds(lower: String): Int? {
        val hour = Regex("(\\d+)\\s*(?:hour|hours|hr|hrs)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val min = Regex("(\\d+)\\s*(?:minute|minutes|min|mins)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val sec = Regex("(\\d+)\\s*(?:second|seconds|sec|secs)").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val total = hour * 3600 + min * 60 + sec
        return total.takeIf { it > 0 }
    }

    internal fun parseAlarmTime(lower: String): Pair<Int, Int>? {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.m\\.|p\\.m\\.|am|pm)?").find(lower) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val meridian = match.groupValues[3].replace(".", "").lowercase()
        if (minute !in 0..59) return null
        when (meridian) {
            "pm" -> if (hour in 1..11) hour += 12
            "am" -> if (hour == 12) hour = 0
        }
        if (hour !in 0..23) return null
        return hour to minute
    }

    fun stripMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("\\*([^*]+)\\*"), "$1")
            .replace(Regex("^#{1,6}\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("^[-*]\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

object PhoneActionExecutor {

    fun execute(
        context: Context,
        command: PhoneCommand,
        onAddTask: (title: String, priority: String, dueDate: String) -> Unit,
        onAddNote: (title: String, content: String, tags: String) -> Unit
    ): CommandExecutionResult {
        return try {
            when (command) {
                is PhoneCommand.SetAlarm -> {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, command.hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, command.label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val timeLabel = formatTime(command.hour, command.minute)
                    CommandExecutionResult(true, "Opening your clock to set an alarm for $timeLabel.", "Alarm • $timeLabel")
                }

                is PhoneCommand.SetTimer -> {
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, command.seconds)
                        putExtra(AlarmClock.EXTRA_MESSAGE, command.label)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val label = formatDuration(command.seconds)
                    CommandExecutionResult(true, "Starting a timer for $label.", "Timer • $label")
                }

                is PhoneCommand.OpenSettings -> {
                    val intent = Intent(command.action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                    CommandExecutionResult(true, "Opening ${command.label}.", command.label)
                }

                is PhoneCommand.DialNumber -> {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(command.phoneNumber)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    CommandExecutionResult(true, "Opening the dialer with ${command.phoneNumber}. Tap call to confirm.", "Dial • ${command.phoneNumber}")
                }

                is PhoneCommand.DraftSms -> {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(command.recipient)}")).apply {
                        putExtra("sms_body", command.message)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    CommandExecutionResult(true, "Drafting your text message.", "SMS Draft")
                }

                is PhoneCommand.DraftEmail -> {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(command.recipient)}")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, command.subject)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    CommandExecutionResult(true, "Opening your email draft.", "Email Draft")
                }

                is PhoneCommand.OpenMaps -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(command.query)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    CommandExecutionResult(true, "Opening maps for ${command.query}.", "Maps • ${command.query}")
                }

                is PhoneCommand.WebSearch -> {
                    val url = if (command.youtube) {
                        "https://www.youtube.com/results?search_query=${Uri.encode(command.query)}"
                    } else {
                        "https://www.google.com/search?q=${Uri.encode(command.query)}"
                    }
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    val place = if (command.youtube) "YouTube" else "the web"
                    CommandExecutionResult(true, "Searching $place for ${command.query}.", "Search • ${command.query}")
                }

                is PhoneCommand.CreateTask -> {
                    onAddTask(command.title, "MEDIUM", "")
                    CommandExecutionResult(true, "Added task: ${command.title}.", "Task Added")
                }

                is PhoneCommand.CreateNote -> {
                    val title = command.content.take(36)
                    onAddNote(title, command.content, "voice")
                    CommandExecutionResult(true, "Saved that note to Nexus.", "Note Saved")
                }

                is PhoneCommand.OpenDivision -> {
                    CommandExecutionResult(
                        handled = true,
                        spokenReply = "Opening ${command.label}.",
                        actionLabel = "ASTRA • ${command.label}",
                        navigateToRoute = command.route
                    )
                }

                is PhoneCommand.OpenApp -> launchKnownApp(context, command.target)
            }
        } catch (e: Exception) {
            CommandExecutionResult(
                handled = true,
                spokenReply = "I couldn't open that on this device. ${e.localizedMessage ?: "No matching app found."}",
                actionLabel = "Action Unavailable"
            )
        }
    }

    private fun launchKnownApp(context: Context, target: String): CommandExecutionResult {
        val intent: Intent? = when (target) {
            "camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "clock", "alarms" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            "calendar" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            "calculator" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            "browser", "internet" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            "email", "mail" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
            "messages", "sms" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
            "youtube" -> context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            "maps", "google maps" -> context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
            "spotify" -> context.packageManager.getLaunchIntentForPackage("com.spotify.music")
            "whatsapp" -> context.packageManager.getLaunchIntentForPackage("com.whatsapp")
            "gmail" -> context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
            "chrome" -> context.packageManager.getLaunchIntentForPackage("com.android.chrome")
            else -> null
        }
        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            val pretty = target.replaceFirstChar { it.uppercase() }
            CommandExecutionResult(true, "Opening $pretty.", "Opened $pretty")
        } else {
            val pretty = target.replaceFirstChar { it.uppercase() }
            CommandExecutionResult(
                handled = true,
                spokenReply = "$pretty isn't installed or isn't in ASTRA's safe app launcher list yet.",
                actionLabel = "Not Found • $pretty"
            )
        }
    }

    private fun formatTime(hour24: Int, minute: Int): String {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return if (minute == 0) "$h12 $amPm" else "$h12:${minute.toString().padStart(2, '0')} $amPm"
    }

    private fun formatDuration(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return buildList {
            if (h > 0) add("$h ${if (h == 1) "hour" else "hours"}")
            if (m > 0) add("$m ${if (m == 1) "minute" else "minutes"}")
            if (s > 0) add("$s ${if (s == 1) "second" else "seconds"}")
        }.joinToString(" ")
    }
}
