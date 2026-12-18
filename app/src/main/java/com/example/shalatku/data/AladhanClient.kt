package com.example.shalatku.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet4Address
import java.net.InetAddress
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object AladhanClient {
    private val ipv4First = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            Dns.SYSTEM.lookup(hostname).sortedBy { it !is Inet4Address }
    }

    private val okHttp = OkHttpClient.Builder()
        .dns(ipv4First)
        .build()
    val api: PrayerScheduleApiService = Retrofit.Builder()
        .baseUrl("https://api.aladhan.com/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(PrayerScheduleApiService::class.java)
}