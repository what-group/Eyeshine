package app.eyeshine.explain

import android.content.Context
import app.eyeshine.R
import app.eyeshine.model.CheckState
import app.eyeshine.model.CheckStatus
import app.eyeshine.model.Finding
import app.eyeshine.model.FindingKind
import app.eyeshine.model.FindingLevel
import app.eyeshine.model.MagneticComparison
import app.eyeshine.model.MagneticLevel
import app.eyeshine.model.MagneticVerdict
import app.eyeshine.model.ParamKeys
import app.eyeshine.model.Reason
import app.eyeshine.model.SkipReason
import app.eyeshine.vision.Directions
import kotlin.math.abs
import kotlin.math.roundToInt

/** Renders findings and check statuses as text in the user's language. */
object FindingText {

    fun title(c: Context, f: Finding): String = when (f.kind) {
        FindingKind.WIFI_HOTSPOT -> when {
            Reason.CAMERA_NAME in f.reasons -> c.getString(R.string.f_title_wifi_camera, f.subject)
            Reason.CAMERA_VENDOR in f.reasons -> c.getString(R.string.f_title_wifi_vendor, f.subject)
            else -> c.getString(R.string.f_title_wifi_setup, f.subject)
        }
        FindingKind.BLE_DEVICE -> c.getString(R.string.f_title_ble, f.subject)
        FindingKind.LAN_DEVICE -> c.getString(R.string.f_title_lan, f.subject)
        FindingKind.IR_POINT -> c.getString(R.string.f_title_ir)
        FindingKind.LENS_GLINT -> f.params[ParamKeys.OBJECT]?.let { c.getString(R.string.f_title_lens_at, it) }
            ?: c.getString(R.string.f_title_lens)
        FindingKind.UNPLUG_VANISHED -> c.getString(R.string.f_title_unplug, f.subject)
        FindingKind.UNPLUG_NOTHING -> c.getString(R.string.f_title_unplug_nothing, f.subject)
        FindingKind.UNPLUG_MAGNETIC -> c.getString(R.string.f_title_unplug_magnetic, f.subject)
        FindingKind.MAGNETIC_OBJECT -> c.getString(R.string.f_title_magnetic, f.subject)
        FindingKind.TRACKER -> c.getString(
            if (Reason.TRACKER_SEPARATED in f.reasons) R.string.f_title_tracker_away else R.string.f_title_tracker,
            f.subject,
        )
        FindingKind.MICROPHONE -> c.getString(R.string.f_title_mic, f.subject)
        FindingKind.ULTRASOUND -> c.getString(R.string.f_title_ultrasound, f.subject)
    }

    fun reasons(c: Context, f: Finding): List<String> {
        val p = f.params
        val lines = f.reasons.map { r ->
            when (r) {
                Reason.CAMERA_NAME -> c.getString(R.string.r_camera_name, p[ParamKeys.FAMILY] ?: "")
                Reason.SETUP_MODE_NAME -> c.getString(R.string.r_setup_mode)
                Reason.CAMERA_VENDOR -> c.getString(R.string.r_camera_vendor, p[ParamKeys.VENDOR] ?: "")
                Reason.MAKER_VENDOR -> c.getString(R.string.r_maker_vendor, p[ParamKeys.VENDOR] ?: "")
                Reason.CAMERA_BT_COMPANY -> c.getString(R.string.r_camera_bt_company, p[ParamKeys.VENDOR] ?: "")
                Reason.STRONG_SIGNAL -> c.getString(R.string.r_strong, p[ParamKeys.RSSI] ?: "")
                Reason.WEAK_SIGNAL -> c.getString(R.string.r_weak, p[ParamKeys.RSSI] ?: "")
                Reason.ONVIF_REPLY -> c.getString(R.string.r_onvif)
                Reason.VIDEO_SERVICE -> c.getString(R.string.r_video_service, p[ParamKeys.SERVICE] ?: "")
                Reason.HOMEKIT_CAMERA -> c.getString(R.string.r_homekit)
                Reason.CAMERA_SSDP -> c.getString(R.string.r_ssdp)
                Reason.IR_STEADY_POINT -> c.getString(R.string.r_ir, p[ParamKeys.SECONDS] ?: "")
                Reason.LENS_TORCH_ONLY -> c.getString(R.string.r_lens)
                Reason.VANISHED_AFTER_UNPLUG -> c.getString(R.string.r_vanished, p[ParamKeys.DEVICES] ?: "")
                Reason.NOTHING_VANISHED -> c.getString(R.string.r_nothing_vanished)
                Reason.CLOSE_LOOK -> c.getString(R.string.r_close_look, p[ParamKeys.OBJECT] ?: "")
                Reason.MAGNETIC_STRONG -> c.getString(R.string.r_magnetic_strong)
                Reason.MAGNETIC_CHANGED -> c.getString(R.string.r_magnetic_changed)
                Reason.MAGNETIC_SAME -> c.getString(R.string.r_magnetic_same)
                Reason.MAGNETIC_IDLE -> c.getString(R.string.r_magnetic_idle)
                Reason.MODULE_CHIP -> c.getString(R.string.r_module_chip, p[ParamKeys.VENDOR] ?: "")
                Reason.HIDDEN_NAME -> c.getString(R.string.r_hidden_name)
                Reason.RTSP_STREAM -> c.getString(R.string.r_rtsp)
                Reason.CAMERA_WEB_PAGE -> c.getString(R.string.r_web_page, p[ParamKeys.TITLE] ?: "")
                Reason.TRACKER_TAG -> c.getString(R.string.r_tracker, p[ParamKeys.FAMILY] ?: "")
                Reason.TRACKER_SEPARATED -> c.getString(R.string.r_tracker_away)
                Reason.TRACKER_NEAR_OWNER -> c.getString(R.string.r_tracker_owner)
                Reason.MIC_NAME -> c.getString(R.string.r_mic_name, p[ParamKeys.FAMILY] ?: "")
                Reason.MIC_SERVICE -> c.getString(R.string.r_mic_service, p[ParamKeys.SERVICE] ?: "")
                Reason.ULTRASONIC_TONE -> c.getString(R.string.r_ultrasound, p[ParamKeys.KHZ] ?: "", p[ParamKeys.SECONDS] ?: "")
            }
        }
        val extra = listOfNotNull(
            direction(c, f),
            p[ParamKeys.IP],
            p[ParamKeys.MODEL],
            p[ParamKeys.ADDRESS]?.takeIf { f.kind in addressKinds },
        )
        return lines + extra
    }

