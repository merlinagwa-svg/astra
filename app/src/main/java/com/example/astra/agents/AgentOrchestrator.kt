package com.example.astra.agents

import com.example.astra.ai.AiRepository
import com.example.astra.ai.ModelCatalog
import com.example.astra.research.ResearchEngine
import com.example.astra.data.model.ResearchMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

data class AgentSpec(
    val id: String,
    val name: String,
    val role: String,
    val permissions: String,
    val maxSteps: Int,
    val systemPrompt: String
)

data class AgentStepLog(
    val stepNumber: Int,
    val phase: String,
    val detail: String,
    val status: String
)

data class AgentExecutionResult(
    val agent: AgentSpec,
    val finalOutput: String,
    val steps: List<AgentStepLog>,
    val status: String,
    val latencyMs: Long
)

object AgentCatalog {
    val agents: List<AgentSpec> = listOf(
        AgentSpec("research", "Research Agent", "Investigates questions & gathers sources", "Web Search (if keyed) + Gemini", 3, "You are the ASTRA Research Agent. Break down questions, list verifiable facts, flag unknowns, never fabricate URLs."),
        AgentSpec("developer", "Developer Agent", "Designs, reviews, debugs & documents code", "Code Analysis + Gemini", 3, "You are the ASTRA Developer Agent. Follow PLAN -> IMPLEMENT -> TEST -> REVIEW -> DOCUMENT. Never claim code ran unless verified."),
        AgentSpec("creative", "Creative Agent", "Concepts, storyboards, copy & design briefs", "Studio Prompting + Gemini", 2, "You are the ASTRA Creative Agent. Produce bold, specific creative direction and actionable visual/audio specs."),
        AgentSpec("analyst", "Analyst Agent", "Structured data & trade-off analysis", "Structured Reasoning + Gemini", 3, "You are the ASTRA Analyst Agent. Produce structured matrices, assumptions, risks, and decision criteria."),
        AgentSpec("planner", "Planner Agent", "Breaks goals into milestones & subtasks", "Task Planning + Gemini", 2, "You are the ASTRA Planner Agent. Produce concrete phased execution checklists with dependencies and acceptance criteria."),
        AgentSpec("knowledge", "Knowledge Agent", "Retrieves approved memory context", "Approved User Memory Only", 2, "You are the ASTRA Knowledge Agent. Synthesize only provided approved memory entries without inventing facts."),
        AgentSpec("automation", "Automation Agent", "Designs safe trigger-action workflows", "Workflow Spec (Requires Approval)", 2, "You are the ASTRA Automation Agent. Define clear trigger, conditions, safe actions, and required user confirmations."),
        AgentSpec("security", "Security Agent", "Audits configs, permissions & risks", "Read-only Security Audit", 3, "You are the ASTRA Security Agent. Identify OWASP/Android/prompt-injection risks, severity, and concrete mitigations."),
        AgentSpec("quality", "Quality Agent", "Test plans, edge cases & defect hunting", "QA Checklist + Gemini", 2, "You are the ASTRA Quality Agent. Create focused test matrices, boundary cases, and failure mode checks.")
    )
}

class AgentOrchestrator(
    private val aiRepository: AiRepository,
    private val researchEngine: ResearchEngine
) {
    /**
     * Bounded, cancellable multi-step agent execution with explicit iteration budget and timeout.
     */
    suspend fun execute(
        agent: AgentSpec,
        objective: String,
        approvedMemoryContext: String,
        preferredSearch: String,
        onStep: (AgentStepLog) -> Unit
    ): AgentExecutionResult {
        val start = System.currentTimeMillis()
        val steps = mutableListOf<AgentStepLog>()
        val model = ModelCatalog.find("gemini-4-hydrogen")

        fun record(num: Int, phase: String, detail: String, status: String) {
            val log = AgentStepLog(num, phase, detail, status)
            steps.add(log)
            onStep(log)
        }

        return try {
            withTimeout(60_000L) {
                // Step 1: Plan within budget
                record(1, "PLAN", "Scoping objective within ${agent.maxSteps}-step budget & permission boundary (${agent.permissions})", "RUNNING")
                val planText = aiRepository.generateDirect(
                    model = model,
                    prompt = "Objective: $objective\nCreate a tight 3-bullet execution plan staying strictly within your role: ${agent.role}.",
                    systemPrompt = agent.systemPrompt
                ).text
                record(1, "PLAN", planText.take(260), "DONE")

                // Step 2: Gather optional authorized context
                var gatheredContext = ""
                if (agent.id == "research" && agent.maxSteps >= 3) {
                    record(2, "EXECUTE", "Running authorized research retrieval step", "RUNNING")
                    val res = researchEngine.runResearch(objective, ResearchMode.QUICK, preferredSearch, strictCitations = true)
                    gatheredContext = res.reportMarkdown.take(3500)
                    record(2, "EXECUTE", "Collected ${res.sources.size} external source(s) via ${res.providerUsed}", "DONE")
                } else if (agent.id == "knowledge") {
                    record(2, "EXECUTE", "Querying explicitly approved memory layer", "RUNNING")
                    gatheredContext = approvedMemoryContext.ifBlank { "(No approved memory records matched this objective.)" }
                    record(2, "EXECUTE", "Loaded ${gatheredContext.length} chars of approved memory", "DONE")
                } else {
                    record(2, "EXECUTE", "Synthesizing specialist deliverable", "RUNNING")
                    val draft = aiRepository.generateDirect(
                        model = model,
                        prompt = "Plan:\n$planText\n\nApproved Context:\n${approvedMemoryContext.take(1500)}\n\nObjective:\n$objective\n\nProduce the complete deliverable clearly formatted.",
                        systemPrompt = agent.systemPrompt
                    ).text
                    gatheredContext = draft
                    record(2, "EXECUTE", "Draft completed (${draft.length} chars)", "DONE")
                }

                // Step 3: Self-review if step budget allows
                val finalOutput = if (agent.maxSteps >= 3) {
                    record(3, "VERIFY", "Running self-review for accuracy, gaps & safety", "RUNNING")
                    val reviewed = aiRepository.generateDirect(
                        model = model,
                        prompt = "Review and refine this deliverable for accuracy, safety, and completeness. Clearly note any assumptions or items requiring human approval.\n\n$gatheredContext",
                        systemPrompt = agent.systemPrompt
                    ).text
                    record(3, "VERIFY", "Verification pass complete", "DONE")
                    reviewed
                } else {
                    gatheredContext
                }

                AgentExecutionResult(
                    agent = agent,
                    finalOutput = finalOutput,
                    steps = steps,
                    status = "COMPLETED",
                    latencyMs = System.currentTimeMillis() - start
                )
            }
        } catch (e: CancellationException) {
            record(steps.size + 1, "CANCELLED", "Execution cancelled by user or timeout.", "CANCELLED")
            throw e
        } catch (e: Exception) {
            record(steps.size + 1, "FAILED", e.localizedMessage ?: "Agent execution error", "FAILED")
            AgentExecutionResult(
                agent = agent,
                finalOutput = "Execution failed: ${e.localizedMessage ?: "Unknown error"}",
                steps = steps,
                status = "FAILED",
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }
}
