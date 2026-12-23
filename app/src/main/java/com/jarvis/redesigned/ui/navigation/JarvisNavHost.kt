package com.jarvis.redesigned.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jarvis.redesigned.ui.components.JarvisBackground
import com.jarvis.redesigned.ui.components.JarvisLogoMark
import com.jarvis.redesigned.ui.screens.JarvisHubScreen
import com.jarvis.redesigned.ui.screens.JarvisSettingsScreen
import com.jarvis.redesigned.ui.screens.JarvisStageScreen
import com.jarvis.redesigned.ui.theme.LocalJarvisColors
import com.jarvis.redesigned.ui.viewmodel.JarvisUiState
import com.jarvis.redesigned.ui.viewmodel.JarvisViewModel

private object Routes {
    const val STAGE = "stage"
    const val HUB = "hub"
    const val SETTINGS = "settings"
}

/**
 * Ultra-Clean 3-Screen Architecture:
 * 1. STAGE — Full-focus Iron Man Particle Orb + Live Conversational Stream + Command Capsule
 * 2. HUB — Memory, Routines & Power Tools
 * 3. SETTINGS — Brain, Voice & Look, System
 */
@Composable
fun JarvisAppShell(
    state: JarvisUiState,
    viewModel: JarvisViewModel,
    hostActivity: FragmentActivity
) {
    val colors = LocalJarvisColors.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.STAGE

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDeviceState()
    }

    JarvisBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentRoute != Routes.STAGE) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(6.dp))
                        JarvisLogoMark(size = 28.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (currentRoute) {
                                Routes.HUB -> "JARVIS Hub"
                                Routes.SETTINGS -> "Settings"
                                else -> "J.A.R.V.I.S"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.settings.emergencyDisableActive) "EMERGENCY LOCKDOWN" else state.brainModeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.settings.emergencyDisableActive) colors.danger else colors.accent
                        )
                    }

                    if (currentRoute == Routes.STAGE) {
                        IconButton(onClick = { navController.navigate(Routes.HUB) { launchSingleTop = true } }) {
                            Icon(Icons.Rounded.GridView, contentDescription = "Hub", tint = colors.textPrimary)
                        }
                        IconButton(onClick = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.accent)
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(navController = navController, startDestination = Routes.STAGE) {
                    composable(Routes.STAGE) {
                        JarvisStageScreen(
                            state = state,
                            onSubmitCommand = { viewModel.submitCommand(it) },
                            onToggleVoice = viewModel::toggleVoiceListening,
                            onSpeakMessage = viewModel::speakMessage,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onToggleWakeWord = viewModel::toggleWakeWordService,
                            onToggleOverlay = viewModel::toggleFloatingOverlay,
                            onAnalyzeCameraBitmap = viewModel::analyzeCameraBitmap,
                            onAnalyzeImageUri = viewModel::analyzeImageUri,
                            onAskVisualQuestion = viewModel::askVisualQuestion,
                            onExportOcrToPdf = viewModel::exportScannedOcrToPdf,
                            onClearVision = viewModel::clearVisionResult,
                            onAnalyzeDocument = viewModel::analyzeDocument,
                            onAskAiAboutDocument = viewModel::askAiAboutDocument,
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
                            onClearConversation = viewModel::clearConversation,
                            onDismissSetupBanner = viewModel::dismissSetupBanner,
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } }
                        )
                    }

                    composable(Routes.HUB) {
                        JarvisHubScreen(
                            state = state,
                            onRunCommandAndReturn = { cmd ->
                                viewModel.submitCommand(cmd)
                                navController.popBackStack()
                            },
                            onMemorySearchChange = viewModel::updateMemorySearch,
                            onSaveMemory = viewModel::saveMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onExportFullBackup = viewModel::exportFullBackupJson,
                            onImportFullBackup = viewModel::importFullBackupJson,
                            onPushCloudSync = viewModel::pushCloudSync,
                            onPullCloudSync = viewModel::pullCloudSync,
                            onSaveWorkflow = viewModel::saveWorkflow,
                            onToggleWorkflow = viewModel::toggleWorkflowEnabled,
                            onDeleteWorkflow = viewModel::deleteWorkflow,
                            onPlanGoal = viewModel::planGoalTasks,
                            onAddReminder = viewModel::addQuickReminder,
                            onRunTaskWithRecovery = viewModel::runTaskWithRecovery,
                            onDeleteTask = viewModel::deleteTask,
                            onInstallSkill = viewModel::installOrSaveSkill,
                            onToggleSkill = viewModel::toggleSkillEnabled,
                            onDeleteSkill = viewModel::deleteSkill,
                            onAddSmartDevice = viewModel::addSmartDevice,
                            onToggleSmartDevice = viewModel::toggleSmartDevice,
                            onDeleteSmartDevice = viewModel::deleteSmartDevice,
                            onSaveGitHubConfig = viewModel::saveGitHubCredentials,
                            onLoadGitHubRepos = viewModel::loadGitHubRepos,
                            onInspectRepoActions = viewModel::inspectRepoActions,
                            onRunApiTest = viewModel::runApiTest,
                            onRunCodeReview = viewModel::runStaticCodeReview,
                            onShowTerminalHelp = viewModel::showTerminalHelp,
                            onGeneratePdf = viewModel::generatePdfDocument,
                            onShareFile = viewModel::shareGeneratedFile,
                            onRunSpeedTest = viewModel::runInternetSpeedTest
                        )
                    }

                    composable(Routes.SETTINGS) {
                        JarvisSettingsScreen(
                            state = state,
                            onSelectAiMode = viewModel::setPreferredAiMode,
                            onToggleCloudEnabled = viewModel::setCloudEnabled,
                            onSelectCloudProviderType = viewModel::setCloudProviderType,
                            onSaveGeminiCredentials = viewModel::saveGeminiCredentials,
                            onSaveCustomProvider = viewModel::saveCustomProvider,
                            onTestCloudConnection = viewModel::testCloudConnection,
                            onImportLocalModel = viewModel::importLocalModel,
                            onDownloadLocalModel = viewModel::downloadLocalModel,
                            onSelectLocalModel = viewModel::selectLocalModel,
                            onDeleteLocalModel = viewModel::deleteLocalModel,
                            onUnloadLocalModel = viewModel::unloadLocalModelFromRam,
                            onPlayJarvisIntro = viewModel::playJarvisIntroSample,
                            onUpdateVoiceCalibration = viewModel::updateVoiceCalibration,
                            onSelectVoiceByName = viewModel::selectVoiceByName,
                            onToggleTtsAutoSpeak = viewModel::setTtsAutoSpeak,
                            onToggleContinuousConv = viewModel::setContinuousConversation,
                            onSaveCustomWakeWord = viewModel::setCustomWakeWord,
                            onToggleHudSfx = viewModel::setHudSoundEffects,
                            onToggleBootGreeting = viewModel::setBootGreeting,
                            onSelectLanguage = viewModel::setLanguageCode,
                            onSelectPersonality = viewModel::setPersonality,
                            onSelectMode = viewModel::applyAssistantMode,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectAccent = viewModel::setAccentPreset,
                            onSaveCustomAccentHex = viewModel::setCustomAccentHex,
                            onSelectAnimQuality = viewModel::setAnimationQuality,
                            onOpenPermission = viewModel::openPermissionById,
                            onRefreshPermissions = viewModel::refreshDeviceState,
                            onToggleBiometricLock = viewModel::setBiometricLock,
                            onTogglePersistentNotif = viewModel::setPersistentNotification,
                            onToggleFaceConsent = viewModel::setFaceRecognitionConsent,
                            onWipeEncryptedVault = { viewModel.wipeEncryptedVault(hostActivity) },
                            onToggleEmergencyDisable = { active -> viewModel.setEmergencyDisableProtected(hostActivity, active) }
                        )
                    }
                }
            }
        }
    }
}
