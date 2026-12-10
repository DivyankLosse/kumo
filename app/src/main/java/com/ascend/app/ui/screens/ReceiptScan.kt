package com.ascend.app.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ascend.app.domain.parse.ReceiptGuess
import com.ascend.app.domain.parse.ReceiptTextParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

/**
 * On-device receipt OCR: ML Kit's bundled Latin text model reads the photo locally (no network),
 * then [ReceiptTextParser] picks total, date and merchant. The user always confirms in the sheet.
 */
object ReceiptOcr {
    fun recognize(context: Context, uri: Uri, onResult: (ReceiptGuess?) -> Unit) {
        val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrElse { onResult(null); return }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { b -> b.lines }.sortedBy { it.boundingBox?.top ?: 0 }.map { it.text }
                onResult(ReceiptTextParser.parse(lines))
            }
            .addOnFailureListener { onResult(null) }
            .addOnCompleteListener { recognizer.close() }
    }

    fun newPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt-${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}

@Composable
fun ReceiptScanButton(modifier: Modifier = Modifier, onGuess: (ReceiptGuess) -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val handle: (Uri) -> Unit = { uri ->
        busy = true
        ReceiptOcr.recognize(context, uri) { guess ->
            busy = false
            if (guess == null) failed = true else onGuess(guess)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) pendingUri?.let(handle) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(handle) }

    androidx.compose.foundation.layout.Box {
        OutlinedIconButton(onClick = { menu = true }, enabled = !busy, modifier = modifier.size(56.dp), shape = CircleShape) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Icon(Icons.Rounded.DocumentScanner, "Scan receipt")
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text("Take photo of receipt") }, {
                menu = false
                pendingUri = ReceiptOcr.newPhotoUri(context).also { uri -> if (runCatching { camera.launch(uri) }.isFailure) failed = true }
            }, leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) })
            DropdownMenuItem({ Text("Choose from gallery") }, {
                menu = false
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null) })
        }
    }
    if (failed) AlertDialog(
        onDismissRequest = { failed = false },
        title = { Text("Couldn't read that receipt") },
        text = { Text("Try a sharper photo with the total in view, or add the expense by hand.") },
        confirmButton = { TextButton(onClick = { failed = false }) { Text("OK") } },
    )
}
