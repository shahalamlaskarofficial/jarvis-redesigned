package com.jarvis.redesigned.core.automation

import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class WorkflowStep(
    val actionCommand: String,
    val delaySeconds: Int = 0,
    val requiresConfirmation: Boolean = false
)

enum class WorkflowCondition(val code: String, val label: String) {
    ALWAYS("ALWAYS", "Always Run"),
    ONLINE_ONLY("ONLINE_ONLY", "Only When Online"),
    OFFLINE_ONLY("OFFLINE_ONLY", "Only When Offline"),
    BATTERY_ABOVE_20("BATTERY_ABOVE_20", "Battery Above 20%"),
    MORNING_HOURS("MORNING_HOURS", "Morning (05:00 – 11:59)"),
    NIGHT_HOURS("NIGHT_HOURS", "Night (21:00 – 04:59)")
}

data class PendingWorkflowContinuation(
    val workflowName: String,
    val remainingSteps: List<WorkflowStep>,
    val completedOutputs: List<String>
)

sealed class WorkflowRunOutcome {
    data class Completed(val workflowName: String, val summary: String) : WorkflowRunOutcome()
    data class ConditionNotMet(val workflowName: String, val reason: String) : WorkflowRunOutcome()
    data class NeedsStepConfirmation(
        val pending: PendingWorkflowContinuation,
        val stepToConfirm: WorkflowStep
    ) : WorkflowRunOutcome()
}

object WorkflowCodec {
    fun encodeSteps(steps: List<WorkflowStep>): String {
        val arr = JSONArray()
        steps.forEach { step ->
            arr.put(
                JSONObject().apply {
                    put("actionCommand", step.actionCommand)
                    put("delaySeconds", step.delaySeconds.coerceIn(0, 60))
                    put("requiresConfirmation", step.requiresConfirmation)
                }
            )
        }
        return arr.toString()
    }

