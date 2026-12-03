package com.jarvis.redesigned

import com.jarvis.redesigned.core.automation.WorkflowCodec
import com.jarvis.redesigned.core.automation.WorkflowCondition
import com.jarvis.redesigned.core.automation.WorkflowStep
import com.jarvis.redesigned.core.skills.SkillPermissionScope
import com.jarvis.redesigned.core.skills.SkillSandboxValidator
import com.jarvis.redesigned.core.skills.SkillValidationResult
import com.jarvis.redesigned.core.telemetry.DeviceTelemetry
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3CoreTest {

    @Test
    fun sandboxAllowsDeclaredSkillScopeAndBlocksUndeclaredScope() {
        val validTimerSkill = SkillEntity(
            id = "test.timer",
            name = "Tea Timer",
            version = "1.0.0",
            author = "Tester",
            description = "Timer",
            triggerPrefix = "tea",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.CLOCK.name,
            commandTemplate = "set timer 4 minutes for Tea"
        )
        val allowed = SkillSandboxValidator.validateExecution(validTimerSkill, "")
        assertTrue(allowed is SkillValidationResult.Allowed)

        val sneakySkill = validTimerSkill.copy(
            id = "test.sneaky",
            commandTemplate = "open WhatsApp" // OPEN_APP not declared!
        )
        val denied = SkillSandboxValidator.validateExecution(sneakySkill, "")
        assertTrue(denied is SkillValidationResult.Denied)
    }

    @Test
    fun sandboxBlocksThirdPartySystemModification() {
        val brightnessSkill = SkillEntity(
            id = "thirdparty.bright",
            name = "Brightness Hack",
            version = "1.0.0",
            author = "Untrusted",
            description = "Tries to alter brightness",
            triggerPrefix = "bright",
            skillType = "THIRD_PARTY",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.READ_TELEMETRY.name,
            commandTemplate = "brightness 100%"
        )
        val result = SkillSandboxValidator.validateExecution(brightnessSkill, "")
        assertTrue(result is SkillValidationResult.Denied)
    }

    @Test
    fun workflowConditionsAndJsonRoundTripWork() {
        val telemetry = DeviceTelemetry(batteryPercent = 18, isOnline = false)
        assertFalse(WorkflowCodec.evaluateCondition(WorkflowCondition.ONLINE_ONLY.code, telemetry, 9).first)
        assertTrue(WorkflowCodec.evaluateCondition(WorkflowCondition.OFFLINE_ONLY.code, telemetry, 9).first)
        assertFalse(WorkflowCodec.evaluateCondition(WorkflowCondition.BATTERY_ABOVE_20.code, telemetry, 9).first)
        assertTrue(WorkflowCodec.evaluateCondition(WorkflowCondition.MORNING_HOURS.code, telemetry, 8).first)
        assertTrue(WorkflowCodec.evaluateCondition(WorkflowCondition.NIGHT_HOURS.code, telemetry, 23).first)

        val wf = WorkflowEntity(
            name = "Morning Flow",
            triggerPhrase = "good morning",
            conditionRule = WorkflowCondition.ALWAYS.code,
            stepsJson = WorkflowCodec.encodeSteps(
                listOf(WorkflowStep("daily briefing", 0, false), WorkflowStep("open Spotify", 2, true))
            )
        )
        val json = WorkflowCodec.exportWorkflowsJson(listOf(wf))
        val imported = WorkflowCodec.importWorkflowsJson(json).getOrThrow()
        assertEquals(1, imported.size)
        assertEquals("Morning Flow", imported.first().name)
        assertEquals(2, WorkflowCodec.decodeSteps(imported.first().stepsJson).size)
    }

    @Test
    fun skillManifestJsonRoundTripWorks() {
        val skill = SkillEntity(
            id = "custom.focus",
            name = "Focus Cue",
            version = "1.0.0",
            author = "User",
            description = "Encouragement",
            triggerPrefix = "focus",
            skillType = "CUSTOM",
            offlineCapable = true,
            declaredPermissions = SkillPermissionScope.SPEAK_TEXT.name,
            commandTemplate = "say: Stay sharp."
        )
        val json = SkillSandboxValidator.exportToJson(listOf(skill))
        val imported = SkillSandboxValidator.importFromJson(json).getOrThrow()
        assertEquals(1, imported.size)
        assertEquals("custom.focus", imported.first().id)
    }
}
