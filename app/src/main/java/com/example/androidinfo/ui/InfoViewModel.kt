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
import com.example.androidinfo.data.providers.BatteryInfoProvider
import com.example.androidinfo.data.providers.BiometricInfoProvider
import com.example.androidinfo.data.providers.CameraInfoProvider
import com.example.androidinfo.data.providers.ConnectivityInfoProvider
import com.example.androidinfo.data.providers.CpuInfoProvider
import com.example.androidinfo.data.providers.DeviceInfoProvider
import com.example.androidinfo.data.providers.DisplayInfoProvider
import com.example.androidinfo.data.providers.FeaturesInfoProvider
import com.example.androidinfo.data.providers.GpuInfoProvider
import com.example.androidinfo.data.providers.MemoryInfoProvider
import com.example.androidinfo.data.providers.NfcInfoProvider
import com.example.androidinfo.data.providers.OsInfoProvider
import com.example.androidinfo.data.providers.SensorInfoProvider
import com.example.androidinfo.data.providers.StorageInfoProvider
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

    /** Sections that only change on hardware or settings events; reloaded on [refresh]. */
    private val staticSections = MutableStateFlow<List<InfoSection>>(emptyList())
    private val reloadRequests = Channel<Unit>(Channel.CONFLATED)

    /** Sections with moving values, re-read every second while the UI is collecting. */
    private val liveSections: Flow<List<InfoSection>> = flow {
        while (true) {
            emit(loadLive())
            delay(LIVE_INTERVAL_MS)
        }
    }.flowOn(Dispatchers.IO)

    val sections: StateFlow<List<InfoSection>> =
        combine(staticSections, liveSections) { static, live ->
            (static + live).sortedBy { SECTION_ORDER.indexOf(it.id) }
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
                staticSections.value = loadStatic()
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

    fun antennaData(): NfcAntennaData? = NfcInfoProvider.antennaData(context)

    override fun onCleared() {
        displayManager.unregisterDisplayListener(displayListener)
        cameraManager.unregisterAvailabilityCallback(cameraCallback)
    }

    private fun loadLive(): List<InfoSection> = listOf(
        section("device", "Device") { DeviceInfoProvider.load(context) },
        section("cpu", "CPU") { CpuInfoProvider.load() },
        section("memory", "Memory") { MemoryInfoProvider.load(context) },
        section("storage", "Storage") { StorageInfoProvider.load(context) },
        section("battery", "Battery") { BatteryInfoProvider.load(context) },
    )

    private fun loadStatic(): List<InfoSection> = listOf(
        section("os", "Operating system") { OsInfoProvider.load() },
        section("displays", "Displays") { DisplayInfoProvider.load(context) },
        section("cameras", "Cameras") { CameraInfoProvider.load(context) },
        section("biometrics", "Biometrics") { BiometricInfoProvider.load(context) },
        section("nfc", "NFC") { NfcInfoProvider.load(context) },
        section("gpu", "GPU") { GpuInfoProvider.load(context) },
        section("sensors", "Sensors") { SensorInfoProvider.load(context) },
        section("connectivity", "Connectivity") { ConnectivityInfoProvider.load(context) },
        section("features", "System features") { FeaturesInfoProvider.load(context) },
    )

    /** A provider that fails outright still yields its section, with the reason, not a gap. */
    private inline fun section(id: String, title: String, load: () -> InfoSection): InfoSection = try {
        load()
    } catch (t: Throwable) {
        InfoSection(id, title, listOf(group { row("Error") { "$UNAVAILABLE: ${t.javaClass.simpleName}: ${t.message}" } }))
    }

    companion object {
        private const val LIVE_INTERVAL_MS = 1_000L
        private const val RELOAD_DEBOUNCE_MS = 500L

        val SECTION_ORDER = listOf(
            "device", "os", "cpu", "memory", "storage", "displays", "cameras", "biometrics",
            "nfc", "battery", "gpu", "sensors", "connectivity", "features",
        )
    }
}
