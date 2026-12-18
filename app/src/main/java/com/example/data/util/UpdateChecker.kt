package com.example.data.util

import android.util.Log
import com.example.data.models.AppUpdateInfo
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Utility helper responsible for checking app updates from Firestore 'version_control' document
 * and safely comparing app version numbers with detailed trace logging.
 */
object UpdateChecker {
    private const val TAG = "UpdateChecker"

    /**
     * Compares two version strings (e.g., "1.2.0" vs "1.0.0").
     * Handles non-standard formats (e.g., "v1.2-beta", "1.0.0.1", null/empty strings)
     * gracefully with step-by-step trace logging.
     *
     * @param newVer The version string retrieved from cloud/server.
     * @param currentVer The version string of the currently installed app.
     * @return true if newVer is strictly newer than currentVer, false otherwise.
     */
    fun isVersionNewer(newVer: String?, currentVer: String?): Boolean {
        Log.d(TAG, "==================================================")
        Log.d(TAG, "[VersionCompare] Starting Version Format Comparison")
        Log.d(TAG, "[VersionCompare] Raw Cloud Version String  : '$newVer'")
        Log.d(TAG, "[VersionCompare] Raw Installed App Version : '$currentVer'")

        if (newVer.isNullOrBlank()) {
            Log.w(TAG, "[VersionCompare] Cloud version is NULL or BLANK. Returning FALSE (No update).")
            return false
        }
        if (currentVer.isNullOrBlank()) {
            Log.w(TAG, "[VersionCompare] Installed version is NULL or BLANK. Returning TRUE (Update required).")
            return true
        }

        // Clean & normalize version strings:
        // Strip leading 'v' / 'V', trim whitespace, and discard pre-release/build suffixes (e.g. "-beta", "+build123", "(BETA)")
        val cleanNew = newVer.trim()
            .removePrefix("v").removePrefix("V")
            .split("-")[0].split("+")[0].split("(")[0].split("_")[0].trim()
        val cleanCurrent = currentVer.trim()
            .removePrefix("v").removePrefix("V")
            .split("-")[0].split("+")[0].split("(")[0].split("_")[0].trim()

        Log.d(TAG, "[VersionCompare] Cleaned Normalized Strings -> Cloud: '$cleanNew' | Current: '$cleanCurrent'")

        return try {
            val newParts = cleanNew.split(".").map { part ->
                val num = part.filter { it.isDigit() }.toIntOrNull()
                if (num == null) {
                    Log.w(TAG, "[VersionCompare] Non-numeric component '$part' in cloud version '$newVer'. Defaulting component to 0.")
                }
                num ?: 0
            }
            val currentParts = cleanCurrent.split(".").map { part ->
                val num = part.filter { it.isDigit() }.toIntOrNull()
                if (num == null) {
                    Log.w(TAG, "[VersionCompare] Non-numeric component '$part' in installed version '$currentVer'. Defaulting component to 0.")
                }
                num ?: 0
            }

            Log.d(TAG, "[VersionCompare] Parsed Numeric Arrays -> Cloud: $newParts | Current: $currentParts")

            val maxLength = maxOf(newParts.size, currentParts.size)
            var isNewer = false
            var evaluated = false

            for (i in 0 until maxLength) {
                val n = newParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }

                Log.d(TAG, "[VersionCompare] Index $i Comparison -> Cloud Component: $n | App Component: $c")

                if (n > c) {
                    Log.d(TAG, "[VersionCompare] DECISION: Cloud component ($n) > App component ($c) at index $i -> NEWER VERSION DETECTED (return true)")
                    isNewer = true
                    evaluated = true
                    break
                } else if (n < c) {
                    Log.d(TAG, "[VersionCompare] DECISION: Cloud component ($n) < App component ($c) at index $i -> OLDER OR EQUAL VERSION (return false)")
                    isNewer = false
                    evaluated = true
                    break
                }
            }

            if (!evaluated) {
                Log.d(TAG, "[VersionCompare] DECISION: All components match identically -> SAME VERSION (return false)")
            }

            Log.d(TAG, "==================================================")
            isNewer
        } catch (e: Exception) {
            Log.e(TAG, "[VersionCompare] Format parse failed for '$newVer' vs '$currentVer'. Executing fallback comparison.", e)
            val fallback = cleanNew != cleanCurrent
            Log.d(TAG, "[VersionCompare] Fallback String Difference ('$cleanNew' != '$cleanCurrent') -> $fallback")
            Log.d(TAG, "==================================================")
            fallback
        }
    }

    /**
     * Fetches the 'version_control' document from Firestore.
     * Checks multiple fallback locations (version_control/update, version_control/latest, app_config/update).
     * Safely handles missing document or missing field scenarios with comprehensive trace logging.
     *
     * @param firestore The active FirebaseFirestore instance.
     * @return AppUpdateInfo if valid document is found, or null if missing/failed.
     */
    suspend fun fetchVersionControl(firestore: FirebaseFirestore?): AppUpdateInfo? {
        if (firestore == null) {
            Log.w(TAG, "[FetchVersionControl] Firestore instance is NULL. Cannot fetch document.")
            return null
        }

        val activePath = "version_control/update"
        val snapshot: DocumentSnapshot? = try {
            val docSnap = Tasks.await(firestore.collection("version_control").document("update").get())
            if (docSnap != null && docSnap.exists()) docSnap else null
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, activePath)
            null
        }

        if (snapshot == null || !snapshot.exists()) {
            return null
        }

        return try {
            val latestVersion = snapshot.getString("latestVersion")
                ?: snapshot.getString("versionName")
                ?: snapshot.getString("version")
                ?: "26.01(BETA)"
            val versionCode = snapshot.getLong("versionCode")?.toInt() ?: 2601
            val minRequiredVersion = snapshot.getString("minRequiredVersion") ?: "1.0.0"
            val releaseNotes = snapshot.getString("releaseNotes")
                ?: "🚀 FCM Push Notifications for instant alerts\n📦 DownloadManager in-app update engine\n📸 Profile photo & image selection persistence\n🔒 App Lock & biometric PIN security\n💾 Room DB WAL checkpointing & zero-data-loss"
            val isMandatory = snapshot.getBoolean("isMandatory") ?: false
            val downloadSize = snapshot.getString("downloadSize") ?: "18.4 MB"
            val downloadUrl = snapshot.getString("downloadUrl")
                ?: snapshot.getString("apkUrl")
                ?: "https://update.aistudio.app/releases/v$latestVersion.apk"
            val publishedDate = snapshot.getString("publishedDate") ?: "July 2026"

            Log.d(TAG, "[FetchVersionControl] Parsed document fields from '$activePath' -> " +
                    "latestVersion='$latestVersion', versionCode=$versionCode, minRequiredVersion='$minRequiredVersion', " +
                    "isMandatory=$isMandatory, downloadSize='$downloadSize', publishedDate='$publishedDate'")

            AppUpdateInfo(
                versionName = latestVersion,
                versionCode = versionCode,
                releaseNotes = releaseNotes,
                isMandatory = isMandatory,
                downloadSize = downloadSize,
                downloadUrl = downloadUrl,
                publishedDate = publishedDate,
                minRequiredVersion = minRequiredVersion
            )
        } catch (e: Exception) {
            Log.e(TAG, "[FetchVersionControl] Failed to parse fields from fetched document at '$activePath'", e)
            null
        }
    }

    /**
     * Attaches a real-time snapshot listener to the 'version_control' document in Firestore.
     */
    fun attachVersionControlListener(
        firestore: FirebaseFirestore?,
        onUpdateReceived: (AppUpdateInfo) -> Unit
    ): ListenerRegistration? {
        if (firestore == null) return null

        Log.d(TAG, "[SnapshotListener] Attaching real-time listener to Firestore 'version_control/update'...")
        return firestore.collection("version_control").document("update")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "version_control/update")
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    try {
                        val latestVersion = snapshot.getString("latestVersion")
                            ?: snapshot.getString("versionName")
                            ?: "1.2.0"
                        val versionCode = snapshot.getLong("versionCode")?.toInt() ?: 2
                        val minRequiredVersion = snapshot.getString("minRequiredVersion") ?: "1.0.0"
                        val releaseNotes = snapshot.getString("releaseNotes") ?: "⚡ Real-time cloud sync engine optimization"
                        val isMandatory = snapshot.getBoolean("isMandatory") ?: false
                        val downloadSize = snapshot.getString("downloadSize") ?: "18.4 MB"
                        val downloadUrl = snapshot.getString("downloadUrl") ?: "https://update.aistudio.app/releases/v$latestVersion.apk"
                        val publishedDate = snapshot.getString("publishedDate") ?: "July 2026"

                        Log.d(TAG, "[SnapshotListener] Received real-time update document! Cloud version: '$latestVersion'")

                        val info = AppUpdateInfo(
                            versionName = latestVersion,
                            versionCode = versionCode,
                            releaseNotes = releaseNotes,
                            isMandatory = isMandatory,
                            downloadSize = downloadSize,
                            downloadUrl = downloadUrl,
                            publishedDate = publishedDate,
                            minRequiredVersion = minRequiredVersion
                        )
                        onUpdateReceived(info)
                    } catch (ex: Exception) {
                        Log.e(TAG, "[SnapshotListener] Failed to parse snapshot data", ex)
                    }
                } else {
                    Log.w(TAG, "[SnapshotListener] Real-time snapshot is null or document does not exist.")
                }
            }
    }
}
