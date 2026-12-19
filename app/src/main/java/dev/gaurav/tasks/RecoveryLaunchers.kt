package dev.gaurav.tasks

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.google.android.gms.auth.api.identity.Identity

@Composable
fun RecoveryLaunchers(s: Session) {
    val r = s.recovery
    val activity = androidx.activity.compose.LocalActivity.current as MainActivity
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val owner = it.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            val pending = r.command
            if (it.resultCode == Activity.RESULT_OK && !owner.isNullOrEmpty() && pending != null)
                r.authenticate(pending, owner)
            else r.error = "Account selection cancelled. Your tasks are still on this phone."
        }
    val consent =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            if (it.resultCode == Activity.RESULT_OK)
                r.run("Connecting to Google Drive") {
                    val result =
                        Identity.getAuthorizationClient(activity)
                            .getAuthorizationResultFromIntent(it.data)
                    r.authorized(result.accessToken)
                }
            else r.error = "Drive access wasn’t granted. You can still use Tasks offline."
        }
    val file =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) {
            r.write(it, false)
        }
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) {
            r.write(it, true)
        }
    val read =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { r.read(it) }
    DisposableEffect(r, picker, consent, file, export, read) {
        r.chooseAccount = {
            picker.launch(
                AccountManager.newChooseAccountIntent(
                    null,
                    null,
                    arrayOf("com.google"),
                    null,
                    null,
                    null,
                    null,
                )
            )
        }
        r.resolve = { consent.launch(it) }
        r.saveAs = { file.launch(it) }
        r.exportAs = { export.launch(it) }
        r.openFile = { read.launch(arrayOf("*/*")) }
        onDispose {
            r.chooseAccount = {}
            r.resolve = {}
            r.saveAs = {}
            r.exportAs = {}
            r.openFile = {}
        }
    }
}
