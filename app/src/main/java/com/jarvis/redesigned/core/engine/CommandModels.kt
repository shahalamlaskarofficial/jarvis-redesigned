package com.jarvis.redesigned.core.engine

enum class ExecutionLayer { NATIVE, LOCAL_AI, CLOUD_AI, SYSTEM }
enum class RiskLevel { LOW, SENSITIVE }
enum class SearchEngineTarget { GOOGLE, YOUTUBE, IMAGES }
enum class MediaCommandType { PLAY_PAUSE, NEXT, PREVIOUS }

sealed class ParsedCommand {
    data class OpenApp(val appQuery: String) : ParsedCommand()
    data class Flashlight(val turnOn: Boolean?) : ParsedCommand()
    data class Volume(val action: VolumeAction, val percent: Int? = null) : ParsedCommand()
    data class Brightness(val percent: Int) : ParsedCommand()
    data class SetTimer(val durationSeconds: Int, val label: String) : ParsedCommand()
    data class SetAlarm(val hour24: Int, val minute: Int, val label: String) : ParsedCommand()
    data class OpenSystemPanel(val panel: SystemPanel) : ParsedCommand()
    data class WebSearch(val target: SearchEngineTarget, val query: String) : ParsedCommand()
    data class ShareText(val text: String) : ParsedCommand()
    data class RememberFact(val key: String, val value: String) : ParsedCommand()
    data class RecallFact(val query: String) : ParsedCommand()
    data class SensitiveRequest(val actionSummary: String, val rawText: String) : ParsedCommand()
    data class MediaControl(val type: MediaCommandType) : ParsedCommand()
    data object ReadClipboard : ParsedCommand()
    data class CreateCalendarEvent(val title: String) : ParsedCommand()
    data class LookupContact(val query: String) : ParsedCommand()
    data class ComposeEmail(val to: String, val subject: String) : ParsedCommand()
    data class DeepResearch(val topic: String) : ParsedCommand()
    data class AnalyzeWebsite(val url: String) : ParsedCommand()
    data class VerifyClaim(val claim: String) : ParsedCommand()
    data class FetchNews(val topic: String) : ParsedCommand()
    data class PlanGoal(val goal: String) : ParsedCommand()
    data class AddReminder(val title: String, val minutes: Long) : ParsedCommand()
    data class ControlSmartDevice(val deviceQuery: String, val turnOn: Boolean) : ParsedCommand()
    data object RunSpeedTest : ParsedCommand()
    data object SystemDiagnostics : ParsedCommand()
    data object TimeAndDate : ParsedCommand()
    data object Help : ParsedCommand()
    data class Unmatched(val rawText: String) : ParsedCommand()
}

enum class VolumeAction { UP, DOWN, MUTE, MAX, SET_PERCENT }
enum class SystemPanel { WIFI, BLUETOOTH, SETTINGS, BATTERY }

sealed class CommandResult {
    data class Success(val message: String, val actionType: String, val layer: ExecutionLayer = ExecutionLayer.NATIVE) : CommandResult()
    data class PermissionRequired(val message: String, val permissionId: String, val actionType: String) : CommandResult()
    data class ConfirmationRequired(val message: String, val actionType: String, val proposedAction: String) : CommandResult()
    data class Failure(val message: String, val actionType: String) : CommandResult()
    data class HandOffToAi(val originalText: String) : CommandResult()
}
