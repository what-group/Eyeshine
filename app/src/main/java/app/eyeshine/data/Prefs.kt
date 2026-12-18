package app.eyeshine.data

import android.content.Context
import androidx.core.content.edit
import app.eyeshine.ui.theme.Appearance

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("eyeshine", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit { putBoolean("onboarding_done", v) }

    var voiceOn: Boolean
        get() = sp.getBoolean("voice_on", true)
        set(v) = sp.edit { putBoolean("voice_on", v) }

    var vibrationOn: Boolean
        get() = sp.getBoolean("vibration_on", true)
        set(v) = sp.edit { putBoolean("vibration_on", v) }

    var soundOn: Boolean
        get() = sp.getBoolean("sound_on", true)
        set(v) = sp.edit { putBoolean("sound_on", v) }

    var appearance: Appearance
        get() = runCatching { Appearance.valueOf(sp.getString("appearance", null) ?: "") }.getOrDefault(Appearance.SYSTEM)
        set(v) = sp.edit { putString("appearance", v.name) }

    var autoUpdate: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(v) = sp.edit { putBoolean("auto_update", v) }

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) = sp.edit { putLong("last_update_check", v) }

    var languageModelOn: Boolean
        get() = sp.getBoolean("llm_on", true)
        set(v) = sp.edit { putBoolean("llm_on", v) }
}
