package com.breyde.diana

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private var webView: WebView? = null
    private var uploadCallback: ValueCallback<Array<Uri>>? = null
    private var cameraOutputUri: Uri? = null
    private val fileRequestCode = 4107

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(this, "Permiso de cámara denegado. Puedes elegir una foto de la galería.", Toast.LENGTH_LONG).show()
            uploadCallback?.onReceiveValue(null)
            uploadCallback = null
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 14)
        window.statusBarColor = android.graphics.Color.rgb(16, 20, 26)

        val view = WebView(this)
        webView = view
        view.setBackgroundColor(android.graphics.Color.rgb(9, 11, 14))
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            databaseEnabled = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            mediaPlaybackRequiresUserGesture = true
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                return request.url.scheme != "file" && request.url.scheme != "data" && request.url.scheme != "content"
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                uploadCallback?.onReceiveValue(null)
                uploadCallback = filePathCallback
                return try {
                    if (fileChooserParams?.isCaptureEnabled == true) {
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            launchCameraCapture()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    } else {
                        launchGallery(fileChooserParams)
                    }
                    true
                } catch (_: Exception) {
                    uploadCallback?.onReceiveValue(null)
                    uploadCallback = null
                    false
                }
            }
        }
        setContentView(view)
        if (savedInstanceState == null) view.loadUrl("file:///android_asset/index.html")
        else view.restoreState(savedInstanceState)
    }

    private fun launchCameraCapture() {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "DIANA_PARTICIPANTE_${System.currentTimeMillis()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
            cameraOutputUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            val output = cameraOutputUri ?: throw IllegalStateException("No se pudo crear el archivo de foto")
            val camera = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, output)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                clipData = android.content.ClipData.newRawUri("foto participante", output)
            }
            if (camera.resolveActivity(packageManager) != null) {
                startActivityForResult(camera, fileRequestCode)
            } else {
                contentResolver.delete(output, null, null)
                cameraOutputUri = null
                Toast.makeText(this, "No se encontró una aplicación de cámara", Toast.LENGTH_LONG).show()
                uploadCallback?.onReceiveValue(null)
                uploadCallback = null
            }
        } catch (_: Exception) {
            cameraOutputUri?.let { contentResolver.delete(it, null, null) }
            cameraOutputUri = null
            uploadCallback?.onReceiveValue(null)
            uploadCallback = null
        }
    }

    @Suppress("DEPRECATION")
    private fun launchGallery(params: WebChromeClient.FileChooserParams?) {
        val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Selecciona la foto del participante"), fileRequestCode)
    }

    @Deprecated("Deprecated in Android, retained for WebView file chooser compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == fileRequestCode) {
            val result: Array<Uri>? = if (resultCode == RESULT_OK) {
                val picked = data?.data
                when {
                    picked != null -> arrayOf(picked)
                    cameraOutputUri != null -> arrayOf(cameraOutputUri!!)
                    else -> WebChromeClient.FileChooserParams.parseResult(resultCode, data)
                }
            } else {
                cameraOutputUri?.let { contentResolver.delete(it, null, null) }
                null
            }
            uploadCallback?.onReceiveValue(result)
            uploadCallback = null
            cameraOutputUri = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView?.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        val view = webView
        if (view?.canGoBack() == true) view.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        uploadCallback?.onReceiveValue(null)
        webView?.apply { stopLoading(); destroy() }
        webView = null
        super.onDestroy()
    }
}
