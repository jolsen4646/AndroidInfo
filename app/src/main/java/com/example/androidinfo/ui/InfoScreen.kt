package com.example.androidinfo.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.androidinfo.BuildConfig
import com.example.androidinfo.R
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.cards.Cards
import com.example.androidinfo.tests.DocumentTestPage
import com.example.androidinfo.tests.NfcCardTest
import com.example.androidinfo.tests.VibrationTest

/** Only the summary card starts open; every detail card opens on tap. */
private val EXPANDED_BY_DEFAULT = listOf("basics")

/** A permission dialog is hardly answered this fast, so a quicker refusal means none was shown. Busy devices need up to half of it. */
private const val NO_DIALOG_MS = 1_000L

private const val VIBRATING = "Vibrating. If you feel nothing, check the vibration setting."
private const val NO_VIBRATION = "Android did not allow the vibration"

private fun openAppSettings(context: Context) {
    AppLog.info("Opening this app's page in Settings")
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        // No settings screen on this device; the row keeps saying it is blocked.
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(viewModel: InfoViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val nfcTest by viewModel.nfcTest.collectAsStateWithLifecycle()
    val printTest by viewModel.printTest.collectAsStateWithLifecycle()
    val deviceTest by viewModel.deviceTest.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(EXPANDED_BY_DEFAULT) }
    var showAntenna by rememberSaveable { mutableStateOf(false) }

    // A permission is only ever asked for here, in answer to a tap: on a row or test that needs it,
    // or on the top-bar button that asks for everything the rows still need.
    val lockedGroups = remember(sections) { Cards.lockedGroups(sections) }
    var pendingGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var requestedAt by rememberSaveable { mutableLongStateOf(0L) }
    val permissionLauncher = rememberLauncherForActivityResult(RequestMultiplePermissions()) { result ->
        val groups = pendingGroups.map { PermissionGroup.valueOf(it) }
        pendingGroups = emptyList()
        // A refusal that comes back at once means Android showed no dialog: the user chose
        // "don't ask again" earlier, and only Settings can change it now.
        val noDialog = result.values.none { it } && SystemClock.elapsedRealtime() - requestedAt < NO_DIALOG_MS
        viewModel.onPermissionResult(groups, noDialog)
        if (noDialog) openAppSettings(context)
    }
    fun request(groups: Collection<PermissionGroup>) {
        val permissions = viewModel.permissionsFor(groups)
        if (permissions.isEmpty()) return viewModel.refresh()
        pendingGroups = groups.map { it.name }
        AppLog.info("Permission request: ${groups.joinToString { it.name }}")
        requestedAt = SystemClock.elapsedRealtime()
        permissionLauncher.launch(permissions)
    }

    // Only used before Android 10, which cannot save to Download without a storage permission.
    val fileChooser = rememberLauncherForActivityResult(CreateDocument(ReportSaver.MIME_TYPE)) { file ->
        if (file != null) viewModel.saveReport(file)
    }
    fun saveReport() {
        if (ReportSaver.savesToDownloads) return viewModel.saveReport()
        try {
            fileChooser.launch(ReportExporter.fileName(sections))
        } catch (_: ActivityNotFoundException) {
            viewModel.onNoFileChooser()
        }
    }
    val saveMessage by viewModel.saveMessage.collectAsStateWithLifecycle()
    LaunchedEffect(saveMessage) {
        saveMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.onSaveMessageShown()
        }
    }

    fun startNfcTest() = viewModel.startNfcTest(switchedOn = activity != null && NfcCardTest.available(activity))

    LaunchedEffect("location" in expanded) {
        viewModel.setLocationCardOpen("location" in expanded)
    }

    // NFC, biometric enrolment and similar can change while the app is in the background.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {
            // Leaving the app ends a test; rotating the screen does not.
            if (activity?.isChangingConfigurations != true) viewModel.closeDeviceTest()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("AndroidInfo")
                            Text(
                                "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        // Only there while some row is still waiting for a permission.
                        if (lockedGroups.isNotEmpty()) {
                            IconButton(onClick = { request(lockedGroups) }) {
                                Icon(painterResource(R.drawable.ic_permissions), contentDescription = "Allow all permissions")
                            }
                        }
                        IconButton(
                            onClick = { ReportExporter.share(context, sections) },
                            enabled = sections.isNotEmpty(),
                        ) {
                            Icon(painterResource(R.drawable.ic_share), contentDescription = "Share report")
                        }
                        IconButton(onClick = ::saveReport, enabled = sections.isNotEmpty()) {
                            Icon(painterResource(R.drawable.ic_save), contentDescription = "Save report")
                        }
                    },
                )
            },
        ) { padding ->
            if (sections.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = viewModel::refreshAll,
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(sections, key = { it.id }) { section ->
                            SectionCard(
                                section = section,
                                expanded = section.id in expanded,
                                onToggle = {
                                    expanded = if (section.id in expanded) expanded - section.id else expanded + section.id
                                },
                                onAction = { action ->
                                    when (action) {
                                        InfoAction.ShowNfcAntenna -> showAntenna = true
                                        InfoAction.TestNfc -> startNfcTest()
                                        is InfoAction.DeviceTest -> viewModel.openDeviceTest(action)?.let { request(listOf(it)) }
                                        InfoAction.TestVibration -> {
                                            val started = VibrationTest.run(context)
                                            Toast.makeText(context, if (started) VIBRATING else NO_VIBRATION, Toast.LENGTH_SHORT).show()
                                        }
                                        is InfoAction.TestPrint -> viewModel.startPrintTest(action)
                                        InfoAction.PrintTestPage -> activity?.let { DocumentTestPage.print(it, viewModel.testPrintLines()) }
                                        is InfoAction.RequestPermission -> request(listOf(action.group))
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        nfcTest?.let {
            NfcTestDialog(it, onCard = viewModel::onNfcCard, onAgain = ::startNfcTest, onClose = viewModel::closeNfcTest)
        }
        printTest?.let { PrintTestDialog(it, onClose = viewModel::closePrintTest) }

        when (val test = deviceTest) {
            null -> Unit
            InfoAction.IdentifyDisplays -> IdentifyDisplays(onClose = viewModel::closeDeviceTest)
            InfoAction.TestPatterns -> PatternTest(onClose = viewModel::closeDeviceTest)
            is InfoAction.TestTouch -> TouchTest(test.displayId, onClose = viewModel::closeDeviceTest)
            InfoAction.TestKeys -> {
                val keyLog by viewModel.keyLog.collectAsStateWithLifecycle()
                KeyTestScreen(keyLog, onText = viewModel::onTextReceived, onCopied = viewModel::onTextCopied, onClose = viewModel::closeDeviceTest)
            }
            is InfoAction.TestCamera -> CameraPreviewScreen(test.cameraId, onClose = viewModel::closeDeviceTest)
            is InfoAction.TestFlashlight -> {
                val light by viewModel.flashlight.collectAsStateWithLifecycle()
                FlashlightTestDialog(test.cameraId, light, onSwitch = viewModel::switchFlashlight, onClose = viewModel::closeDeviceTest)
            }
            InfoAction.TestSensors -> SensorTestScreen(onClose = viewModel::closeDeviceTest)
            InfoAction.TestMicrophone -> MicrophoneTestDialog(onClose = viewModel::closeDeviceTest)
            InfoAction.TestSpeaker -> viewModel.speakerTest?.let { SpeakerTestScreen(it, onClose = viewModel::closeDeviceTest) }
        }

        if (showAntenna) {
            viewModel.antennaData()?.let { NfcAntennaOverlay(data = it, onDismiss = { showAntenna = false }) }
        }
    }
}

@Composable
private fun SectionCard(
    section: InfoSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAction: (InfoAction) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(section.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(
                painter = painterResource(R.drawable.ic_expand),
                contentDescription = if (expanded) "Collapse" else "Expand",
                modifier = Modifier.rotate(if (expanded) 180f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(bottom = 8.dp)) {
                section.groups.forEachIndexed { index, group ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    group.title?.let {
                        Text(
                            text = it,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    for (item in group.items) {
                        InfoRow(item, onAction)
                    }
                }
            }
        }
    }
}
