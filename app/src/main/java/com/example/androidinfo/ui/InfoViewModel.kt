package com.example.androidinfo.ui

import android.app.Application
import android.content.Context
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidinfo.data.InfoSection
import com.example.androidinfo.data.UNAVAILABLE
import com.example.androidinfo.data.group
import com.example.androidinfo.data.guarded
import com.example.androidinfo.data.providers.BasicsInfoProvider
import com.example.androidinfo.data.providers.BatteryInfoProvider
import com.example.androidinfo.data.providers.BatterySnapshot
import com.example.androidinfo.data.providers.BiometricInfoProvider
import com.example.androidinfo.data.providers.BuildInfo
import com.example.androidinfo.data.providers.CameraInfoProvider
import com.example.androidinfo.data.providers.ConnectivityInfoProvider
import com.example.androidinfo.data.providers.CpuInfoProvider
import com.example.androidinfo.data.providers.CpuSnapshot
import com.example.androidinfo.data.providers.DeviceInfoProvider
import com.example.androidinfo.data.providers.DisplayInfoProvider
import com.example.androidinfo.data.providers.DisplaySnapshot
import com.example.androidinfo.data.providers.FeaturesInfoProvider
import com.example.androidinfo.data.providers.GpuInfoProvider
import com.example.androidinfo.data.providers.MemoryInfoProvider
import com.example.androidinfo.data.providers.MemorySnapshot
import com.example.androidinfo.data.providers.NfcInfoProvider
import com.example.androidinfo.data.providers.NfcSnapshot
import com.example.androidinfo.data.providers.OsInfoProvider
import com.example.androidinfo.data.providers.SensorInfoProvider
import com.example.androidinfo.data.providers.StorageInfoProvider
import com.example.androidinfo.data.providers.StorageSnapshot
import com.example.androidinfo.nfc.NfcAntennaData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InfoViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context get() = getApplication()

    /** Fixed device and OS facts, read once and shared by every card that shows them. */
    private val build = BuildInfo.read()

    /** Cards that only change on hardware or settings events; reloaded on [refresh]. */
    private val staticData = MutableStateFlow<StaticData?>(null)
    private val reloadRequests = Channel<Unit>(Channel.CONFLATED)

    /** Readings with moving values, taken every second while the UI is collecting. */
    private val liveData: Flow<LiveData> = flow {
        while (true) {
            emit(loadLive())
            delay(LIVE_INTERVAL_MS)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Basics is assembled here from the readings behind the detail cards, so each value is
     * queried once however many cards show it.
     */
    val sections: StateFlow<List<InfoSection>> =
        combine(staticData, liveData) { static, live ->
            if (static == null) return@combine emptyList()
            val basics = BasicsInfoProvider.section(
                build, live.cpu, live.memory, live.storage, live.battery, static.displays, static.nfc,
            )
            (static.sections + live.sections + basics).sortedBy { SECTION_ORDER.indexOf(it.id) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (request in reloadRequests) {
                staticData.value = loadStatic()
                delay(RELOAD_DEBOUNCE_MS) // Display events arrive in bursts (e.g. on rotation).
            }
        }
        refresh()
        displayManager.registerDisplayListener(displayListener, mainHandler)
        cameraManager.registerAvailabilityCallback(cameraCallback, mainHandler)
    }

    /** Re-reads the static sections. Called on resume, since settings may have changed. */
    fun refresh() {
        reloadRequests.trySend(Unit)
    }

    /** Antenna positions from the same reading the NFC card was built from. */
    fun antennaData(): NfcAntennaData? = staticData.value?.nfc?.antenna

    override fun onCleared() {
        displayManager.unregisterDisplayListener(displayListener)
        cameraManager.unregisterAvailabilityCallback(cameraCallback)
    }

    private fun loadLive(): LiveData {
        val (cpu, cpuSection) = reading("cpu", "CPU", { CpuInfoProvider.read(build) }, CpuInfoProvider::section)
        val (memory, memorySection) =
            reading("memory", "Memory", { MemoryInfoProvider.read(context) }, MemoryInfoProvider::section)
        val (storage, storageSection) =
            reading("storage", "Storage", { StorageInfoProvider.read(context) }, StorageInfoProvider::section)
        val (battery, batterySection) =
            reading("battery", "Battery", { BatteryInfoProvider.read(context) }, BatteryInfoProvider::section)
        return LiveData(
            cpu, memory, storage, battery,
            listOf(
                section("device", "Device") { DeviceInfoProvider.load(context, build) },
                cpuSection, memorySection, storageSection, batterySection,
            ),
        )
    }

    private fun loadStatic(): StaticData {
        val (displays, displaySection) =
            reading("displays", "Displays", { DisplayInfoProvider.read(context) }, DisplayInfoProvider::section)
        val (nfc, nfcSection) = reading("nfc", "NFC", { NfcInfoProvider.read(context) }, NfcInfoProvider::section)
        return StaticData(
            displays, nfc,
            listOf(
                section("os", "Operating system") { OsInfoProvider.load(build) },
                displaySection,
                section("cameras", "Cameras") { CameraInfoProvider.load(context) },
                section("biometrics", "Biometrics") { BiometricInfoProvider.load(context) },
                nfcSection,
                section("gpu", "GPU") { GpuInfoProvider.load(context) },
                section("sensors", "Sensors") { SensorInfoProvider.load(context) },
                section("connectivity", "Connectivity") { ConnectivityInfoProvider.load(context) },
                section("features", "System features") { FeaturesInfoProvider.load(context) },
            ),
        )
    }

    /**
     * Takes one reading and builds its card from it. The reading is returned as well so that
     * Basics can reuse it; when it fails the card carries the reason and the reading is null.
     */
    private inline fun <T : Any> reading(
        id: String,
        title: String,
        read: () -> T,
        build: (T) -> InfoSection,
    ): Pair<T?, InfoSection> = try {
        val value = read()
        value to build(value)
    } catch (t: Throwable) {
        null to errorSection(id, title, t)
    }

    /** A provider that fails outright still yields its section, with the reason, not a gap. */
    private inline fun section(id: String, title: String, load: () -> InfoSection): InfoSection = try {
        load()
    } catch (t: Throwable) {
        errorSection(id, title, t)
    }

    private fun errorSection(id: String, title: String, t: Throwable): InfoSection =
        InfoSection(id, title, listOf(group { row("Error") { "$UNAVAILABLE: ${t.javaClass.simpleName}: ${t.message}" } }))

    private class LiveData(
        val cpu: CpuSnapshot?,
        val memory: MemorySnapshot?,
        val storage: StorageSnapshot?,
        val battery: BatterySnapshot?,
        val sections: List<InfoSection>,
    )

    private class StaticData(
        val displays: List<DisplaySnapshot>?,
        val nfc: NfcSnapshot?,
        val sections: List<InfoSection>,
    )

    companion object {
        private const val LIVE_INTERVAL_MS = 1_000L
        private const val RELOAD_DEBOUNCE_MS = 500L

        val SECTION_ORDER = listOf(
            "basics", "device", "os", "cpu", "memory", "storage", "displays", "cameras",
            "biometrics", "nfc", "battery", "gpu", "sensors", "connectivity", "features",
        )
    }
}
