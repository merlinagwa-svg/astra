package com.example.astra.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class CouncilModelAnswer(
    val model: ModelSpec,
    val text: String,
    val latencyMs: Long,
    val tokenCount: Long,
    val error: String? = null
)

data class CouncilResult(
    val question: String,
    val answers: List<CouncilModelAnswer>,
    val synthesis: String,
    val synthesisModelId: String,
    val totalElapsedMs: Long
)

class AiCouncilEngine(private val aiRepository: AiRepository) {

    suspend fun runCouncil(
        question: String,
        selectedModels: List<ModelSpec>,
        includeStrictCritique: Boolean
    ): CouncilResult = coroutineScope {
        val start = System.currentTimeMillis()
        val participants = selectedModels.ifEmpty {
            listOf(
                ModelCatalog.find("gemini-4-hydrogen"),
                ModelCatalog.find("gemini-3.5-flash-lite")
            )
        }

        val deferredAnswers = participants.map { spec ->
            async {
                val t0 = System.currentTimeMillis()
                try {
                    val resp = aiRepository.generateDirect(
                        model = spec,
                        prompt = question,
                        systemPrompt = "Answer independently, accurately, and concisely. State assumptions and uncertainties explicitly."
                    )
                    CouncilModelAnswer(
                        model = spec,
                        text = resp.text,
                        latencyMs = resp.latencyMs,
                        tokenCount = resp.tokenCount
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    CouncilModelAnswer(
                        model = spec,
                        text = "",
                        latencyMs = System.currentTimeMillis() - t0,
                        tokenCount = 0L,
                        error = e.localizedMessage ?: "Provider failed"
                    )
                }
            }
        }

        val answers = deferredAnswers.awaitAll()
        val successful = answers.filter { it.error == null && it.text.isNotBlank() }

        val synthesisText = if (successful.isEmpty()) {
            "No participating models returned a valid response. Check provider status or connectivity."
        } else {
            val dossier = successful.joinToString("\n\n") { ans ->
                "=== MODEL: ${ans.model.displayName} (${ans.model.id}) ===\n${ans.text.take(4500)}"
            }
            val critiqueLine = if (includeStrictCritique) {
                "Flag any claim that lacks evidence or relies purely on majority wording."
            } else ""
            val synthPrompt = """
                You are the ASTRA AI Council Synthesizer.
                Do NOT equate majority agreement with factual correctness.
                Question: $question

                Independent model answers:
                $dossier

                Produce a concise structured synthesis with these exact headings:
                ## Consensus Points
                ## Contradictions & Disagreements
                ## Unsupported or Uncertain Claims
                ## Consolidated Final Answer
                $critiqueLine
            """.trimIndent()
            try {
                aiRepository.generateDirect(
                    model = ModelCatalog.find("gemini-4-hydrogen"),
                    prompt = synthPrompt,
                    systemPrompt = "Compare multiple model responses rigorously and objectively."
                ).text
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Synthesis failed: ${e.localizedMessage ?: "Unknown error"}\n\nIndividual responses are still shown above."
            }
        }

        CouncilResult(
            question = question,
            answers = answers,
            synthesis = synthesisText,
            synthesisModelId = "gemini-4-hydrogen",
            totalElapsedMs = System.currentTimeMillis() - start
        )
    }
}
