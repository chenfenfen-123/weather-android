package com.takehome.weather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.takehome.weather.data.WeatherRepository
import com.takehome.weather.data.WeatherStore
import com.takehome.weather.domain.isSamePlace
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.TemperatureUnit
import com.takehome.weather.domain.model.WeatherException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherUiState(
    val query: String = "",
    val search: SearchState = SearchState.Idle,
    val selected: Place? = null,
    val forecast: Forecast? = null,
    val forecastStatus: ForecastStatus = ForecastStatus.Idle,
    val unit: TemperatureUnit = TemperatureUnit.Celsius,
    val recents: List<Place> = emptyList(),
    val infoDate: String? = null,
)

sealed interface SearchState {
    data object Idle : SearchState

    data object Loading : SearchState

    data class Results(val places: List<Place>) : SearchState

    data object Empty : SearchState

    data class Failed(val reason: FailureReason) : SearchState
}

sealed interface ForecastStatus {
    data object Idle : ForecastStatus

    data object Loading : ForecastStatus

    data object Ready : ForecastStatus

    data class Failed(val reason: FailureReason) : ForecastStatus
}

sealed interface WeatherAction {
    data class QueryChanged(val value: String) : WeatherAction

    data class PlaceSelected(val place: Place) : WeatherAction

    data class UnitSelected(val unit: TemperatureUnit) : WeatherAction

    data object RetryForecast : WeatherAction

    data object RetrySearch : WeatherAction

    data class CoordinatesFound(val latitude: Double, val longitude: Double) : WeatherAction

    data class DayOpened(val date: String) : WeatherAction

    data object InfoClosed : WeatherAction
}

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val store: WeatherStore,
    private val searchDebounceMillis: Long = 280,
) : ViewModel() {
    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()
    private val searchRetries = MutableSharedFlow<String>(extraBufferCapacity = 1)
    private var forecastJob: Job? = null

    init {
        val stored = store.load()
        _state.value = WeatherUiState(
            selected = stored.place,
            unit = stored.unit,
            recents = stored.recents,
            forecastStatus = if (stored.place == null) ForecastStatus.Idle else ForecastStatus.Loading,
        )
        stored.place?.let { refreshForecast(it) }
        observeSearch()
    }

    fun onAction(action: WeatherAction) {
        when (action) {
            is WeatherAction.QueryChanged -> _state.update { it.copy(query = action.value) }
            is WeatherAction.PlaceSelected -> select(action.place)
            is WeatherAction.UnitSelected -> {
                _state.update { it.copy(unit = action.unit) }
                persist()
            }
            WeatherAction.RetryForecast -> _state.value.selected?.let { refreshForecast(it, keepExisting = true) }
            WeatherAction.RetrySearch -> searchRetries.tryEmit(_state.value.query.trim())
            is WeatherAction.CoordinatesFound -> labelAndSelect(action.latitude, action.longitude)
            is WeatherAction.DayOpened -> openDay(action.date)
            WeatherAction.InfoClosed -> _state.update { it.copy(infoDate = null) }
        }
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observeSearch() {
        viewModelScope.launch {
            val typed = _state
                .map { it.query.trim() }
                .distinctUntilChanged()
                .debounce(searchDebounceMillis)
            merge(typed, searchRetries)
                .flatMapLatest { query ->
                    flow {
                        if (query.isEmpty()) {
                            emit(SearchState.Idle)
                            return@flow
                        }
                        emit(SearchState.Loading)
                        emit(loadSearch(query))
                    }
                }
                .collect { search ->
                    _state.update { current ->
                        if (current.query.isBlank() && search !is SearchState.Idle) {
                            current
                        } else {
                            current.copy(search = search)
                        }
                    }
                }
        }
    }

    private suspend fun loadSearch(query: String): SearchState {
        return try {
            val places = repository.search(query)
            if (places.isEmpty()) SearchState.Empty else SearchState.Results(places)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            SearchState.Failed(reasonOf(error))
        }
    }

    private fun select(place: Place) {
        val recents = (listOf(place) + _state.value.recents.filterNot { isSamePlace(it, place) }).take(RECENT_LIMIT)
        _state.update {
            it.copy(
                query = "",
                search = SearchState.Idle,
                recents = recents,
                selected = place,
                infoDate = null,
            )
        }
        persist()
        refreshForecast(place)
    }

    private fun labelAndSelect(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            _state.update { it.copy(forecast = null, forecastStatus = ForecastStatus.Loading) }
            try {
                select(repository.labelLocation(latitude, longitude))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(forecastStatus = ForecastStatus.Failed(reasonOf(error))) }
            }
        }
    }

    private fun refreshForecast(place: Place, keepExisting: Boolean = false) {
        forecastJob?.cancel()
        forecastJob = viewModelScope.launch {
            _state.update { current ->
                current.copy(
                    selected = place,
                    forecast = if (keepExisting && current.selected?.id == place.id) current.forecast else null,
                    forecastStatus = ForecastStatus.Loading,
                )
            }
            try {
                val forecast = repository.forecast(place)
                _state.update { current ->
                    val date = current.infoDate?.takeIf { open -> forecast.daily.any { it.date == open } }
                    current.copy(forecast = forecast, forecastStatus = ForecastStatus.Ready, infoDate = date)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(forecastStatus = ForecastStatus.Failed(reasonOf(error))) }
            }
        }
    }

    private fun openDay(date: String) {
        val listed = _state.value.forecast?.daily?.any { it.date == date } == true
        if (listed) _state.update { it.copy(infoDate = date) }
    }

    private fun persist() {
        val current = _state.value
        store.save(current.selected, current.unit, current.recents)
    }

    private companion object {
        const val RECENT_LIMIT = 6
    }
}

private fun reasonOf(error: Throwable): FailureReason {
    return if (error is WeatherException) error.reason else FailureReason.Unknown
}

class WeatherViewModelFactory(
    private val repository: WeatherRepository,
    private val store: WeatherStore,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return WeatherViewModel(repository, store) as T
    }
}
