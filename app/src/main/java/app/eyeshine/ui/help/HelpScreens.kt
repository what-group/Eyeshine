package app.eyeshine.ui.help

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.components.Bullet
import app.eyeshine.ui.components.Gap
import app.eyeshine.ui.components.GhostButton
import app.eyeshine.ui.components.Headline
import app.eyeshine.ui.components.Label
import app.eyeshine.ui.components.Page
import app.eyeshine.ui.components.Panel
import app.eyeshine.ui.components.PrimaryButton
import app.eyeshine.ui.theme.Es
import app.eyeshine.ui.theme.EsType

/** "A camera is found: don't touch it. Take a photo and call 112, 181 or 1930." */
@Composable
fun FoundCameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun dial(number: String) = runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    }
    Page(onBack = onBack) {
        Headline(stringResource(R.string.found_title), big = true)
        Gap(14.dp)
        Panel(Modifier.fillMaxWidth(), highlight = true) {
            Text(stringResource(R.string.found_body), style = EsType.Title)
        }
        Gap(18.dp)
        Bullet(stringResource(R.string.found_dont_touch))
        Bullet(stringResource(R.string.found_photo))
        Gap(8.dp)
        GhostButton(stringResource(R.string.found_open_camera), {
            runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
        }, Modifier.fillMaxWidth())
        Gap(20.dp)
        PrimaryButton(stringResource(R.string.found_112), { dial("112") }, Modifier.fillMaxWidth())
        Gap(10.dp)
        PrimaryButton(stringResource(R.string.found_181), { dial("181") }, Modifier.fillMaxWidth())
        Gap(10.dp)
        PrimaryButton(stringResource(R.string.found_1930), { dial("1930") }, Modifier.fillMaxWidth())
        Gap(16.dp)
        Text(stringResource(R.string.found_online), style = EsType.Small)
        Gap(6.dp)
        Text(stringResource(R.string.found_leave), style = EsType.Body)
    }
}

/** What Eyeshine can and can't find, straight from the limits slide. */
@Composable
fun LimitsScreen(onBack: () -> Unit) {
    Page(onBack = onBack) {
        Headline(stringResource(R.string.home_limits))
        Gap(16.dp)
        Panel(Modifier.fillMaxWidth(), highlight = true) {
            Label(stringResource(R.string.limits_can_find), color = Es.Yellow)
            Gap(8.dp)
            Bullet(stringResource(R.string.limits_can_find_1))
            Bullet(stringResource(R.string.limits_can_find_2))
            Bullet(stringResource(R.string.limits_can_find_3))
            Bullet(stringResource(R.string.limits_can_find_4))
            Bullet(stringResource(R.string.limits_can_find_5))
        }
        Gap(12.dp)
        Panel(Modifier.fillMaxWidth()) {
            Label(stringResource(R.string.limits_cant_find))
            Gap(8.dp)
            Bullet(stringResource(R.string.limits_cant_find_1))
            Bullet(stringResource(R.string.limits_cant_find_2))
            Bullet(stringResource(R.string.limits_cant_find_3))
        }
        Gap(16.dp)
        Text(stringResource(R.string.before_body), style = EsType.Title)
    }
}
