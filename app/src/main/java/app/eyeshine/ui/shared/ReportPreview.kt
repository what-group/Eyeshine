package app.eyeshine.ui.shared

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.eyeshine.R
import app.eyeshine.ui.Page
import app.eyeshine.ui.components.Button
import app.eyeshine.ui.components.Icon
import app.eyeshine.ui.components.IconButton
import app.eyeshine.ui.components.Progress
import app.eyeshine.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ReportPreview(path: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val file = File(path)
    val pages by produceState<List<ImageBitmap>?>(null, path) { value = withContext(Dispatchers.IO) { render(file) } }
    val share = { sharePdf(context, file) }
    Page(stringResource(R.string.preview_title), onBack = onBack, actions = {
        IconButton(Icon.SHARE, stringResource(R.string.report_share), share)
    }) {
        val list = pages
        if (list == null) Progress(null)
        list?.forEach { page ->
            Image(
                page,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Tokens.radius.lg))
                    .border(1.dp, Tokens.colors.border, RoundedCornerShape(Tokens.radius.lg))
                    .background(Tokens.colors.onMedia),
            )
        }
        Button(stringResource(R.string.report_share), share, Modifier.fillMaxWidth(), big = true, icon = Icon.SHARE)
    }
}

private const val PAPER = -1

private fun render(file: File): List<ImageBitmap> = runCatching {
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { pdf ->
            List(pdf.pageCount) { i ->
                pdf.openPage(i).use { page ->
                    val width = 1080
                    val bitmap = Bitmap.createBitmap(width, width * page.height / page.width, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(PAPER)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap.asImageBitmap()
                }
            }
        }
    }
}.getOrDefault(emptyList())
