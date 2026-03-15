package com.eonsoft.speechbubble

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
class PreviewActivity : AppCompatActivity() {
    private lateinit var imageView: ImageView
    private lateinit var thoughtBubble: ImageView
    private lateinit var bubbleGroup: View
    private lateinit var container: View
    private var photoUri: Uri? = null

    private var scaleFactor = 1.0f
    private lateinit var scaleGestureDetector: ScaleGestureDetector

    private var dX = 0f
    private var dY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preview)

        imageView = findViewById(R.id.image_preview)
        thoughtBubble = findViewById(R.id.speech_bubble)
        bubbleGroup = findViewById(R.id.speech_bubble_group)
        container = findViewById(R.id.container)

        val uriString = intent.getStringExtra("photo_uri")
        if (uriString != null) {
            photoUri = Uri.parse(uriString)
            imageView.setImageURI(photoUri)
        }

        setupInteractions()

        findViewById<ImageButton>(R.id.btn_save).setOnClickListener {
            saveImage()
        }

        findViewById<ImageButton>(R.id.btn_share).setOnClickListener {
            shareImage()
        }

        findViewById<ImageButton>(R.id.btn_delete).setOnClickListener {
            deleteImage()
        }
    }

    private fun setupInteractions() {
        scaleGestureDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                scaleFactor *= detector.scaleFactor
                // Limit the scale factor
                scaleFactor = Math.max(0.5f, Math.min(scaleFactor, 5.0f))

                // Resizing the thought bubble group
                bubbleGroup.scaleX = scaleFactor
                bubbleGroup.scaleY = scaleFactor

                return true
            }
        })

        // Implement drag and scale on the thought_bubble ImageView
        thoughtBubble.setOnTouchListener { v, event ->
            // Pass the event to the scale detector
            scaleGestureDetector.onTouchEvent(event)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Calculate offset for dragging
                    // We move the entire group so the text follows the bubble
                    dX = bubbleGroup.x - event.rawX
                    dY = bubbleGroup.y - event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!scaleGestureDetector.isInProgress) {
                        bubbleGroup.animate()
                            .x(event.rawX + dX)
                            .y(event.rawY + dY)
                            .setDuration(0)
                            .start()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.performClick()
                }
            }
            true
        }
    }

    private fun saveImage() {
        // Clear focus to hide cursor/keyboard
        currentFocus?.clearFocus()

        val bitmap = viewToBitmap(container)
        val fileName = "ThoughtBubble_${System.currentTimeMillis()}.jpg"
        var outputStream: OutputStream? = null

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    outputStream = contentResolver.openOutputStream(uri)
                }
            } else {
                val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val image = File(imagesDir, fileName)
                outputStream = FileOutputStream(image)
            }

            outputStream?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it)
                Toast.makeText(this, "Image saved to Gallery", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Failed to save image", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareImage() {
        currentFocus?.clearFocus()
        val bitmap = viewToBitmap(container)
        try {
            val cachePath = File(cacheDir, "images")
            cachePath.mkdirs()
            val stream = FileOutputStream("$cachePath/image.png")
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.close()

            val newFile = File(cachePath, "image.png")
            val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", newFile)

            if (contentUri != null) {
                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    setDataAndType(contentUri, contentResolver.getType(contentUri))
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    type = "image/png"
                }
                startActivity(Intent.createChooser(shareIntent, "Share image via"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Failed to share image", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteImage() {
        photoUri?.let { uri ->
            try {
                contentResolver.delete(uri, null, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        finish()
    }

    private fun viewToBitmap(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return bitmap
    }
}