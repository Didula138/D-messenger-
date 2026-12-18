package com.example.data.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Utility helper for sharing and saving the application's actual .apk binary file directly
 * or sharing direct download & install links via Android System Share Intents.
 */
object ApkSharingHelper {
    private const val TAG = "ApkSharingHelper"

    /**
     * Saves the application's actual installed .apk file directly to the device's public Downloads directory
     * so the user can easily locate, backup, or install the APK file.
     */
    fun saveApkToDownloads(context: Context, versionName: String = "26.01(BETA)"): File? {
        try {
            val srcApk = File(context.applicationInfo.sourceDir)
            if (!srcApk.exists()) {
                Toast.makeText(context, "APK file source not found on device!", Toast.LENGTH_SHORT).show()
                return null
            }

            val cleanVer = versionName.replace(" ", "_").replace("(", "").replace(")", "")
            val fileName = "Messenger_v$cleanVer.apk"

            // 1. Target public Downloads directory
            val publicDownloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!publicDownloadsDir.exists()) {
                publicDownloadsDir.mkdirs()
            }

            val targetApkFile = File(publicDownloadsDir, fileName)

            // Copy base APK to public Downloads folder
            FileInputStream(srcApk).use { input ->
                FileOutputStream(targetApkFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Also copy to app external downloads as fallback / guarantee
            val externalDownloadsFolder = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (externalDownloadsFolder != null) {
                val fallbackApkFile = File(externalDownloadsFolder, fileName)
                FileInputStream(srcApk).use { input ->
                    FileOutputStream(fallbackApkFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }

            // Notify DownloadManager / System Downloads app
            try {
                val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                downloadManager?.addCompletedDownload(
                    "Messenger App APK (v$versionName)",
                    "Saved Messenger APK binary file for backup and offline installation",
                    true,
                    "application/vnd.android.package-archive",
                    targetApkFile.absolutePath,
                    targetApkFile.length(),
                    true
                )
            } catch (e: Exception) {
                Log.w(TAG, "Could not notify DownloadManager: ${e.message}")
            }

            Toast.makeText(
                context,
                "✅ APK saved to Downloads!\nFile: ${targetApkFile.name}",
                Toast.LENGTH_LONG
            ).show()

            Log.d(TAG, "Saved APK to public downloads: ${targetApkFile.absolutePath}")
            return targetApkFile
        } catch (e: Exception) {
            Log.e(TAG, "Error saving APK to device downloads", e)
            Toast.makeText(context, "Failed to save APK: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            return null
        }
    }

    /**
     * Copies the installed application's .apk file to cache and shares the file
     * via FileProvider URI (supports WhatsApp, Telegram, Quick Share, Bluetooth, Drive, etc.).
     */
    fun shareInstalledApkFile(context: Context, versionName: String = "26.01(BETA)") {
        try {
            val srcApk = File(context.applicationInfo.sourceDir)
            if (!srcApk.exists()) {
                Toast.makeText(context, "APK file source not found on device!", Toast.LENGTH_SHORT).show()
                return
            }

            val sharedApkFolder = File(context.cacheDir, "shared_apks")
            if (!sharedApkFolder.exists()) {
                sharedApkFolder.mkdirs()
            }

            val cleanVer = versionName.replace(" ", "_").replace("(", "").replace(")", "")
            val sharedApkFile = File(sharedApkFolder, "Messenger_v$cleanVer.apk")

            // Copy source APK to shareable cache location
            FileInputStream(srcApk).use { input ->
                FileOutputStream(sharedApkFile).use { output ->
                    input.copyTo(output)
                }
            }

            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, sharedApkFile)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, apkUri)
                putExtra(Intent.EXTRA_SUBJECT, "Messenger App APK (v$versionName)")
                putExtra(Intent.EXTRA_TEXT, "📦 Here is the Messenger App APK file (v$versionName). Open the file on your Android phone to install!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Share Messenger APK File")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

            Log.d(TAG, "Triggered APK binary file share: ${sharedApkFile.absolutePath}")
            Toast.makeText(context, "Preparing Messenger APK file (v$versionName)...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing APK binary file", e)
            Toast.makeText(context, "Failed to share APK file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Shares direct download & web preview links via text share intent.
     */
    fun shareInstallLink(context: Context, versionName: String = "26.01(BETA)") {
        try {
            val storeUrl = "https://d-store.lovable.app"
            val shareApkUrl = "https://d-store.lovable.app/releases/v$versionName.apk"

            val message = """
                📲 Download & Install Messenger App (v$versionName)!
                
                🏪 Official D-Store App Link:
                $storeUrl
                
                👇 Direct APK Download Link:
                $shareApkUrl
            """.trimIndent()

            val intent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, message)
                putExtra(Intent.EXTRA_SUBJECT, "Install Messenger App v$versionName")
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(intent, "Share App Install Link"))
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing install link", e)
        }
    }
}
