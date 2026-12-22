package app.threefoldlauncher.weather

import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONObject

data class CurrentWeather(
    val temperature: Int,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

/** Request building and response parsing for the Open-Meteo forecast API (no key needed). */
object OpenMeteo {

    /**
     * Coordinates are rounded to 1 decimal (about 11 km), near enough for current weather, so the
     * exact location never leaves the phone. Google Play counts anything finer than about 3 km² as
     * precise location, which 2 decimals would be once precise location is granted for scenes.
     */
    fun currentUrl(latitude: Double, longitude: Double, fahrenheit: Boolean): String = String.format(
        Locale.ROOT,
        "https://api.open-meteo.com/v1/forecast?latitude=%.1f&longitude=%.1f" +
            "&current=temperature_2m,weather_code,is_day&temperature_unit=%s",
        latitude,
        longitude,
        if (fahrenheit) "fahrenheit" else "celsius",
    )

    /** Throws [org.json.JSONException] if the response doesn't have the expected shape. */
    fun parseCurrent(body: String): CurrentWeather {
        val current = JSONObject(body).getJSONObject("current")
        return CurrentWeather(
            temperature = current.getDouble("temperature_2m").roundToInt(),
            condition = WeatherCondition.fromWmo(current.getInt("weather_code")),
            isDay = current.optInt("is_day", 1) == 1,
        )
    }
}
