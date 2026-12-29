package com.example.androidinfo.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.hardware.usb.UsbManager
import android.location.LocationManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkRequest
import android.net.Uri
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidinfo.data.DeviceReadings
import com.example.androidinfo.data.InfoAction
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.LiveReadings
import com.example.androidinfo.data.StaticReadings
import com.example.androidinfo.data.cards.Cards
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.readers.BuildInfo
import com.example.androidinfo.data.AppLog
import com.example.androidinfo.data.PermissionGroup
import com.example.androidinfo.data.PrintJob
import com.example.androidinfo.data.PrinterTarget
import com.example.androidinfo.data.readers.PermissionReader
import com.example.androidinfo.data.readers.Readers
import com.example.androidinfo.data.readers.SatelliteSkyReader
import com.example.androidinfo.nfc.NfcAntennaData
import com.example.androidinfo.tests.EscPos
import com.example.androidinfo.tests.Flashlight
import com.example.androidinfo.tests.FlashlightState
import com.example.androidinfo.tests.KeyLog
import com.example.androidinfo.tests.KeyPress
import com.example.androidinfo.tests.NfcCardResult
import com.example.androidinfo.tests.PrintTestException
import com.example.androidinfo.tests.PrinterTest
import com.example.androidinfo.tests.SpeakerTest
import com.example.androidinfo.tests.VibrationTest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class InfoViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context get() = getApplication()

    /** Fixed device and OS facts, read once and shared by every card that shows them. */
    private val build = BuildInfo.read()

    /** Readings that only change on hardware or settings events; retaken on [refresh]. */
    private val staticReadings = MutableStateFlow<StaticReadings?>(null)
    private val reloadRequests = Channel<Unit>(Channel.CONFLATED)

    private val _refreshing = MutableStateFlow(false)

    /** True from [refreshAll] until its readings have been taken. */
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Set by the screen; the GPS receiver runs only while this is true and the app is in front. */
    @Volatile private var locationCardOpen = false

    /** Cuts the wait for the next live reading short, when something has just made it worth taking. */
    private val liveRequests = Channel<Unit>(Channel.CONFLATED)

    /** Readings with moving values, taken every [LIVE_INTERVAL] while the UI is collecting. */
    private val liveReadings: Flow<LiveReadings> = flow {
        try {
            while (true) {
                // Satellites are only reported while the receiver is on, so it follows the Location card.
                SatelliteSkyReader.setActive(context, locationCardOpen)
                emit(Readers.live(context, build))
                withTimeoutOrNull(LIVE_INTERVAL) { liveRequests.receive() }
            }
        } finally {
            // The screen stopped collecting (app in the background): never leave the receiver on.
            SatelliteSkyReader.setActive(context, false)
        }
    }.flowOn(Dispatchers.IO)

    /** Every card is built from the same readings, so each value is read once however many cards show it. */
    val sections: StateFlow<List<InfoSection>> =
        combine(staticReadings, liveReadings) { static, live ->
            if (static == null) emptyList() else Cards.build(DeviceReadings(build, live, static))
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    /**
     * Availability also flips whenever any app opens or closes a camera, so only a change in
     * the set of camera IDs (an external camera plugged in or removed) triggers a reload.
     */
    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        private var knownIds: List<String>? = null

        private fun check() {
            val ids = guarded { cameraManager.cameraIdList.toList() } ?: return
            if (knownIds != null && knownIds != ids) refresh()
            knownIds = ids
        }

        override fun onCameraAvailable(cameraId: String) = check()
        override fun onCameraUnavailable(cameraId: String) = check()
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** Headphones, USB audio and Bluetooth devices coming and going. */
    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
    }

    /** Keyboards, mice and game controllers coming and going. */
    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = Unit // Fires for trivial changes; resume covers the rest.
    }

    /** Connecting, disconnecting, or a change of address or DNS on any network. */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refresh()
    }

    /** Bluetooth, NFC or location switched on or off, or a USB device plugged in or out, with the app still in front. */
    private val switchReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (request in reloadRequests) {
                val byHand = _refreshing.value
                val started = SystemClock.elapsedRealtime()
                val readings = Readers.static(context)
                staticReadings.value = readings
                AppLog.debug("Static readings taken in ${SystemClock.elapsedRealtime() - started} ms; failed readers: ${readings.errors.keys}")
                delay(RELOAD_DEBOUNCE) // Display events arrive in bursts (e.g. on rotation).
                if (byHand) _refreshing.value = false // After the pause, so that the spinner is seen.
            }
        }
        refresh()
        displayManager.registerDisplayListener(displayListener, mainHandler)
        cameraManager.registerAvailabilityCallback(cameraCallback, mainHandler)
        audioManager.registerAudioDeviceCallback(audioCallback, mainHandler)
        inputManager.registerInputDeviceListener(inputListener, mainHandler)
        // Needs ACCESS_NETWORK_STATE, which is granted at install; guarded in case a device refuses.
        guarded { connectivityManager.registerNetworkCallback(NetworkRequest.Builder().build(), networkCallback) }
        registerSwitchReceiver()
    }

    /**
     * Exported, because Android sends these from its Bluetooth and NFC processes, which a
     * non-exported receiver would not hear. Only the system may send them, and all they do is
     * cause a re-read.
     */
    @SuppressLint("UnspecifiedRegisterReceiverFlag") // The flag exists only from API 33.
    private fun registerSwitchReceiver() {
        val switches = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(switchReceiver, switches, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(switchReceiver, switches)
        }
    }

    /** Retakes the static readings. Called on resume, since settings may have changed. */
    fun refresh() {
        reloadRequests.trySend(Unit)
    }

    /** Retakes every reading, live ones included. For the user's pull-to-refresh. */
    fun refreshAll() {
        _refreshing.value = true
        refresh()
        liveRequests.trySend(Unit)
    }

    fun setLocationCardOpen(open: Boolean) {
        if (locationCardOpen == open) return
        locationCardOpen = open
        liveRequests.trySend(Unit) // Starts or stops the GPS receiver now.
    }

    /** What to ask Android for to unlock [groups]. Empty when this Android version needs no dialog for them. */
    fun permissionsFor(groups: Collection<PermissionGroup>): Array<String> =
        groups.flatMap { PermissionReader.permissionsFor(it) }.distinct().toTypedArray()

    /**
     * Records the outcome of a request for [groups], then re-reads everything. [noDialog] means
     * Android refused without showing anything, so only Settings can allow them now.
     */
    fun onPermissionResult(groups: Collection<PermissionGroup>, noDialog: Boolean) {
        // Group names and outcomes only; never what a permission unlocked.
        val outcome = groups.joinToString { "${it.name}=${if (PermissionReader.granted(context, it)) "granted" else "refused"}" }
        AppLog.info("Permission result: $outcome" + if (noDialog) " (Android showed no dialog: marked blocked)" else "")
        for (group in groups) {
            when {
                noDialog -> PermissionReader.setBlocked(context, group, true)
                // A dialog was shown. For one group that proves it is not blocked; for several,
                // only a grant does, since Android skips the blocked ones silently.
                groups.size == 1 || PermissionReader.granted(context, group) -> PermissionReader.setBlocked(context, group, false)
            }
        }
        val test = waitingTest
        waitingTest = null
        if (test?.needs?.let { PermissionReader.granted(context, it) } == true) show(test)
        refresh()
        liveRequests.trySend(Unit) // The GPS receiver may be allowed to start now.
    }

    private val _saveMessage = MutableStateFlow<String?>(null)

    /** The outcome of the last save, until the screen has shown it. */
    val saveMessage: StateFlow<String?> = _saveMessage.asStateFlow()
    private var saving: Job? = null

    /** Saves the report to [file], or straight to the Download folder when there is none (Android 10 and newer). */
    fun saveReport(file: Uri? = null) {
        if (saving?.isActive == true) return
        saving = viewModelScope.launch {
            // Empty for a moment if Android restarted the app while the user was choosing a file.
            val cards = sections.first { it.isNotEmpty() }
            _saveMessage.value = withContext(Dispatchers.IO) {
                val json = ReportExporter.toJson(cards)
                when {
                    file != null -> if (ReportSaver.saveTo(context, file, json)) "Report saved" else null
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                        ReportSaver.saveToDownloads(context, ReportExporter.fileName(cards), json)?.let { "Saved to $it" }
                    else -> null
                }
            } ?: SAVE_FAILED
        }
    }

    /** This device has no screen for choosing a file. */
    fun onNoFileChooser() {
        AppLog.warn("Report not saved: no screen for choosing a file")
        _saveMessage.value = SAVE_FAILED
    }

    fun onSaveMessageShown() {
        _saveMessage.value = null
    }

    private val _nfcTest = MutableStateFlow<NfcTestState?>(null)

    /** The NFC test in progress or its result; null when none is open. */
    val nfcTest: StateFlow<NfcTestState?> = _nfcTest.asStateFlow()
    private var nfcTimeout: Job? = null

    /** [switchedOn] is whether there is an NFC adapter that is on. */
    fun startNfcTest(switchedOn: Boolean) {
        nfcTimeout?.cancel()
        val attempt = (_nfcTest.value?.attempt ?: 0) + 1
        if (!switchedOn) {
            _nfcTest.value = NfcTestState(attempt, NfcTestState.Phase.SWITCHED_OFF)
            return
        }
        AppLog.info("NFC test: waiting for a card")
        val waiting = NfcTestState(attempt, NfcTestState.Phase.WAITING)
        _nfcTest.value = waiting
        nfcTimeout = viewModelScope.launch {
            delay(NFC_WAIT)
            if (_nfcTest.compareAndSet(waiting, waiting.copy(phase = NfcTestState.Phase.TIMED_OUT))) AppLog.info("NFC test: no card")
        }
    }

    /** Called from the NFC thread. A card held up while another is shown is ignored. */
    fun onNfcCard(card: NfcCardResult) {
        val waiting = _nfcTest.value?.takeIf { it.phase == NfcTestState.Phase.WAITING } ?: return
        // Never what the card said.
        if (_nfcTest.compareAndSet(waiting, waiting.copy(phase = NfcTestState.Phase.READ, card = card))) AppLog.info("NFC test: card read")
    }

    fun closeNfcTest() {
        nfcTimeout?.cancel()
        _nfcTest.value = null
    }

    private val _flashlight = MutableStateFlow(FlashlightState())

    /** The light of the flashlight test. Held here so that it stays on when the screen is rotated. */
    val flashlight: StateFlow<FlashlightState> = _flashlight.asStateFlow()

    fun switchFlashlight(on: Boolean) {
        val cameraId = (_deviceTest.value as? InfoAction.TestFlashlight)?.cameraId ?: return
        val problem = Flashlight(context, cameraId).switch(on)
        _flashlight.update { FlashlightState(on = if (problem == null) on else it.on, problem = problem) }
    }

    /** The tone of the speaker test, while that is open. Held here so that it plays on when the screen is rotated. */
    var speakerTest: SpeakerTest? = null
        private set

    /** Held here for the same reason. */
    var vibrationTest: VibrationTest? = null
        private set

    private val _keyLog = MutableStateFlow(KeyLog())
    private val _deviceTest = MutableStateFlow<InfoAction.DeviceTest?>(null)

    /** The test that is open. Held here so that it stays open when the screen is rotated. */
    val deviceTest: StateFlow<InfoAction.DeviceTest?> = _deviceTest.asStateFlow()

    /** The test to open once Android's permission dialog has been answered. */
    private var waitingTest: InfoAction.DeviceTest? = null

    /** Opens [test], unless it needs a permission first: then that is returned, and the test opens if it is granted. */
    fun openDeviceTest(test: InfoAction.DeviceTest): PermissionGroup? {
        val needs = test.needs
        if (needs != null && !PermissionReader.granted(context, needs)) {
            waitingTest = test
            return needs
        }
        show(test)
        return null
    }

    private fun show(test: InfoAction.DeviceTest) {
        _keyLog.value = KeyLog()
        speakerTest?.close()
        speakerTest = if (test == InfoAction.TestSpeaker) SpeakerTest(context) else null
        vibrationTest?.close()
        vibrationTest = if (test == InfoAction.TestVibration) VibrationTest(context, staticReadings.value?.input?.vibrator) else null
        AppLog.info("Test opened: ${test.kind}")
        _deviceTest.value = test
    }

    fun closeDeviceTest() {
        // However the test ends, tone and vibration stop, the volume goes back and the light goes off.
        speakerTest?.close()
        speakerTest = null
        vibrationTest?.close()
        vibrationTest = null
        if (_flashlight.value.on) switchFlashlight(false)
        _flashlight.value = FlashlightState()
        _deviceTest.value = null
        _keyLog.value = KeyLog()
    }

    /** What the key test has received. On screen only: never logged, since it may be typed text. */
    val keyLog: StateFlow<KeyLog> = _keyLog.asStateFlow()

    /**
     * True when the key test is open and has taken the key. Back is left alone, to close the test.
     *
     * A Paste key is only listed: scanners that copy the code send one afterwards (LANDI M20), and
     * the code itself has then already come in through [onTextCopied].
     */
    fun onKey(event: KeyEvent): Boolean {
        if (_deviceTest.value != InfoAction.TestKeys || event.keyCode == KeyEvent.KEYCODE_BACK) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val press = KeyPress(KeyLog.keyName(KeyEvent.keyCodeToString(event.keyCode)), event.device?.name ?: "unknown device")
            _keyLog.update { it.pressed(press, event.unicodeChar.takeIf { code -> code > 0 }?.toChar(), event.eventTime) }
        }
        return true
    }

    fun onTextReceived(text: String) = _keyLog.update { it.received(text, SystemClock.uptimeMillis()) }

    fun onTextCopied(text: String) = _keyLog.update { it.copied(text) }

    private val _printTest = MutableStateFlow<PrintTestState?>(null)

    /** The test print in progress or its outcome. Held here so that rotating the screen does not print again. */
    val printTest: StateFlow<PrintTestState?> = _printTest.asStateFlow()

    fun startPrintTest(test: InfoAction.TestPrint) {
        if (_printTest.value != null) return
        val started = PrintTestState(test.name, test.job, PrintTestState.Stage.CONNECTING)
        _printTest.value = started
        // Never the printer's name or address.
        val description = "Print test (${test.job.name.lowercase()}, ${if (test.target is PrinterTarget.Usb) "USB" else "Bluetooth"})"
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) {
                    when (test.job) {
                        PrintJob.IMAGE -> PrinterTest.imageBytes(context, testPrintLines() + "Raster, ${EscPos.DOTS} dots wide")
                        PrintJob.TEXT -> EscPos.textTest(testPrintLines() + "Text, ${EscPos.COLUMNS} characters wide")
                        PrintJob.DRAWER -> EscPos.drawer()
                    }
                }
                val noPaper = PrinterTest.send(context, test.target, bytes) { _printTest.value = started.copy(stage = PrintTestState.Stage.SENDING) }
                _printTest.value = started.copy(stage = PrintTestState.Stage.SENT, noPaper = noPaper)
                AppLog.info("$description: sent, ${bytes.size} bytes${if (noPaper) ", printer reports no paper" else ""}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val problem = (e as? PrintTestException)?.message ?: "Unexpected problem: ${e.javaClass.simpleName}"
                _printTest.value = started.copy(stage = PrintTestState.Stage.FAILED, problem = problem)
                AppLog.info("$description: $problem")
            }
        }
    }

    /** Has no effect while the print is still going out. */
    fun closePrintTest() {
        if (_printTest.value?.finished == true) _printTest.value = null
    }

    /** What every test print says under the logo. */
    fun testPrintLines(): List<String> =
        listOfNotNull("AndroidInfo test print", build.deviceName, SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))

    /** Antenna positions from the same reading the NFC card was built from. */
    fun antennaData(): NfcAntennaData? = staticReadings.value?.nfc?.antenna

    override fun onCleared() {
        closeDeviceTest()
        guarded { context.unregisterReceiver(switchReceiver) }
        displayManager.unregisterDisplayListener(displayListener)
        cameraManager.unregisterAvailabilityCallback(cameraCallback)
        audioManager.unregisterAudioDeviceCallback(audioCallback)
        inputManager.unregisterInputDeviceListener(inputListener)
        guarded { connectivityManager.unregisterNetworkCallback(networkCallback) }
    }

    companion object {
        private val LIVE_INTERVAL = 5.seconds
        private val RELOAD_DEBOUNCE = 500.milliseconds
        private val NFC_WAIT = 30.seconds
        private const val SAVE_FAILED = "The report could not be saved"
    }
}
