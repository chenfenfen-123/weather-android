package com.takehome.weather.domain

enum class WeatherGroup {
    Clear,
    Partly,
    Cloudy,
    Fog,
    Rain,
    Snow,
    Thunder,
}

data class WeatherDescription(val label: String, val group: WeatherGroup)

fun describeWeather(code: Int): WeatherDescription {
    return when (code) {
        0 -> WeatherDescription("晴", WeatherGroup.Clear)
        1 -> WeatherDescription("大致晴朗", WeatherGroup.Partly)
        2 -> WeatherDescription("多云", WeatherGroup.Partly)
        3 -> WeatherDescription("阴", WeatherGroup.Cloudy)
        45 -> WeatherDescription("雾", WeatherGroup.Fog)
        48 -> WeatherDescription("浓雾", WeatherGroup.Fog)
        51, 53, 55 -> WeatherDescription("毛毛雨", WeatherGroup.Rain)
        56, 57 -> WeatherDescription("冻毛毛雨", WeatherGroup.Rain)
        61, 63, 65 -> WeatherDescription("雨", WeatherGroup.Rain)
        66, 67 -> WeatherDescription("冻雨", WeatherGroup.Rain)
        71, 73, 75 -> WeatherDescription("雪", WeatherGroup.Snow)
        77 -> WeatherDescription("雪粒", WeatherGroup.Snow)
        80, 81, 82 -> WeatherDescription("阵雨", WeatherGroup.Rain)
        85, 86 -> WeatherDescription("阵雪", WeatherGroup.Snow)
        95 -> WeatherDescription("雷雨", WeatherGroup.Thunder)
        96, 99 -> WeatherDescription("雷雨夹冰雹", WeatherGroup.Thunder)
        else -> WeatherDescription("未知天气", WeatherGroup.Cloudy)
    }
}
