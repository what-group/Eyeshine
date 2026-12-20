package app.eyeshine

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.camera.core.CameraXConfig
import app.eyeshine.capability.DeviceCapabilities
import app.eyeshine.data.EyeshineDatabase
import app.eyeshine.data.Prefs
import app.eyeshine.data.SweepRepository
import app.eyeshine.explain.ExplainerService
import app.eyeshine.explain.Speaker
import app.eyeshine.radio.BleScanner
import app.eyeshine.radio.OuiDatabase
import app.eyeshine.radio.ScanBudget
import app.eyeshine.radio.WifiScanner
import app.eyeshine.radio.lan.LanDiscovery
import app.eyeshine.report.CrashLog
import app.eyeshine.report.PdfReport
import app.eyeshine.rules.RulesEngine
import app.eyeshine.sensors.Beeper
import app.eyeshine.sensors.Haptics
import app.eyeshine.update.AutoUpdate
import app.eyeshine.update.Updater
import app.eyeshine.vision.HiddenCameras
import app.eyeshine.vision.SpotDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import org.opencv.android.OpenCVLoader

class EyeshineApp : Application(), CameraXConfig.Provider {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.crashLog.install()
        container.autoUpdate.start()
    }

    override fun getCameraXConfig(): CameraXConfig = HiddenCameras.cameraConfig(this)
}

val Context.container: AppContainer get() = (applicationContext as EyeshineApp).container

/** Hand-wired dependencies; everything is lazy so start-up stays fast. */
class AppContainer(val app: Application) {
    val prefs = Prefs(app)
    val appearance = MutableStateFlow(prefs.appearance)
    val database: EyeshineDatabase by lazy { EyeshineDatabase.build(app) }
    val repository: SweepRepository by lazy { SweepRepository(database.sweeps()) }
    val oui: OuiDatabase by lazy { OuiDatabase.load(app.assets) }
    val rules: RulesEngine by lazy { RulesEngine(oui) }

    @Volatile private var caps: DeviceCapabilities? = null
    fun capabilities(): DeviceCapabilities = caps ?: DeviceCapabilities.probe(app).also { caps = it }

    /** Shared by every Wi-Fi scan in the app: Android counts scans per app, not per screen. */
    val scanBudget = ScanBudget(clock = { SystemClock.elapsedRealtime() })
    val wifiScanner: WifiScanner by lazy { WifiScanner(app, scanBudget) }
    val bleScanner: BleScanner by lazy { BleScanner(app) }
    val lanDiscovery: LanDiscovery by lazy { LanDiscovery(app) }

    val speaker: Speaker by lazy { Speaker(app).also { it.enabled = prefs.voiceOn } }

    /** Reading aloud, saved: Settings and the camera's mute button share it. */
    var voiceOn: Boolean
        get() = prefs.voiceOn
        set(on) {
            prefs.voiceOn = on
            speaker.enabled = on
            if (on) speaker.check()
        }
    val haptics: Haptics by lazy { Haptics(app).also { it.enabled = prefs.vibrationOn } }
    val beeper: Beeper by lazy { Beeper().also { it.enabled = prefs.soundOn } }
    val explainer: ExplainerService by lazy { ExplainerService(app, prefs, ::capabilities, scope) }
    val pdf: PdfReport get() = PdfReport(app)
    val crashLog = CrashLog(app)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val updater = Updater(app)
    val autoUpdate = AutoUpdate(app, prefs, updater, scope)

    /** OpenCV's native library ships inside the app; no separate OpenCV Manager is needed. */
    val openCvReady: Boolean by lazy { runCatching { OpenCVLoader.initLocal() }.getOrDefault(false) }

    /** The model that points out hiding spots in the lens check. Loaded once, off the main thread. */
    val spotDetector: SpotDetector? by lazy { SpotDetector.load(app) }
}
