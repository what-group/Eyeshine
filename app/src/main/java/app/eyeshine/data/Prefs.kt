package app.eyeshine.data

import android.content.Context
import androidx.core.content.edit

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

    var languageModelOn: Boolean
        get() = sp.getBoolean("llm_on", true)
        set(v) = sp.edit { putBoolean("llm_on", v) }
}
