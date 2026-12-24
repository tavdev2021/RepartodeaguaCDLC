package com.example.repartodeaguacdlc.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.example.common.model.CorteCajaEntity
import com.example.repartodeaguacdlc.data.CorteCajaDao
import com.example.repartodeaguacdlc.data.worker.SyncCortesCajaWorker
import java.util.concurrent.TimeUnit

class CorteCajaRepository(
    private val corteCajaDao: CorteCajaDao,
    private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("corte_caja_prefs", Context.MODE_PRIVATE)

    fun scheduleSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncWorkRequest = OneTimeWorkRequestBuilder<SyncCortesCajaWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "SyncCortesCajaWorker",
            ExistingWorkPolicy.REPLACE,
            syncWorkRequest
        )
    }

    fun getUltimoCorteTimestamp(routeId: String): Long {
        return prefs.getLong("ultimo_corte_$routeId", 0L)
    }

    fun setUltimoCorteTimestamp(routeId: String, timestamp: Long) {
        prefs.edit().putLong("ultimo_corte_$routeId", timestamp).apply()
    }

    suspend fun guardarCorte(corte: CorteCajaEntity) {
        corteCajaDao.insertCorte(corte)
        // El timestamp de la ruta solo avanza cuando el Admin APRUEBA el corte
        scheduleSync()
    }
}
