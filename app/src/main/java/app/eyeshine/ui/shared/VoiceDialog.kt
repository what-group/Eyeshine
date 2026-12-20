package app.eyeshine.ui.shared

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import app.eyeshine.R
import app.eyeshine.explain.Speaker
import app.eyeshine.explain.VoiceProblem
import app.eyeshine.ui.components.Dialog

/** Shown when someone asks to hear something on a phone that can't say it yet. */
@Composable
fun VoiceDialog(speaker: Speaker) {
    val context = LocalContext.current
    val problem by speaker.problem.collectAsState()
    var last by remember { mutableStateOf(problem) }
    LaunchedEffect(problem) { if (problem != null) last = problem }
    val notSetUp = (problem ?: last) as? VoiceProblem.NotSetUp
    val close = { speaker.problem.value = null }
    Dialog(
        visible = problem != null,
        title = stringResource(if (notSetUp != null) R.string.voice_setup_title else R.string.voice_missing_title),
        body = stringResource(if (notSetUp != null) R.string.voice_setup_body else R.string.voice_missing_body),
        confirm = stringResource(if (notSetUp != null) R.string.voice_setup_open else R.string.voice_missing_get),
        onConfirm = {
            close()
            if (notSetUp != null) setUpVoice(context, notSetUp.voice) else findVoice(context)
        },
        dismiss = stringResource(R.string.voice_missing_later),
        onDismiss = close,
    )
}

private fun setUpVoice(context: Context, voice: String) {
    val setup = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(voice)
    try {
        context.startActivity(setup)
    } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(context.packageManager.getLaunchIntentForPackage(voice)) }
    }
}

/** Google's voice on phones with Play, and the open-source eSpeak, which speaks English and Hindi, on the rest. */
private fun findVoice(context: Context) {
    val play = Intent(Intent.ACTION_VIEW, "market://details?id=com.google.android.tts".toUri()).setPackage("com.android.vending")
    val web = Intent(Intent.ACTION_VIEW, "https://f-droid.org/packages/com.reecedunn.espeak/".toUri())
    try {
        context.startActivity(play)
    } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(web) }
    }
}
