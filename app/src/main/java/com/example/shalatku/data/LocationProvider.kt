package com.example.shalatku.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class LocationProvider(private val context: Context) {

    companion object {
        // Fallback: Yogyakarta
        val DEFAULT_LOCATION = -7.7956 to 110.3695
    }

    @SuppressLint("MissingPermission")
    suspend fun getLastLocation(): Pair<Double, Double> {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return DEFAULT_LOCATION

        return suspendCancellableCoroutine { cont ->
            LocationServices.getFusedLocationProviderClient(context)
                .lastLocation
                .addOnSuccessListener { loc ->
                    cont.resume(loc?.let { it.latitude to it.longitude } ?: DEFAULT_LOCATION)
                }
                .addOnFailureListener { cont.resume(DEFAULT_LOCATION) }
        }
    }
}