package com.example.shalatku.data

import com.example.shalatku.Prayer
import com.example.shalatku.samplePrayers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


private const val PRAYER_METHOD = 2
class PrayerRepository {

    suspend fun getPrayers(): List<Prayer> =
        withContext(Dispatchers.IO) {
            delay(2000L) // simulated network latency
            samplePrayers
        }

    suspend fun getPrayersWithFailure(): List<Prayer> =
        withContext(Dispatchers.IO) {
            delay(1000L)
            throw IOException("No connection")
        }

    suspend fun getReminder(): String =
        withContext(Dispatchers.IO) {
            try {
                RetrofitClient.api.getReminder(1).title
            } catch (e: HttpException) {
                throw IOException("Server error: ${e.code()}")
            }
        }

    suspend fun getPrayersFromApi(latitude: Double, longitude: Double): List<Prayer> =
        withContext(Dispatchers.IO) {
            try {
                val today = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
                val t = AladhanClient.api
                    .getTimings(today, latitude, longitude, PRAYER_METHOD)
                    .data.timings

                fun time(key: String) = t[key]?.take(5) ?: "--:--"

                listOf(
                    Prayer(name = "Subuh", time = time("Fajr")),
                    Prayer(name = "Dzuhur", time = time("Dhuhr")),
                    Prayer(name = "Ashar", time = time("Asr")),
                    Prayer(name = "Maghrib", time = time("Maghrib")),
                    Prayer(name = "Isya", time = time("Isha")),
                )
            } catch (e: HttpException) {
                throw IOException("Server error: ${e.code()}")
            }
        }
    suspend fun getQiblaDirection(latitude: Double, longitude: Double): Double =
        withContext(Dispatchers.IO) {
            try {
                AladhanClient.api.getQibla(latitude, longitude).data.direction
            } catch (e: HttpException) {
                throw IOException("Server error: ${e.code()}")
            }
        }
}