package com.jarvis.redesigned.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jarvis.redesigned.ui.components.JarvisBackground
import com.jarvis.redesigned.ui.components.JarvisLogoMark
import com.jarvis.redesigned.ui.screens.AutomationStudioScreen
import com.jarvis.redesigned.ui.screens.CommandCenterScreen
import com.jarvis.redesigned.ui.screens.ConversationsScreen
import com.jarvis.redesigned.ui.screens.MemoryCenterScreen
import com.jarvis.redesigned.ui.screens.SettingsScreen
import com.jarvis.redesigned.ui.screens.SkillsMarketplaceScreen
import com.jarvis.redesigned.ui.screens.SystemMonitorScreen
import com.jarvis.redesigned.ui.screens.ToolsHubScreen
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState
import com.jarvis.redesigned.ui.viewmodel.JarvisViewModel
import kotlinx.coroutines.launch

enum class JarvisRoute(val route: String, val title: String, val shortLabel: String, val icon: ImageVector, val showInBottomBar: Boolean) {
    COMMAND_CENTER("command_center", "Command Center", "Core", Icons.Rounded.Bolt, true),
    CONVERSATIONS("conversations", "Conversations", "Chat", Icons.Rounded.Chat, true),
    TOOLS_HUB("tools_hub", "Intelligence Tools", "Tools", Icons.Rounded.GridView, true),
    MEMORY_CENTER("memory_center", "Memory Vault", "Memory", Icons.Rounded.Memory, false),
    SKILLS_MARKETPLACE("skills_marketplace", "Skills Marketplace", "Skills", Icons.Rounded.Extension, false),
    AUTOMATION_STUDIO("automation_studio", "Automation Studio", "Studio", Icons.Rounded.AccountTree, false),
    SYSTEM_MONITOR("system_monitor", "System Monitor", "Monitor", Icons.Rounded.MonitorHeart, true),
    SETTINGS("settings", "Settings", "Settings", Icons.Rounded.Settings, true)
}

