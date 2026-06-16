package com.example.touchapplauncher.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val MAX_VOICE_SAMPLES_PER_TARGET = 5

class AppRepository(
    private val context: Context,
    private val dao: AppDao,
    private val voiceSampleDao: VoiceSampleDao
) {

    suspend fun syncLauncherApps() = withContext(Dispatchers.IO) {
        val pm = context.packageManager

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val oldMap = dao.getAllOnce().associateBy { it.packageName }
        val usageMap = readLastUseTimeMap()

        val apps = resolveList
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                val appName = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                val old = oldMap[packageName]

                AppEntity(
                    packageName = packageName,
                    appName = appName.ifBlank { packageName },
                    lastUseTime = usageMap[packageName]
                        ?: old?.lastUseTime
                        ?: 0L
                )
            }
            .distinctBy { it.packageName }

        if (apps.isEmpty()) {
            dao.deleteAll()
        } else {
            val packages = apps.map { it.packageName }
            dao.upsertAll(apps)
            dao.deleteMissing(packages)
            voiceSampleDao.deleteMissingTargets(packages)
        }
    }

    suspend fun launchApp(packageName: String): Boolean {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return false

        withContext(Dispatchers.IO) {
            dao.updateLastUseTime(packageName, System.currentTimeMillis())
        }

        context.startActivity(launchIntent)
        return true
    }

    suspend fun getVoiceSamples(): List<VoiceSampleEntity> = withContext(Dispatchers.IO) {
        voiceSampleDao.getAllOnce()
    }

    suspend fun saveVoiceSample(app: AppEntity, durationMs: Long, mfccBlob: ByteArray) = withContext(Dispatchers.IO) {
        val now = monotonicSampleTime()
        voiceSampleDao.insert(
            VoiceSampleEntity(
                targetPackageName = app.packageName,
                targetName = app.appName,
                durationMs = durationMs,
                mfccBlob = mfccBlob,
                lastUsedTime = now,
                createdAt = now
            )
        )

        val overflow = voiceSampleDao.countForTarget(app.packageName) - MAX_VOICE_SAMPLES_PER_TARGET
        if (overflow > 0) {
            voiceSampleDao.deleteOldestForTarget(app.packageName, overflow)
        }
    }

    suspend fun markVoiceSampleUsed(sampleId: Long) = withContext(Dispatchers.IO) {
        voiceSampleDao.updateLastUsedTime(sampleId, monotonicSampleTime())
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }

        return mode == AppOpsManager.MODE_ALLOWED
    }

    private suspend fun monotonicSampleTime(): Long {
        val now = System.currentTimeMillis()
        val maxSampleTime = voiceSampleDao.getAllOnce().maxOfOrNull { it.lastUsedTime } ?: 0L
        return if (now <= maxSampleTime) maxSampleTime + 1L else now
    }

    private fun readLastUseTimeMap(): Map<String, Long> {
        if (!hasUsageAccess()) return emptyMap()

        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val now = System.currentTimeMillis()
        val start = now - TimeUnit.DAYS.toMillis(365)

        val result = mutableMapOf<String, Long>()

        usageStatsManager
            .queryUsageStats(UsageStatsManager.INTERVAL_BEST, start, now)
            .orEmpty()
            .forEach { stats ->
                val current = result[stats.packageName] ?: 0L
                if (stats.lastTimeUsed > current) {
                    result[stats.packageName] = stats.lastTimeUsed
                }
            }

        return result
    }
}
