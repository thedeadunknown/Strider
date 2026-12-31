package com.strider.browser

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import com.strider.browser.ui.StriderApp
import com.strider.browser.viewmodel.StriderViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: StriderViewModel by lazy {
        ViewModelProvider(this)[StriderViewModel::class.java]
    }

    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cb = fileChooserCallback
            fileChooserCallback = null
            if (cb != null) {
                val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
                cb.onReceiveValue(uris)
            }
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.buildBackupJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.showNotice("Backup exported")
            }.onFailure {
                viewModel.showNotice("Export failed: ${it.localizedMessage}", isError = true)
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                val text = contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@registerForActivityResult
                viewModel.restoreFromBackupJson(text)
            }.onFailure {
                viewModel.showNotice("Import failed: ${it.localizedMessage}", isError = true)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(true)
        setContent {
            StriderApp(
                viewModel = viewModel,
                onRequestFileChooser = { callback, intent ->
                    fileChooserCallback?.onReceiveValue(null)
                    fileChooserCallback = callback
                    runCatching { fileChooserLauncher.launch(intent) }
                        .onFailure {
                            fileChooserCallback = null
                            callback.onReceiveValue(null)
                        }
                },
                onExportBackup = {
                    exportBackupLauncher.launch("webee-backup.json")
                },
                onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                },
            )
        }
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val data = intent.dataString
                if (!data.isNullOrBlank()) {
                    viewModel.newTab(url = data, select = true)
                }
            }
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!shared.isNullOrBlank()) {
                    viewModel.newTab(url = shared, select = true)
                }
            }
        }
    }

    override fun onPause() {
        viewModel.persistStats()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.onAppExit()
        }
        super.onDestroy()
    }
}