@Composable
fun JarvisAppShell(state: JarvisUiState, viewModel: JarvisViewModel, hostActivity: FragmentActivity) {
    val colors = LocalJarvisColors.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = JarvisRoute.entries.firstOrNull { it.route == backStackEntry?.destination?.route } ?: JarvisRoute.COMMAND_CENTER

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDeviceState() }
    LaunchedEffect(currentRoute) { if (currentRoute == JarvisRoute.SYSTEM_MONITOR || currentRoute == JarvisRoute.COMMAND_CENTER) viewModel.refreshDeviceState() }

    fun navigateTo(target: JarvisRoute) {
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = colors.bgBottom, drawerContentColor = colors.textPrimary) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    JarvisLogoMark(size = 38.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("J.A.R.V.I.S", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                        Text("v5.0 Complete Suite", style = MaterialTheme.typography.labelMedium, color = colors.accent)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                JarvisRoute.entries.forEach { dest ->
                    NavigationDrawerItem(
                        label = { Text(dest.title) },
                        icon = { Icon(dest.icon, contentDescription = dest.title) },
                        selected = currentRoute == dest,
                        onClick = { scope.launch { drawerState.close() }; navigateTo(dest) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = colors.accent.copy(alpha = 0.16f),
                            selectedIconColor = colors.accent, selectedTextColor = colors.textPrimary,
                            unselectedIconColor = colors.textSecondary, unselectedTextColor = colors.textSecondary
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        JarvisBackground {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    GlassTopBar(
                        title = currentRoute.title,
                        subtitle = if (state.settings.emergencyDisableActive) "EMERGENCY LOCKDOWN ACTIVE" else "${state.settings.assistantMode.displayName.uppercase()} · ${state.settings.activeProfileId.uppercase()}",
                        isEmergency = state.settings.emergencyDisableActive,
                        onMenuClick = { scope.launch { drawerState.open() } }
                    )
                },
                bottomBar = { GlassBottomBar(currentRoute = currentRoute, onSelect = { navigateTo(it) }) }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavHost(navController = navController, startDestination = JarvisRoute.COMMAND_CENTER.route) {
                        composable(JarvisRoute.COMMAND_CENTER.route) {
                            CommandCenterScreen(
                                state = state,
                                onExecuteCommand = { viewModel.submitCommand(it) },
                                onToggleVoice = viewModel::toggleVoiceListening,
                                onSpeakText = viewModel::speakMessage,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onToggleWakeWord = viewModel::toggleWakeWordService,
                                onSelectMode = viewModel::applyAssistantMode,
                                onToggleOverlay = viewModel::toggleFloatingOverlay,
                                onAnalyzeDocument = viewModel::analyzeDocument,
                                onAskAiAboutDocument = { viewModel.askAiAboutDocument() },
                                onClearDocument = viewModel::clearAnalyzedDocument,
                                onConfirmWorkflowStep = viewModel::confirmWorkflowStep,
                                onConfirmSensitiveAction = { approve -> viewModel.confirmSensitiveAction(hostActivity, approve) },
                                onQuickWebSearch = viewModel::executeQuickWebSearch,
                                onApproveCloudConsent = viewModel::approveCloudConsent,
                                onDismissCloudConsent = viewModel::dismissCloudConsent,
                                onApproveActionProposal = viewModel::approveActionProposal,
                                onDismissActionProposal = viewModel::dismissActionProposal,
                                onGrantPermission = viewModel::openPermissionById,
                                onRefreshPermissions = viewModel::refreshDeviceState,
                                onOpenTools = { navigateTo(JarvisRoute.TOOLS_HUB) },
                                onOpenSkills = { navigateTo(JarvisRoute.SKILLS_MARKETPLACE) },
                                onOpenStudio = { navigateTo(JarvisRoute.AUTOMATION_STUDIO) },
                                onOpenSettings = { navigateTo(JarvisRoute.SETTINGS) }
                            )
                        }
                        composable(JarvisRoute.CONVERSATIONS.route) {
                            ConversationsScreen(
                                state = state,
                                onSendMessage = { viewModel.submitCommand(it) },
                                onToggleVoice = viewModel::toggleVoiceListening,
                                onSpeakMessage = viewModel::speakMessage,
                                onQuickWebSearch = viewModel::executeQuickWebSearch,
                                onOpenSettings = { navigateTo(JarvisRoute.SETTINGS) },
                                onApproveCloudConsent = viewModel::approveCloudConsent,
                                onDismissCloudConsent = viewModel::dismissCloudConsent,
                                onApproveActionProposal = viewModel::approveActionProposal,
                                onDismissActionProposal = viewModel::dismissActionProposal,
                                onClearHistory = viewModel::clearConversation,
                                onGrantPermission = viewModel::openPermissionById,
                                onRefreshPermissions = viewModel::refreshDeviceState
                            )
                        }
                        composable(JarvisRoute.TOOLS_HUB.route) {
                            ToolsHubScreen(
                                state = state,
                                onAnalyzeCameraBitmap = viewModel::analyzeCameraBitmap,
                                onAnalyzeImageUri = viewModel::analyzeImageUri,
                                onAskVisualQuestion = viewModel::askVisualQuestion,
                                onExportOcrToPdf = viewModel::exportScannedOcrToPdf,
                                onToggleFaceConsent = viewModel::setFaceRecognitionConsent,
                                onRunDeepResearch = viewModel::runDeepResearch,
                                onRunWebsiteAnalysis = viewModel::runWebsiteAnalysis,
                                onRunFactVerify = viewModel::runFactVerification,
                                onLoadNews = viewModel::loadLiveNews,
                                onGeneratePdf = viewModel::generatePdfDocument,
                                onGenerateMarkdown = viewModel::generateMarkdownDoc,
                                onShareGeneratedFile = viewModel::shareGeneratedFile,
                                onSaveGitHubConfig = viewModel::saveGitHubCredentials,
                                onLoadGitHubRepos = viewModel::loadGitHubRepos,
                                onInspectRepoActions = viewModel::inspectRepoActions,
                                onRunApiTest = viewModel::runApiTest,
                                onRunCodeReview = viewModel::runStaticCodeReview,
                                onShowTerminalHelp = viewModel::showTerminalHelp,
                                onPlanGoal = viewModel::planGoalTasks,
                                onAddReminder = viewModel::addQuickReminder,
                                onRunTaskWithRecovery = viewModel::runTaskWithRecovery,
                                onDeleteTask = viewModel::deleteTask,
                                onAddSmartDevice = viewModel::addSmartDevice,
                                onToggleSmartDevice = viewModel::toggleSmartDevice,
                                onDeleteSmartDevice = viewModel::deleteSmartDevice,
                                onSaveSmartHomeHub = viewModel::saveSmartHomeHubConfig,
                                onRefreshPermissions = viewModel::refreshDeviceState
                            )
                        }
                        composable(JarvisRoute.MEMORY_CENTER.route) {
                            MemoryCenterScreen(state = state, onSearchChange = viewModel::updateMemorySearch, onSaveMemory = viewModel::saveMemory, onDeleteMemory = viewModel::deleteMemory)
                        }
                        composable(JarvisRoute.SKILLS_MARKETPLACE.route) {
                            SkillsMarketplaceScreen(
                                state = state,
                                onRunSkillCommand = { cmd -> viewModel.submitCommand(cmd); navigateTo(JarvisRoute.COMMAND_CENTER) },
                                onInstallOrSaveSkill = viewModel::installOrSaveSkill,
                                onToggleSkill = viewModel::toggleSkillEnabled,
                                onDeleteSkill = viewModel::deleteSkill,
                                onExportSkillsJson = viewModel::exportSkillsJson,
                                onImportSkillsJson = viewModel::importSkillsJson,
                                onDismissBanner = viewModel::clearStudioBanner
                            )
                        }
                        composable(JarvisRoute.AUTOMATION_STUDIO.route) {
                            AutomationStudioScreen(
                                state = state,
                                onRunRoutine = { cmd -> viewModel.submitCommand(cmd); navigateTo(JarvisRoute.COMMAND_CENTER) },
                                onSaveWorkflow = viewModel::saveWorkflow,
                                onToggleWorkflow = viewModel::toggleWorkflowEnabled,
                                onDeleteWorkflow = viewModel::deleteWorkflow,
                                onExportWorkflowsJson = viewModel::exportWorkflowsJson,
                                onImportWorkflowsJson = viewModel::importWorkflowsJson,
                                onDismissBanner = viewModel::clearStudioBanner
                            )
                        }
                        composable(JarvisRoute.SYSTEM_MONITOR.route) {
                            SystemMonitorScreen(
                                state = state,
                                onRefresh = viewModel::refreshDeviceState,
                                onRunSpeedTest = viewModel::runInternetSpeedTest,
                                onOpenPermission = viewModel::openPermissionById,
                                onToggleEmergencyDisable = { active -> viewModel.setEmergencyDisableProtected(hostActivity, active) },
                                onReadClipboard = viewModel::readClipboardToConsole,
                                onQuickSms = { viewModel.openQuickSms("", "") },
                                onQuickEmail = { viewModel.openQuickEmail("", "Message from JARVIS") },
                                onQuickDialer = { viewModel.openQuickDialer("") },
                                onQuickCalendar = { viewModel.openQuickCalendar("JARVIS Event") },
                                onClearNotifications = viewModel::clearNotificationsBuffer,
                                onAskAiAboutScreen = { viewModel.askAiAboutCapturedScreen(); navigateTo(JarvisRoute.CONVERSATIONS) },
                                onClearScreenSnapshot = viewModel::clearScreenSnapshot,
                                onExportAuditLogs = viewModel::exportAuditLogsText,
                                onClearLogs = { viewModel.clearActionLogsProtected(hostActivity) }
                            )
                        }
                        composable(JarvisRoute.SETTINGS.route) {
                            SettingsScreen(
                                state = state,
                                onSelectTheme = viewModel::setThemeMode,
                                onSelectAccent = viewModel::setAccentPreset,
                                onSaveCustomAccentHex = viewModel::setCustomAccentHex,
                                onSelectAnimQuality = viewModel::setAnimationQuality,
                                onSelectMode = viewModel::applyAssistantMode,
                                onSelectPersonality = viewModel::setPersonality,
                                onSaveBriefingConfig = viewModel::saveBriefingConfig,
                                onToggleOverlay = viewModel::toggleFloatingOverlay,
                                onSelectAiMode = viewModel::setPreferredAiMode,
                                onToggleCloudEnabled = viewModel::setCloudEnabled,
                                onSelectCloudProviderType = viewModel::setCloudProviderType,
                                onSaveGeminiCredentials = viewModel::saveGeminiCredentials,
                                onSaveCustomProvider = viewModel::saveCustomProvider,
                                onTestCloudConnection = viewModel::testCloudConnection,
                                onToggleMultiAgent = viewModel::setMultiAgentEnabled,
                                onToggleEmotionIntel = viewModel::setEmotionalIntelligence,
                                onWipeEncryptedVault = { viewModel.wipeEncryptedVault(hostActivity) },
                                onToggleRequireCloudConsent = viewModel::setRequireCloudConsent,
                                onSelectLanguage = viewModel::setLanguageCode,
                                onToggleTtsAutoSpeak = viewModel::setTtsAutoSpeak,
                                onToggleWakeWord = viewModel::toggleWakeWordService,
                                onSaveCustomWakeWord = viewModel::setCustomWakeWord,
                                onToggleContinuousConv = viewModel::setContinuousConversation,
                                onSaveVoiceAuth = viewModel::saveVoiceAuth,
                                onImportLocalModel = viewModel::importLocalModel,
                                onDownloadLocalModel = { url -> viewModel.downloadLocalModel(url) },
                                onSelectLocalModel = viewModel::selectLocalModel,
                                onDeleteLocalModel = viewModel::deleteLocalModel,
                                onUnloadLocalModel = viewModel::unloadLocalModelFromRam,
                                onSwitchProfile = viewModel::switchUserProfile,
                                onCreateProfile = viewModel::createUserProfile,
                                onToggleEncryptMemories = viewModel::setEncryptNewMemories,
                                onExportFullBackup = viewModel::exportFullBackupJson,
                                onImportFullBackup = viewModel::importFullBackupJson,
                                onPushCloudSync = viewModel::pushCloudSync,
                                onPullCloudSync = viewModel::pullCloudSync,
                                onTogglePersistentNotif = viewModel::setPersistentNotification,
                                onCheckUpdates = viewModel::checkForAppUpdates,
                                onRefreshPermissions = viewModel::refreshDeviceState,
                                onToggleTrustedAutonomy = viewModel::setTrustedAutonomy,
                                onToggleBiometricLock = viewModel::setBiometricLock,
                                onToggleEmergencyDisable = { active -> viewModel.setEmergencyDisableProtected(hostActivity, active) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTopBar(title: String, subtitle: String, isEmergency: Boolean, onMenuClick: () -> Unit) {
    val colors = LocalJarvisColors.current
    Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenuClick) { Icon(Icons.Rounded.Menu, contentDescription = "Open menu", tint = colors.textPrimary) }
        JarvisLogoMark(size = 26.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = if (isEmergency) colors.danger else colors.accent)
        }
    }
}

@Composable
private fun GlassBottomBar(currentRoute: JarvisRoute, onSelect: (JarvisRoute) -> Unit) {
    val colors = LocalJarvisColors.current
    val bottomItems = JarvisRoute.entries.filter { it.showInBottomBar }
    val shape = RoundedCornerShape(26.dp)
    Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(shape).background(colors.glassSurfaceStrong).border(1.dp, colors.glassHighlight, shape).padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            bottomItems.forEach { dest ->
                val selected = currentRoute == dest
                val itemColor = if (selected) colors.accent else colors.textSecondary
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) colors.accent.copy(alpha = 0.14f) else Color.Transparent).clickable { onSelect(dest) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(dest.icon, contentDescription = dest.title, tint = itemColor, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(dest.shortLabel, style = MaterialTheme.typography.labelMedium, color = itemColor, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
