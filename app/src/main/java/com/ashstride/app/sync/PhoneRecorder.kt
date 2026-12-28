package com.ashstride.app.sync

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ext.SdkExtensions
import com.ashstride.app.data.db.StepBucket
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import com.google.android.gms.tasks.Task
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** A step recorder in the phone itself, read without Health Connect. */
interface StepRecorder {
    /** Whether this phone has one. */
    fun supported(): Boolean

    /** Whether the person lets Astride count steps with it. */
    fun allowed(): Boolean

    /** Starts it. It counts from this moment on. */
    suspend fun start()

    /** The steps of every 15 minutes from [fromMs] to [toMs], as far as it still has them. */
    suspend fun read(fromMs: Long, toMs: Long): List<StepBucket>
}

/**
 * The step recorder every phone with Google Play services has built in: it counts in the background with the phone's own step
 * sensor, needs no account, and keeps ten days. Astride uses it on phones where nothing writes steps to Health Connect.
 */
class PhoneRecorder(private val context: Context) : StepRecorder {
    override fun supported(): Boolean = try {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_STEP_COUNTER) &&
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE) == ConnectionResult.SUCCESS
    } catch (e: Exception) {
        false
    }

    override fun allowed(): Boolean = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    override suspend fun start() {
        FitnessLocal.getLocalRecordingClient(context).subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).done()
    }

    @SuppressLint("MissingPermission")
    override suspend fun read(fromMs: Long, toMs: Long): List<StepBucket> {
        val request = LocalDataReadRequest.Builder()
            .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
            .bucketByTime(SyncPlanner.BUCKET_MINUTES.toInt(), TimeUnit.MINUTES)
            .setTimeRange(fromMs, toMs, TimeUnit.MILLISECONDS)
            .build()
        val response = FitnessLocal.getLocalRecordingClient(context).readData(request).done()
        return response.buckets.mapNotNull { b ->
            val steps = b.dataSets.sumOf { set -> set.dataPoints.sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() } }
            if (steps > 0) StepBucket(b.getStartTime(TimeUnit.MILLISECONDS), steps) else null
        }
    }

    companion object {
        const val PERMISSION = Manifest.permission.ACTIVITY_RECOGNITION

        /** How far back the recorder is asked: it keeps ten days. */
        const val KEEPS_DAYS = 9L

        /** On these phones Health Connect counts the phone's own steps as soon as an app may read them (Android 14 with a recent system update). */
        fun healthConnectCounts(): Boolean = Build.VERSION.SDK_INT >= 34 && try {
            SdkExtensions.getExtensionVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE) >= 20
        } catch (e: Exception) {
            false
        }
    }
}

private suspend fun <T> Task<T>.done(): T = suspendCancellableCoroutine { wait ->
    addOnCompleteListener { t ->
        val e = t.exception
        if (e != null) wait.resumeWithException(e) else if (t.isCanceled) wait.cancel() else wait.resume(t.result)
    }
}
