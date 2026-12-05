package com.frame.app.ui.support

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frame.app.R
import com.frame.app.ui.theme.SiyotBrown
import com.frame.app.ui.theme.SiyotCaramel
import com.frame.app.ui.theme.SiyotCream
import com.frame.app.ui.theme.SiyotEspresso
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPO_URL = "https://github.com/zipperson/gFPhotoApp"

/**
 * GitHub build: tips by bank transfer. Shows the QR code (from
 * `src/github/res/drawable-nodpi/donate_qr.jpg`) on a white card so banking
 * apps can scan it, and offers to save it to the gallery, since you can't scan
 * your own screen: most banking and e-wallet apps can read a QR from a photo.
 */
@Composable
fun TipSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }

    Text(
        text = "Send a tip by bank transfer",
        style = MaterialTheme.typography.titleMedium,
        color = SiyotEspresso,
        textAlign = TextAlign.Center,
    )

    val shape = RoundedCornerShape(Spacing.md)
    Image(
        painter = painterResource(R.drawable.donate_qr),
        contentDescription = "QR code for sending a tip to Siyot by bank transfer",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 320.dp)
            .border(BorderStroke(1.dp, SiyotCaramel.copy(alpha = 0.4f)), shape)
            .background(Color.White, shape)
            // The white margin is the QR "quiet zone" scanners need.
            .padding(Spacing.md),
    )

    Text(
        text = "Scan it with your banking or e-wallet app from another phone, " +
            "or save it and upload it in your app.",
        style = MaterialTheme.typography.bodyMedium,
        color = SiyotEspresso.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
    )

    Button(
        onClick = {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { saveQrToGallery(context) }
                message = if (saved) {
                    "Saved to your gallery (Pictures). Thank you."
                } else {
                    "Couldn't save it. Take a screenshot instead."
                }
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = SiyotBrown, contentColor = SiyotCream),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Sizes.touchTarget),
    ) {
        Icon(Icons.Outlined.Download, contentDescription = null)
        Text(
            text = "Save QR to gallery",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }

    message?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = SiyotEspresso,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        LaunchedEffect(it) {
            delay(5_000)
            message = null
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedButton(
            onClick = { openUrl(context, REPO_URL) },
            border = BorderStroke(1.dp, SiyotBrown),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Sizes.touchTarget),
        ) {
            Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = SiyotBrown)
            Text(
                text = "Star Siyot on GitHub",
                color = SiyotBrown,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }
    }

    Text(
        text = "Tips don't unlock anything. Everything in Siyot stays free.",
        style = MaterialTheme.typography.bodySmall,
        color = SiyotEspresso.copy(alpha = 0.6f),
        textAlign = TextAlign.Center,
    )
}

/** Writes the QR image to Pictures as a PNG. Blocking: call off the main thread. */
private fun saveQrToGallery(context: Context): Boolean = runCatching {
    val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.donate_qr) ?: return false
    val resolver = context.contentResolver
    val name = "Siyot-tip-QR.png"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        } else {
            // Android 8-9: needs the storage permission Siyot already uses for photos.
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            dir.mkdirs()
            @Suppress("DEPRECATION")
            put(MediaStore.Images.Media.DATA, java.io.File(dir, name).absolutePath)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    try {
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            ?: error("no output stream")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    } finally {
        bitmap.recycle()
    }
    true
}.getOrDefault(false)

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
