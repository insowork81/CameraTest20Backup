package com.example.cameratest20

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.OutputStream

// This is the main entry point of your app.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CameraScreen()
        }
    }
}

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    // We will now store the captured image as a Bitmap.
    var capturedImageBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // This launcher uses TakePicturePreview. It doesn't need a URI and returns the image data directly as a Bitmap.
    // This is much more reliable across different Android devices.
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
        onResult = { bitmap ->
            if (bitmap != null) {
                capturedImageBitmap = bitmap
            } else {
                Toast.makeText(context, "Photo capture cancelled.", Toast.LENGTH_SHORT).show()
            }
        }
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                Toast.makeText(context, "Permission Granted! Launching camera...", Toast.LENGTH_SHORT).show()
                // The launch() call for TakePicturePreview takes no arguments.
                cameraLauncher.launch()
            } else {
                Toast.makeText(context, "Camera permission denied.", Toast.LENGTH_LONG).show()
            }
        }
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (capturedImageBitmap == null) {
            Button(onClick = {
                val permission = Manifest.permission.CAMERA
                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(context, "Launching camera...", Toast.LENGTH_SHORT).show()
                    // The launch() call for TakePicturePreview takes no arguments.
                    cameraLauncher.launch()
                } else {
                    Toast.makeText(context, "Requesting permission...", Toast.LENGTH_SHORT).show()
                    permissionLauncher.launch(permission)
                }
            }) {
                Text(text = "Take Photo")
            }
        } else {
            // --- UI to show AFTER an image is captured ---
            // We use the standard Image composable for a Bitmap.
            Image(
                bitmap = capturedImageBitmap!!.asImageBitmap(),
                contentDescription = "Captured Image",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Button(onClick = {
                    // Pass the Bitmap to the save function.
                    saveBitmapToGallery(context, capturedImageBitmap!!)
                }) {
                    Text(text = "Save to Gallery")
                }
                Button(onClick = {
                    capturedImageBitmap = null
                }) {
                    Text(text = "Retake")
                }
            }
        }
    }
}

// UPDATED SAVE FUNCTION: It now takes a Bitmap instead of a Uri.
private fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
    val contentResolver = context.contentResolver

    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    val contentValues = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.WIDTH, bitmap.width)
        put(MediaStore.Images.Media.HEIGHT, bitmap.height)
    }

    var imageUri: Uri? = null
    try {
        imageUri = contentResolver.insert(collection, contentValues)
            ?: throw Exception("Failed to create new MediaStore record.")

        contentResolver.openOutputStream(imageUri).use { outputStream ->
            if (outputStream == null) throw Exception("Failed to get output stream.")

            // --- THIS IS THE CORRECTED LINE ---
            // The third parameter 'outputStream' was missing.
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)) {
                throw Exception("Failed to save bitmap.")
            }
        }
        Toast.makeText(context, "Image saved to Gallery!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        imageUri?.let { contentResolver.delete(it, null, null) }
        Toast.makeText(context, "Error saving image: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
