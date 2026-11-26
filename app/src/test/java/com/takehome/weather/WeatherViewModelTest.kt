package com.takehome.weather

import com.takehome.weather.data.StoredWeather
import com.takehome.weather.data.WeatherRepository
import com.takehome.weather.data.WeatherStore
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.TemperatureUnit
import com.takehome.weather.domain.model.WeatherException
import com.takehome.weather.ui.ForecastStatus
import com.takehome.weather.ui.SearchState
import com.takehome.weather.ui.WeatherAction
import com.takehome.weather.ui.WeatherViewModel
import com.takehome.weather.ui.previewForecast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest {
    private val scheduler = TestCoroutineScheduler()
    private val dispatcher = StandardTestDispatcher(scheduler)
    private val shanghai = Place("1", "上海", "中国", 31.23, 121.47)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun blankQueryDoesNotSearch() = runTest(scheduler) {
        val repository = FakeWeatherRepository()
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        advanceUntilIdle()
        assertEquals(0, repository.searchCount)
        assertTrue(viewModel.state.value.search is SearchState.Idle)
    }

    @Test
    fun typingShanghaiSearchesOnce() = runTest(scheduler) {
        val repository = FakeWeatherRepository(places = listOf(shanghai))
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        advanceUntilIdle()
        viewModel.onAction(WeatherAction.QueryChanged("上海"))
        advanceUntilIdle()
        assertEquals(1, repository.searchCount)
        val search = viewModel.state.value.search
        assertTrue(search is SearchState.Results && search.places.single().name == "上海")
    }

    @Test
    fun selectingAPlaceLoadsForecastAndRemembersIt() = runTest(scheduler) {
        val repository = FakeWeatherRepository()
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai))
        advanceUntilIdle()
        assertEquals("上海", viewModel.state.value.selected?.name)
        assertEquals(1, repository.forecastCount)
        assertEquals(1, viewModel.state.value.recents.size)
        assertTrue(viewModel.state.value.forecastStatus is ForecastStatus.Ready)
    }

    @Test
    fun retryRecoversFromAForecastFailure() = runTest(scheduler) {
        val repository = FakeWeatherRepository(forecastError = WeatherException(FailureReason.Network))
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai))
        advanceUntilIdle()
        assertTrue(viewModel.state.value.forecastStatus is ForecastStatus.Failed)
        assertNull(viewModel.state.value.forecast)
        repository.forecastError = null
        viewModel.onAction(WeatherAction.RetryForecast)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.forecastStatus is ForecastStatus.Ready)
    }

    @Test
    fun changingUnitsDoesNotRefetch() = runTest(scheduler) {
        val repository = FakeWeatherRepository()
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai))
        advanceUntilIdle()
        viewModel.onAction(WeatherAction.UnitSelected(TemperatureUnit.Fahrenheit))
        advanceUntilIdle()
        assertEquals(1, repository.forecastCount)
        assertEquals(TemperatureUnit.Fahrenheit, viewModel.state.value.unit)
    }

    @Test
    fun openingAListedDayShowsItsPageAndBackClosesIt() = runTest(scheduler) {
        val repository = FakeWeatherRepository()
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai))
        advanceUntilIdle()
        val date = viewModel.state.value.forecast!!.daily.first().date
        viewModel.onAction(WeatherAction.DayOpened("1999-01-01"))
        assertNull(viewModel.state.value.infoDate)
        viewModel.onAction(WeatherAction.DayOpened(date))
        assertEquals(date, viewModel.state.value.infoDate)
        viewModel.onAction(WeatherAction.InfoClosed)
        assertNull(viewModel.state.value.infoDate)
    }

    @Test
    fun selectingAnotherPlaceLeavesTheInfoPage() = runTest(scheduler) {
        val repository = FakeWeatherRepository()
        val viewModel = WeatherViewModel(repository, MemoryStore(), searchDebounceMillis = 0)
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai))
        advanceUntilIdle()
        val date = viewModel.state.value.forecast!!.daily.first().date
        viewModel.onAction(WeatherAction.DayOpened(date))
        viewModel.onAction(WeatherAction.PlaceSelected(shanghai.copy(id = "2", name = "东京")))
        assertNull(viewModel.state.value.infoDate)
    }
}

private class FakeWeatherRepository(
    private val places: List<Place> = emptyList(),
    var forecastError: Exception? = null,
) : WeatherRepository {
    var searchCount = 0
    var forecastCount = 0

    override suspend fun search(query: String): List<Place> {
        searchCount += 1
        return places
    }

    override suspend fun forecast(place: Place): Forecast {
        forecastCount += 1
        forecastError?.let { throw it }
        return previewForecast()
    }

    override suspend fun labelLocation(latitude: Double, longitude: Double): Place {
        return Place("geo", "当前位置", "", latitude, longitude)
    }
}

private class MemoryStore : WeatherStore {
    private var stored = StoredWeather(null, TemperatureUnit.Celsius, emptyList())

    override fun load(): StoredWeather = stored

    override fun save(place: Place?, unit: TemperatureUnit, recents: List<Place>) {
        stored = StoredWeather(place, unit, recents)
    }
}