    fun decodeSteps(json: String): List<WorkflowStep> {
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                WorkflowStep(
                    actionCommand = obj.getString("actionCommand"),
                    delaySeconds = obj.optInt("delaySeconds", 0).coerceIn(0, 60),
                    requiresConfirmation = obj.optBoolean("requiresConfirmation", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun exportWorkflowsJson(workflows: List<WorkflowEntity>): String {
        val arr = JSONArray()
        workflows.forEach { wf ->
            arr.put(
                JSONObject().apply {
                    put("name", wf.name)
                    put("triggerPhrase", wf.triggerPhrase)
                    put("triggerMode", wf.triggerMode)
                    put("conditionRule", wf.conditionRule)
                    put("steps", JSONArray(wf.stepsJson))
                    put("enabled", wf.enabled)
                }
            )
        }
        return arr.toString(2)
    }

    fun importWorkflowsJson(jsonText: String): Result<List<WorkflowEntity>> = runCatching {
        val trimmed = jsonText.trim()
        val arr = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray().put(JSONObject(trimmed))
        val results = mutableListOf<WorkflowEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val name = obj.getString("name").trim()
            val trigger = obj.getString("triggerPhrase").trim()
            val stepsArr = obj.getJSONArray("steps")
            require(name.isNotBlank() && trigger.isNotBlank() && stepsArr.length() > 0) {
                "Workflow JSON must contain name, triggerPhrase, and at least one step."
            }
            results.add(
                WorkflowEntity(
                    name = name,
                    triggerPhrase = trigger,
                    triggerMode = obj.optString("triggerMode", "BOTH"),
                    conditionRule = obj.optString("conditionRule", WorkflowCondition.ALWAYS.code),
                    stepsJson = stepsArr.toString(),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        results
    }

    fun evaluateCondition(
        conditionCode: String,
        telemetry: DeviceTelemetry,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): Pair<Boolean, String> {
        return when (conditionCode.uppercase(Locale.ROOT)) {
            WorkflowCondition.ONLINE_ONLY.code ->
                telemetry.isOnline to "Condition failed: requires internet connection."
            WorkflowCondition.OFFLINE_ONLY.code ->
                (!telemetry.isOnline) to "Condition failed: configured to run offline only."
            WorkflowCondition.BATTERY_ABOVE_20.code ->
                (telemetry.batteryPercent > 20) to "Condition failed: battery is ${telemetry.batteryPercent}% (requires > 20%)."
            WorkflowCondition.MORNING_HOURS.code ->
                (hourOfDay in 5..11) to "Condition failed: runs only during morning hours (05:00–11:59)."
            WorkflowCondition.NIGHT_HOURS.code ->
                (hourOfDay >= 21 || hourOfDay <= 4) to "Condition failed: runs only during night hours (21:00–04:59)."
            else -> true to ""
        }
    }
}

@Singleton
class WorkflowEngine @Inject constructor(
    private val workflowDao: WorkflowDao
) {
    suspend fun ensureDefaultWorkflows() {
        if (workflowDao.count() > 0) return

        val defaults = listOf(
            WorkflowEntity(
                name = "Good Morning Briefing",
                triggerPhrase = "good morning",
                triggerMode = "BOTH",
                conditionRule = WorkflowCondition.ALWAYS.code,
                stepsJson = WorkflowCodec.encodeSteps(
                    listOf(
                        WorkflowStep(actionCommand = "daily briefing", delaySeconds = 0, requiresConfirmation = false),
                        WorkflowStep(actionCommand = "open Spotify", delaySeconds = 1, requiresConfirmation = true)
                    )
                ),
                enabled = true
            ),
            WorkflowEntity(
                name = "Study Focus Launch",
                triggerPhrase = "start study session",
                triggerMode = "BOTH",
                conditionRule = WorkflowCondition.ALWAYS.code,
                stepsJson = WorkflowCodec.encodeSteps(
                    listOf(
                        WorkflowStep(actionCommand = "study mode", delaySeconds = 0, requiresConfirmation = false),
                        WorkflowStep(actionCommand = "volume mute", delaySeconds = 0, requiresConfirmation = false),
                        WorkflowStep(actionCommand = "set timer 25 minutes for Study Focus", delaySeconds = 1, requiresConfirmation = false)
                    )
                ),
                enabled = true
            ),
            WorkflowEntity(
                name = "Night Wind Down",
                triggerPhrase = "good night",
                triggerMode = "BOTH",
                conditionRule = WorkflowCondition.ALWAYS.code,
                stepsJson = WorkflowCodec.encodeSteps(
                    listOf(
                        WorkflowStep(actionCommand = "night mode", delaySeconds = 0, requiresConfirmation = false),
                        WorkflowStep(actionCommand = "flashlight off", delaySeconds = 0, requiresConfirmation = false),
                        WorkflowStep(actionCommand = "set alarm 7:00 am for Wake Up", delaySeconds = 1, requiresConfirmation = true)
                    )
                ),
                enabled = true
            )
        )
        defaults.forEach { workflowDao.upsert(it) }
    }

    suspend fun findMatchingWorkflow(rawInput: String): WorkflowEntity? {
        ensureDefaultWorkflows()
        val clean = rawInput.trim().lowercase(Locale.ROOT)
        return workflowDao.getEnabled().firstOrNull { wf ->
            val trig = wf.triggerPhrase.trim().lowercase(Locale.ROOT)
            trig.isNotEmpty() && (clean == trig || clean == "run $trig" || clean == "trigger $trig")
        }
    }

    suspend fun executeWorkflow(
        workflow: WorkflowEntity,
        telemetry: DeviceTelemetry,
        stepExecutor: suspend (String) -> String
    ): WorkflowRunOutcome {
        val (ok, failReason) = WorkflowCodec.evaluateCondition(workflow.conditionRule, telemetry)
        if (!ok) {
            return WorkflowRunOutcome.ConditionNotMet(workflow.name, failReason)
        }
        val steps = WorkflowCodec.decodeSteps(workflow.stepsJson)
        return runSteps(
            workflowName = workflow.name,
            steps = steps,
            completedOutputs = mutableListOf(),
            skipFirstConfirmation = false,
            stepExecutor = stepExecutor
        )
    }

    suspend fun resumeAfterConfirmation(
        pending: PendingWorkflowContinuation,
        approveStep: Boolean,
        stepExecutor: suspend (String) -> String
    ): WorkflowRunOutcome {
        val outputs = pending.completedOutputs.toMutableList()
        if (!approveStep) {
            val skipped = pending.remainingSteps.firstOrNull()
            if (skipped != null) {
                outputs.add("Skipped \"${skipped.actionCommand}\" (user declined confirmation).")
            }
            val rest = pending.remainingSteps.drop(1)
            return runSteps(
                workflowName = pending.workflowName,
                steps = rest,
                completedOutputs = outputs,
                skipFirstConfirmation = false,
                stepExecutor = stepExecutor
            )
        }
        return runSteps(
            workflowName = pending.workflowName,
            steps = pending.remainingSteps,
            completedOutputs = outputs,
            skipFirstConfirmation = true,
            stepExecutor = stepExecutor
        )
    }

    private suspend fun runSteps(
        workflowName: String,
        steps: List<WorkflowStep>,
        completedOutputs: MutableList<String>,
        skipFirstConfirmation: Boolean,
        stepExecutor: suspend (String) -> String
    ): WorkflowRunOutcome {
        for (i in steps.indices) {
            val step = steps[i]
            val mustConfirm = step.requiresConfirmation && !(i == 0 && skipFirstConfirmation)
            if (mustConfirm) {
                return WorkflowRunOutcome.NeedsStepConfirmation(
                    pending = PendingWorkflowContinuation(
                        workflowName = workflowName,
                        remainingSteps = steps.drop(i),
                        completedOutputs = completedOutputs.toList()
                    ),
                    stepToConfirm = step
                )
            }
            if (step.delaySeconds > 0) {
                delay(step.delaySeconds * 1000L)
            }
            val resultText = stepExecutor(step.actionCommand)
            completedOutputs.add("Step ${completedOutputs.size + 1} (${step.actionCommand}): $resultText")
        }

        val summary = buildString {
            appendLine("Workflow \"$workflowName\" completed:")
            completedOutputs.forEach { appendLine("• $it") }
        }.trim()
        return WorkflowRunOutcome.Completed(workflowName, summary)
    }
}
