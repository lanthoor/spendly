package dev.lanthoor.spendly.testing

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import java.io.File

/**
 * Stands in for the phone around a screen. It notes which apps and system questions a screen would
 * open and answers them itself, so a test never leaves the app and never writes to its real files.
 */
class FakePhone(base: Context, private val files: File) : ContextWrapper(base), ActivityResultRegistryOwner {
    /** What someone answers when asked for a permission. */
    var isAllowed = false

    /** What someone picks in the file picker, or null for going back. */
    var pickedFile: Uri? = null
    var hasAppsForLinks = true
    val opened = mutableListOf<Intent>()
    val asked = mutableListOf<Any?>()

    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            asked += input
            when (contract) {
                is ActivityResultContracts.RequestPermission -> dispatchResult(requestCode, isAllowed)
                is ActivityResultContracts.RequestMultiplePermissions ->
                    dispatchResult(requestCode, (input as Array<*>).associateWith { isAllowed })
                else -> dispatchResult(requestCode, pickedFile)
            }
        }
    }

    override fun startActivity(intent: Intent) {
        opened += intent
        if (!hasAppsForLinks && intent.action != Settings.ACTION_SETTINGS) throw ActivityNotFoundException()
    }

    // SMS access is what someone has answered; the camera is never already allowed
    override fun checkPermission(permission: String, pid: Int, uid: Int): Int = when (permission) {
        Manifest.permission.CAMERA -> PackageManager.PERMISSION_DENIED
        Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS ->
            if (isAllowed) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
        else -> super.checkPermission(permission, pid, uid)
    }

    override fun getFilesDir(): File = files
    override fun getApplicationContext(): Context = this
}
