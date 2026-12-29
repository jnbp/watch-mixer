package io.github.jnbp.watchmixer.ui

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.LookCode
import io.github.jnbp.watchmixer.data.SavedLook

/** The look as a QR code for somebody beside you, or as a link. */
@Composable
fun ShareLook(look: SavedLook, onClose: () -> Unit) {
    val context = LocalContext.current
    val link = remember(look) { LookCode.write(look) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(look.title()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                QrCode(link, Modifier.fillMaxWidth().aspectRatio(1f))
                Text(stringResource(R.string.share_text))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
                context.startActivity(Intent.createChooser(send, null))
            }) { Text(stringResource(R.string.share_link)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(android.R.string.ok)) } },
    )
}

/** Dark on white in every theme, because some scanners know no other way. */
@Composable
private fun QrCode(text: String, modifier: Modifier) {
    val code = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }
    val name = stringResource(R.string.share_code)
    Canvas(modifier.background(Color.White, RoundedCornerShape(20.dp)).padding(18.dp).semantics { contentDescription = name }) {
        val step = size.minDimension / code.width
        for (y in 0 until code.height) for (x in 0 until code.width) {
            // A little wider than its place, so that no thin gaps show.
            if (code[x, y]) drawRect(Color(0xff0c1e3e), Offset(x * step, y * step), Size(step * 1.03f, step * 1.03f))
        }
    }
}

/** Opens the scanner of Google Play services. The app itself needs no access to the camera for that. */
fun scanLook(context: Context, onLook: (SavedLook?) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { code -> onLook(code.rawValue?.let(LookCode::read)) }
        .addOnFailureListener {
            Log.w("WatchMixer", "Scanner not available", it)
            onLook(null)
        }
}
