package io.github.mrionator.trophytracker.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Headers that let a Google API key restricted to "Android apps" accept calls from this app.
 * Google matches the package name plus the SHA-1 of the signing certificate.
 */
object AppSignature {
    @Volatile private var cached: Map<String, String>? = null

    fun youTubeHeaders(context: Context): Map<String, String> = cached ?: compute(context).also { cached = it }

    private fun compute(context: Context): Map<String, String> {
        val sha1 = runCatching { signingCertSha1(context) }.getOrNull() ?: return emptyMap()
        return mapOf("X-Android-Package" to context.packageName, "X-Android-Cert" to sha1)
    }

    @Suppress("DEPRECATION")
    private fun signingCertSha1(context: Context): String? {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val cert = signatures?.firstOrNull()?.toByteArray() ?: return null
        return MessageDigest.getInstance("SHA-1").digest(cert).joinToString("") { "%02X".format(it) }
    }
}
