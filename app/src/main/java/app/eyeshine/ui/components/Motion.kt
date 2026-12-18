package app.eyeshine.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.eyeshine.R
import app.eyeshine.ui.theme.Tokens
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty

enum class Motion(val res: Int) {
    SPLASH(R.raw.lottie_splash),
    SCANNING(R.raw.lottie_scanning),
    DONE(R.raw.lottie_done),
    IDLE(R.raw.lottie_idle),
    ALERT(R.raw.lottie_alert),
    DOOR(R.raw.lottie_door),
}

@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
fun Lottie(motion: Motion, modifier: Modifier = Modifier, loop: Boolean = false, onEnd: () -> Unit = {}) {
    val c = Tokens.colors
    val still = rememberReducedMotion()
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(motion.res))
    val progress by animateLottieCompositionAsState(
        composition,
        iterations = if (loop) LottieConstants.IterateForever else 1,
        isPlaying = !still,
    )
    val end by rememberUpdatedState(onEnd)
    val finished = composition != null && !loop && (still || progress >= 1f)
    LaunchedEffect(finished) { if (finished) end() }
    val props = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.glow.toArgb(), "**", "glow"),
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, c.glow.toArgb(), "**", "glow"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.foreground.toArgb(), "**", "ink"),
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, c.foreground.toArgb(), "**", "ink"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.background.toArgb(), "**", "bg"),
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, c.background.toArgb(), "**", "bg"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.destructive.toArgb(), "**", "danger"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.media.toArgb(), "**", "media"),
        rememberLottieDynamicProperty(LottieProperty.COLOR, c.onMedia.toArgb(), "**", "light"),
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, c.destructive.toArgb(), "**", "danger"),
    )
    LottieAnimation(
        composition = composition,
        progress = { if (still) 1f else progress },
        modifier = modifier.clearAndSetSemantics { },
        dynamicProperties = props,
    )
}