    private val addressKinds = setOf(FindingKind.WIFI_HOTSPOT, FindingKind.BLE_DEVICE, FindingKind.TRACKER, FindingKind.MICROPHONE)

    fun direction(c: Context, f: Finding): String? {
        val az = f.azimuth ?: return null
        val el = f.elevation ?: 0f
        val tilt = when {
            el >= 8f -> c.getString(R.string.f_direction_up, el.roundToInt())
            el <= -8f -> c.getString(R.string.f_direction_down, abs(el.roundToInt()))
            else -> c.getString(R.string.f_direction_level)
        }
        return c.getString(R.string.f_direction, Directions.compassPoint(az), tilt)
    }

    /** The fixed sentence for a finding: used on every phone, and as the model's fallback. */
    fun fixedExplanation(c: Context, f: Finding): String = c.getString(
        when (f.kind) {
            FindingKind.WIFI_HOTSPOT -> if (f.level == FindingLevel.LOOK_CLOSER) R.string.ex_wifi_flag else R.string.ex_wifi_note
            FindingKind.BLE_DEVICE -> if (f.level == FindingLevel.LOOK_CLOSER) R.string.ex_ble_flag else R.string.ex_ble_note
            FindingKind.LAN_DEVICE -> R.string.ex_lan
            FindingKind.IR_POINT -> R.string.ex_ir
            FindingKind.LENS_GLINT -> R.string.ex_lens
            FindingKind.UNPLUG_VANISHED -> R.string.ex_unplug_flag
            FindingKind.UNPLUG_NOTHING -> R.string.ex_unplug_nothing
            FindingKind.UNPLUG_MAGNETIC -> R.string.ex_unplug_magnetic
            FindingKind.MAGNETIC_OBJECT -> R.string.ex_magnetic
            FindingKind.TRACKER -> if (f.level == FindingLevel.LOOK_CLOSER) R.string.ex_tracker_flag else R.string.ex_tracker_note
            FindingKind.MICROPHONE -> if (f.level == FindingLevel.LOOK_CLOSER) R.string.ex_mic_flag else R.string.ex_mic_note
            FindingKind.ULTRASOUND -> R.string.ex_ultrasound
        },
    )

    /** One line for the magnetic part of an unplug test, for the step and the PDF. */
    fun magnetic(c: Context, m: MagneticComparison): String = when (m.verdict) {
        MagneticVerdict.CHANGED -> c.getString(R.string.umag_changed)
        MagneticVerdict.SAME -> c.getString(R.string.umag_same)
        MagneticVerdict.MOVED -> c.getString(R.string.umag_moved)
    }

    fun magneticLevel(c: Context, level: MagneticLevel): String = c.getString(
        when (level) {
            MagneticLevel.LITTLE -> R.string.mag_level_little
            MagneticLevel.SOME -> R.string.mag_level_some
            MagneticLevel.STRONG -> R.string.mag_level_strong
        },
    )

    fun status(c: Context, s: CheckStatus): String {
        val state = c.getString(
            when (s.state) {
                CheckState.DONE -> R.string.status_done
                CheckState.PARTIAL -> R.string.status_partial
                CheckState.SKIPPED -> R.string.status_skipped
                CheckState.NOT_RUN -> R.string.status_not_run
                CheckState.NOT_STARTED -> R.string.status_not_started
            },
        )
        val reason = s.reason?.let { reason(c, it) } ?: return state
        return "$state: $reason"
    }

    fun reason(c: Context, r: SkipReason): String = c.getString(
        when (r) {
            SkipReason.PERMISSION_REFUSED -> R.string.reason_permission
            SkipReason.APPROXIMATE_LOCATION -> R.string.reason_approximate
            SkipReason.LOCATION_OFF -> R.string.reason_location_off
            SkipReason.BLUETOOTH_OFF -> R.string.reason_bluetooth_off
            SkipReason.WIFI_OFF -> R.string.reason_wifi_off
            SkipReason.NO_HARDWARE -> R.string.reason_no_hardware
            SkipReason.NOT_ON_WIFI -> R.string.reason_not_on_wifi
            SkipReason.ROOM_NOT_DARK -> R.string.reason_not_dark
            SkipReason.SCAN_LIMIT -> R.string.reason_scan_limit
            SkipReason.USER_SKIPPED -> R.string.reason_user_skipped
            SkipReason.ERROR -> R.string.reason_error
        },
    )
}
