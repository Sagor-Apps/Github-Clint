package dev.sagor.gitx.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object IntentUtils {

    fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun Context.launchSafely(
        intent: Intent,
        fallbackMessage: String = "No app available to handle this action"
    ): Boolean {
        return runCatching {
            val activity = findActivity()
            if (activity != null) {
                activity.startActivity(intent)
            } else {
                startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        }.getOrElse {
            runCatching {
                Toast.makeText(applicationContext, fallbackMessage, Toast.LENGTH_SHORT).show()
            }
            false
        }
    }

    fun Context.openExternalUrl(
        rawUrl: String?,
        fallbackMessage: String = "Invalid or unsupported link"
    ): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) {
            runCatching {
                Toast.makeText(applicationContext, fallbackMessage, Toast.LENGTH_SHORT).show()
            }
            return false
        }
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (uri == null || (scheme != "https" && scheme != "http")) {
            runCatching {
                Toast.makeText(applicationContext, fallbackMessage, Toast.LENGTH_SHORT).show()
            }
            return false
        }
        return launchSafely(Intent(Intent.ACTION_VIEW, uri), "No browser found to open link")
    }

    fun Context.shareText(text: String, chooserTitle: String = "Share"): Boolean {
        if (text.isBlank()) return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, chooserTitle)
        return launchSafely(chooser, "No app available to share")
    }
}
