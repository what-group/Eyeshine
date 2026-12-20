package app.eyeshine.data

import android.content.Context
import androidx.core.content.edit
import app.eyeshine.BuildConfig
import app.eyeshine.ui.theme.Appearance

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("eyeshine", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit { putBoolean("onboarding_done", v) }

    /** The version of the terms this person agreed to. 0 means none. */
    var termsAgreed: Int
        get() = sp.getInt("terms_agreed", 0)
        set(v) = sp.edit { putInt("terms_agreed", v) }

    val agreedToTerms: Boolean get() = termsAgreed >= TERMS_VERSION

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

    var nanoOn: Boolean
        get() = sp.getBoolean("nano_on", false)
        set(v) = sp.edit { putBoolean("nano_on", v) }

    /**
     * The backend ("GPU" or "CPU") the language model is loading on right now. Written to
     * disk before loading starts, so if the native engine takes the whole app down, the
     * next start knows which backend did it. A crash in native code skips Java's handlers.
     */
    var llmLoading: String?
        get() = sp.getString("llm_loading", null)
        set(v) = sp.edit(commit = true) { if (v == null) remove("llm_loading") else putString("llm_loading", v) }

    /** Backends that crashed the app while loading the model, in this version of the app. */
    var llmCrashed: Set<String>
        get() = if (sp.getInt("llm_crashed_version", 0) == BuildConfig.VERSION_CODE) {
            sp.getStringSet("llm_crashed", null).orEmpty()
        } else {
            emptySet()
        }
        set(v) = sp.edit(commit = true) {
            putStringSet("llm_crashed", v)
            putInt("llm_crashed_version", BuildConfig.VERSION_CODE)
        }

    companion object {
        /** Raise this when the terms change in a way people need to agree to again. */
        const val TERMS_VERSION = 2
    }
}
