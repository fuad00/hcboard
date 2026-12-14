package net.matasar.keyboard.ime

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.core.net.toUri
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.*
import net.matasar.keyboard.R

private const val SIZE = 255076352L
private const val HASH = "058bf20a7e3ad2184b25178aa4ec00fcaf6f7622d4563641521d0e98f6b7448b"

class VoiceSetupActivity : ComponentActivity() {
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
                withContext(Dispatchers.IO) { importModel(uri) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                progress.dismiss()
            }
            if (ok) requestMic() else {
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
        if (voiceModel.isFile) requestMic() else {
            AlertDialog.Builder(this).setTitle(R.string.voice_local).setMessage(R.string.voice_import)
                .setPositiveButton(android.R.string.ok) { _, _ -> pending = true; picker.launch(arrayOf("*/*")) }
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

    private suspend fun importModel(uri: Uri): Boolean {
        val temporary = File.createTempFile("voice", ".tmp", noBackupFilesDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(65536)
            var total = 0L
            contentResolver.openInputStream(uri)!!.use { input ->
                temporary.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > SIZE) return false
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                    }
                }
            }
            return total == SIZE && digest.digest().joinToString("") { "%02x".format(it) } == HASH &&
                temporary.renameTo(voiceModel)
        } finally {
            temporary.delete()
        }
    }
}
