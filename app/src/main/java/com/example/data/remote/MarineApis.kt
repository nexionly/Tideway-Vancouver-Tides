package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class IwlsStationDto(
    @Json(name = "id") val id: String,
    @Json(name = "code") val code: String,
    @Json(name = "officialName") val officialName: String? = null,
)

@JsonClass(generateAdapter = true)
data class IwlsDataPointDto(
    @Json(name = "eventDate") val eventDate: String,
    @Json(name = "value") val value: Double,
    @Json(name = "qcFlagCode") val qcFlagCode: String? = null,
)

interface DfoIwlsApi {
    @GET("api/v1/stations")
    suspend fun findStations(
        @Query("code") code: String,
    ): List<IwlsStationDto>

    @GET("api/v1/stations/{stationId}/data")
    suspend fun getStationData(
        @Path("stationId") stationId: String,
        @Query("time-series-code") timeSeriesCode: String,
        @Query("from") fromUtcIso: String,
        @Query("to") toUtcIso: String,
    ): List<IwlsDataPointDto>
}

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
    @Json(name = "hourly") val hourly: OpenMeteoHourlyDto? = null,
    @Json(name = "daily") val daily: OpenMeteoDailyDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoHourlyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "uv_index") val uvIndex: List<Double?> = emptyList(),
    @Json(name = "uv_index_clear_sky") val uvIndexClearSky: List<Double?> = emptyList(),
    @Json(name = "cloud_cover") val cloudCover: List<Int?> = emptyList(),
    @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @Json(name = "wind_direction_10m") val windDirection10m: List<Int?> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OpenMeteoDailyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "sunrise") val sunrise: List<String> = emptyList(),
    @Json(name = "sunset") val sunset: List<String> = emptyList(),
    @Json(name = "uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
)

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getVancouverForecast(
        @Query("latitude") latitude: Double = 49.2827,
        @Query("longitude") longitude: Double = -123.1207,
        @Query("hourly") hourly: String = "uv_index,uv_index_clear_sky,cloud_cover,wind_speed_10m,wind_direction_10m,temperature_2m",
        @Query("daily") daily: String = "sunrise,sunset,uv_index_max",
        @Query("timezone") timezone: String = "America/Vancouver",
        @Query("forecast_days") forecastDays: Int = 2,
    ): OpenMeteoForecastResponse
}

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineResponse(
    @Json(name = "current") val current: OpenMeteoMarineCurrentDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineCurrentDto(
    @Json(name = "sea_surface_temperature") val seaSurfaceTemperature: Double? = null,
    @Json(name = "wave_height") val waveHeight: Double? = null,
)

interface OpenMeteoMarineApi {
    @GET("v1/marine")
    suspend fun getMarineCurrent(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "sea_surface_temperature,wave_height",
        @Query("timezone") timezone: String = "America/Vancouver",
    ): OpenMeteoMarineResponse
}

object MarineNetworkModule {
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "TidewayAndroid/1.0")
                    .header("Accept", "application/json, text/html;q=0.9")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val dfoIwlsApi: DfoIwlsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api-iwls.dfo-mpo.gc.ca/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(DfoIwlsApi::class.java)
    }

    val openMeteoForecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    val openMeteoMarineApi: OpenMeteoMarineApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://marine-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoMarineApi::class.java)
    }
}
