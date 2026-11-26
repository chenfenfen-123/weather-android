package com.takehome.weather

import com.takehome.weather.domain.GeocodingHit
import com.takehome.weather.domain.dedupePlaces
import com.takehome.weather.domain.isSamePlace
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.placeSubtitle
import com.takehome.weather.domain.preferSettlements
import com.takehome.weather.domain.queriesFor
import com.takehome.weather.domain.searchWithAliases
import com.takehome.weather.domain.toPlace
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceRulesTest {
    @Test
    fun kaohsiungUsesTheEnglishAliasFirst() {
        assertEquals(listOf("Kaohsiung", "高雄"), queriesFor("高雄"))
        assertEquals(listOf("上海"), queriesFor("上海"))
        assertTrue(queriesFor("   ").isEmpty())
    }

    @Test
    fun taiwanSubtitleIgnoresTheBrokenAdminName() {
        val place = toPlace(
            GeocodingHit(
                id = 1,
                name = "台北市",
                latitude = 25.033,
                longitude = 121.565,
                country = "台湾",
                countryCode = "TW",
                admin1 = "臺灣省 or 台灣省",
                featureCode = "PPLA",
            ),
        )
        assertEquals("台湾", place?.subtitle)
    }

    @Test
    fun subtitleDropsAnAdminThatRepeatsTheCity() {
        assertEquals("中国", placeSubtitle("上海", "上海市", "中国"))
        assertEquals("浙江 · 中国", placeSubtitle("杭州", "浙江", "中国"))
    }

    @Test
    fun invalidCoordinatesAreDropped() {
        val place = toPlace(GeocodingHit(id = 1, name = "上海", latitude = Double.NaN, longitude = 121.0))
        assertNull(place)
    }

    @Test
    fun settlementsWinOverAirports() {
        val kept = preferSettlements(
            listOf(
                GeocodingHit(1, "浦东", 31.0, 121.0, featureCode = "AIRP"),
                GeocodingHit(2, "上海", 31.2, 121.4, featureCode = "PPLA"),
            ),
        )
        assertEquals(listOf("上海"), kept.map { it.name })
    }

    @Test
    fun duplicateLabelsCollapse() {
        val place = Place("1", "上海", "云南 · 中国", 24.0, 102.0)
        val other = place.copy(id = "2", latitude = 25.0)
        assertEquals(1, dedupePlaces(listOf(place, other)).size)
    }

    @Test
    fun nearbyPlacesMatchButDistantNamesakesDoNot() {
        val here = Place("a", "北京", "中国", 39.9, 116.4)
        val nearby = here.copy(id = "b", latitude = 39.95, longitude = 116.45)
        val far = here.copy(id = "c", latitude = 22.0, longitude = 114.0)
        assertTrue(isSamePlace(here, nearby))
        assertTrue(!isSamePlace(here, far))
    }

    @Test
    fun aliasSearchStopsAfterTheFirstHit() = runBlocking {
        val tried = mutableListOf<String>()
        val found = searchWithAliases("高雄") { query ->
            tried += query
            if (query == "Kaohsiung") {
                listOf(Place("1", "高雄市", "台湾", 22.6163, 120.3133))
            } else {
                emptyList()
            }
        }
        assertEquals(listOf("Kaohsiung"), tried)
        assertEquals("高雄市", found.single().name)
    }
}
