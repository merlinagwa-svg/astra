package com.example

import com.example.astra.ai.IntelligentRouter
import com.example.astra.ai.ProviderId
import com.example.astra.ai.TaskCategory
import com.example.astra.data.model.MemoryRecord
import com.example.astra.data.repository.AstraPrefs
import com.example.astra.security.PromptGuard
import com.example.astra.voice.PhoneActionParser
import com.example.astra.voice.PhoneCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AstraCoreUnitTest {

    @Test
    fun routerClassifiesTasksAccurately() {
        assertEquals(TaskCategory.VISION, IntelligentRouter.classify("what is this", hasImage = true))
        assertEquals(TaskCategory.CODING, IntelligentRouter.classify("refactor this kotlin coroutine bug", hasImage = false))
        assertEquals(TaskCategory.RESEARCH, IntelligentRouter.classify("research latest sources and compare benchmarks", hasImage = false))
        assertEquals(TaskCategory.REASONING, IntelligentRouter.classify("evaluate system design architecture trade-offs", hasImage = false))
        assertEquals(TaskCategory.CHAT, IntelligentRouter.classify("good morning how are you", hasImage = false))
    }

    @Test
    fun routerTransparentlyFallsBackWhenProviderUnavailable() {
        val prefs = AstraPrefs(
            autoRouting = false,
            preferredModelId = "gpt-4o"
        )
        val decision = IntelligentRouter.route("hello", hasImage = false, prefs = prefs) { id ->
            id == ProviderId.GEMINI
        }
        assertEquals(ProviderId.GEMINI, decision.selectedModel.provider)
        assertTrue(decision.fallbackNote.contains("OpenAI"))
    }

    @Test
    fun promptGuardBlocksLocalhostAndNonHttpUrls() {
        assertTrue(PromptGuard.validatePublicHttpUrl("https://developer.android.com").isSuccess)
        assertTrue(PromptGuard.validatePublicHttpUrl("http://127.0.0.1:8080/secret").isFailure)
        assertTrue(PromptGuard.validatePublicHttpUrl("http://localhost/admin").isFailure)
        assertTrue(PromptGuard.validatePublicHttpUrl("file:///etc/passwd").isFailure)
        assertTrue(PromptGuard.validatePublicHttpUrl("javascript:alert(1)").isFailure)
    }

    @Test
    fun memoryRetrievalIsolatesProjectsAndRequiresApproval() {
        val memories = listOf(
            MemoryRecord(id = "1", layer = "LONG_TERM", title = "Kotlin style", content = "Prefers Jetpack Compose", approved = true, tags = "kotlin,android", projectId = ""),
            MemoryRecord(id = "2", layer = "LONG_TERM", title = "Unapproved secret", content = "kotlin secret", approved = false, tags = "kotlin", projectId = ""),
            MemoryRecord(id = "3", layer = "PROJECT", title = "Other project kotlin", content = "kotlin private info", approved = true, tags = "kotlin", projectId = "proj_b"),
            MemoryRecord(id = "4", layer = "PROJECT", title = "Active project kotlin", content = "kotlin active info", approved = true, tags = "kotlin", projectId = "proj_a")
        )
        val results = PromptGuard.retrieveRelevantMemories("kotlin compose design", memories, activeProjectId = "proj_a")
        val ids = results.map { it.record.id }
        assertTrue("1" in ids)
        assertTrue("4" in ids)
        assertFalse("2" in ids) // unapproved
        assertFalse("3" in ids) // wrong project
    }

    @Test
    fun voiceParserRecognizesTimersAlarmsAndSafePhoneActions() {
        val timer = PhoneActionParser.parse("set a timer for 10 minutes")
        assertTrue(timer is PhoneCommand.SetTimer)
        assertEquals(600, (timer as PhoneCommand.SetTimer).seconds)

        val alarm = PhoneActionParser.parse("wake me up at 7:30 pm")
        assertTrue(alarm is PhoneCommand.SetAlarm)
        assertEquals(19, (alarm as PhoneCommand.SetAlarm).hour)
        assertEquals(30, alarm.minute)

        val dial = PhoneActionParser.parse("call 555-1234")
        assertTrue(dial is PhoneCommand.DialNumber)

        val maps = PhoneActionParser.parse("directions to airport")
        assertTrue(maps is PhoneCommand.OpenMaps)

        val wifi = PhoneActionParser.parse("open wi-fi settings")
        assertTrue(wifi is PhoneCommand.OpenSettings)

        val task = PhoneActionParser.parse("add task buy milk")
        assertTrue(task is PhoneCommand.CreateTask)
        assertEquals("Buy milk", (task as PhoneCommand.CreateTask).title)

        val note = PhoneActionParser.parse("take a note check solar panels")
        assertTrue(note is PhoneCommand.CreateNote)

        val app = PhoneActionParser.parse("open camera")
        assertTrue(app is PhoneCommand.OpenApp)

        val normalChat = PhoneActionParser.parse("why is the sky blue")
        assertNull(normalChat)
    }

    @Test
    fun stripMarkdownCleansSpeechOutput() {
        val cleaned = PhoneActionParser.stripMarkdownForSpeech("## Hello **ASTRA**\n- Use `kotlin` ```fun x() {}```")
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("##"))
        assertFalse(cleaned.contains("```"))
        assertTrue(cleaned.contains("Hello ASTRA"))
    }
}
