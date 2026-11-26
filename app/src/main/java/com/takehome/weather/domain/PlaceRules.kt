package com.takehome.weather.domain

import com.takehome.weather.domain.model.Place

data class GeocodingHit(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val countryCode: String? = null,
    val admin1: String? = null,
    val featureCode: String? = null,
)

private val countryByCode = mapOf(
    "AU" to "澳洲",
    "CA" to "加拿大",
    "CN" to "中国",
    "DE" to "德国",
    "FR" to "法国",
    "GB" to "英国",
    "HK" to "香港",
    "JP" to "日本",
    "KR" to "韩国",
    "MO" to "澳门",
    "SG" to "新加坡",
    "TW" to "台湾",
    "US" to "美国",
)

// GeoNames 对这几个繁体短名没有可用索引：「台北」「台中」经常为空，
// 「高雄」会先命中四川的同名聚落。完全相符时改查英文名，失败再退回原字。
private val searchAliases = mapOf(
    "台北" to "Taipei",
    "臺北" to "Taipei",
    "台北市" to "Taipei",
    "臺北市" to "Taipei",
    "台中" to "Taichung",
    "臺中" to "Taichung",
    "台中市" to "Taichung",
    "臺中市" to "Taichung",
    "高雄" to "Kaohsiung",
    "高雄市" to "Kaohsiung",
    "台南" to "Tainan",
    "臺南" to "Tainan",
    "台南市" to "Tainan",
    "臺南市" to "Tainan",
    "新竹" to "Hsinchu",
    "新竹市" to "Hsinchu",
    "嘉义" to "Chiayi",
    "嘉義" to "Chiayi",
    "嘉义市" to "Chiayi",
    "嘉義市" to "Chiayi",
    "基隆" to "Keelung",
    "基隆市" to "Keelung",
    "桃园" to "Taoyuan",
    "桃園" to "Taoyuan",
    "桃园市" to "Taoyuan",
    "桃園市" to "Taoyuan",
    "新北" to "New Taipei",
    "新北市" to "New Taipei",
)

fun queriesFor(input: String): List<String> {
    val query = input.trim().replace(Regex("\\s+"), " ")
    if (query.isEmpty()) return emptyList()
    val alias = searchAliases[query]
    return if (alias == null) listOf(query) else listOf(alias, query)
}

suspend fun searchWithAliases(
    query: String,
    fetch: suspend (String) -> List<Place>,
): List<Place> {
    for (candidate in queriesFor(query)) {
        val found = fetch(candidate)
        if (found.isNotEmpty()) return found
    }
    return emptyList()
}

fun toPlace(hit: GeocodingHit): Place? {
    if (hit.name.isBlank() || !hit.latitude.isFinite() || !hit.longitude.isFinite()) return null
    // 行政字段有时会返回「臺灣省 or 台灣省」，不能直接显示。
    val subtitle = if (hit.countryCode == "TW") {
        "台湾"
    } else {
        placeSubtitle(hit.name, hit.admin1, countryLabel(hit.country, hit.countryCode))
    }
    return Place(
        id = hit.id.toString(),
        name = hit.name,
        subtitle = subtitle,
        latitude = hit.latitude,
        longitude = hit.longitude,
    )
}

fun countryLabel(country: String?, countryCode: String?): String? {
    countryCode?.let { countryByCode[it] }?.let { return it }
    return country?.trim()?.takeIf { it.isNotEmpty() }
}

fun placeSubtitle(name: String, admin1: String?, country: String?): String {
    val admin = admin1?.trim()
    val hideAdmin = admin.isNullOrEmpty() || admin == name || admin.startsWith(name)
    return listOfNotNull(admin.takeUnless { hideAdmin }, country?.trim()?.takeIf { it.isNotEmpty() })
        .joinToString(" · ")
}

fun preferSettlements(hits: List<GeocodingHit>): List<GeocodingHit> {
    val settlements = hits.filter { it.featureCode?.startsWith("PPL") == true }
    return settlements.ifEmpty { hits }
}

fun dedupePlaces(places: List<Place>): List<Place> {
    val seen = mutableSetOf<String>()
    return places.filter { place ->
        val key = "${place.name}:${place.subtitle}"
        seen.add(key)
    }
}

fun isSamePlace(first: Place, second: Place): Boolean {
    if (first.id == second.id) return true
    return first.name == second.name &&
        kotlin.math.abs(first.latitude - second.latitude) < 0.2 &&
        kotlin.math.abs(first.longitude - second.longitude) < 0.2
}

val suggestedPlaces = listOf(
    Place("suggestion-taipei", "台北", "台湾", 25.033, 121.5654),
    Place("suggestion-shanghai", "上海", "中国", 31.2304, 121.4737),
    Place("suggestion-tokyo", "东京", "日本", 35.6762, 139.6503),
    Place("suggestion-hongkong", "香港", "香港", 22.3193, 114.1694),
    Place("suggestion-london", "伦敦", "英国", 51.5072, -0.1276),
    Place("suggestion-newyork", "纽约", "美国", 40.7128, -74.006),
)
