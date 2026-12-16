package net.matasar.keyboard.ime

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.core.net.toUri
import kotlinx.coroutines.*
import net.matasar.keyboard.R

class VoiceSetupActivity : ComponentActivity() {
    companion object {
        fun intent(context: Context, model: VoiceModel, needsFile: Boolean) =
            Intent(context, VoiceSetupActivity::class.java)
                .putExtra("model", model.name).putExtra("file", needsFile)
    }
    private val model by lazy { VoiceModel.valueOf(requireNotNull(intent.getStringExtra("model"))) }
    private var pending = false

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("pending", pending)
        super.onSaveInstanceState(outState)
    }

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pending = false
        if (granted) finish() else {
            AlertDialog.Builder(this).setMessage(R.string.voice_permission)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                }.setNegativeButton(android.R.string.cancel, null).setOnDismissListener { finish() }.show()
        }
    }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pending = false
        if (uri == null) finish() else lifecycleScope.launch {
            val progress = AlertDialog.Builder(this@VoiceSetupActivity).setMessage(R.string.voice_check)
                .setCancelable(false).show()
            val ok = try {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { ModelFiles(noBackupFilesDir).install(model, it) } == true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                progress.dismiss()
            }
            if (ok) {
                Toast.makeText(this@VoiceSetupActivity, R.string.voice_ready, Toast.LENGTH_SHORT).show()
                requestMic()
            } else {
                Toast.makeText(this@VoiceSetupActivity, R.string.voice_invalid, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Activity result launchers restore pending selections or permissions.
        pending = savedInstanceState?.getBoolean("pending") == true
        if (pending) return
        if (!intent.getBooleanExtra("file", false)) requestMic() else {
            AlertDialog.Builder(this).setTitle(model.label)
                .setMessage(getString(R.string.voice_import, model.variants.joinToString("\n") { it.filename }))
                .setNeutralButton(R.string.voice_download) { _, _ ->
                    openDownload(model.variants.first())
                    finish()
                }
                .setPositiveButton(R.string.voice_import_button) { _, _ -> pending = true; picker.launch(arrayOf("*/*")) }
                .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
                .setOnCancelListener { finish() }.show()
        }
    }

    private fun requestMic() {
        if (micGranted) finish() else {
            pending = true
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

}

internal fun Context.openDownload(asset: VoiceAsset) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, asset.url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    }.onFailure { Toast.makeText(this, R.string.voice_browser_error, Toast.LENGTH_LONG).show() }
}
