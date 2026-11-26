package com.takehome.weather.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.takehome.weather.R
import com.takehome.weather.domain.model.CurrentWeather
import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.model.FailureReason
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.TemperatureUnit
import com.takehome.weather.domain.suggestedPlaces
import com.takehome.weather.ui.theme.WeatherTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun WeatherRoute(viewModel: WeatherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    val denied = stringResource(R.string.geo_denied)
    val unavailable = stringResource(R.string.geo_unavailable)
    val timedOut = stringResource(R.string.geo_timeout)
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val allowed = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (!allowed) {
            locationMessage = denied
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            locating = true
            locationMessage = null
            try {
                val coordinates = withTimeoutOrNull(10_000) { currentCoordinates(context) }
                if (coordinates == null) {
                    locationMessage = timedOut
                } else {
                    viewModel.onAction(WeatherAction.CoordinatesFound(coordinates.first, coordinates.second))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: LocationException) {
                locationMessage = if (error.failure == LocationFailure.Denied) denied else unavailable
            } catch (_: Exception) {
                locationMessage = unavailable
            } finally {
                locating = false
            }
        }
    }
    val info = infoPage(state)
    WeatherTheme {
        WeatherScreen(
            state = state,
            locating = locating,
            locationMessage = locationMessage,
            onAction = viewModel::onAction,
            onLocate = {
                permission.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ),
                )
            },
        )
        if (info != null) {
            DayInfoSheet(
                place = info.place,
                day = info.day,
                today = info.today,
                unit = state.unit,
                current = info.current,
                onDismiss = { viewModel.onAction(WeatherAction.InfoClosed) },
            )
        }
    }
}

private data class InfoPage(
    val place: Place,
    val day: DayForecast,
    val today: String,
    val current: CurrentWeather?,
)

private fun infoPage(state: WeatherUiState): InfoPage? {
    val place = state.selected ?: return null
    val forecast = state.forecast ?: return null
    val day = forecast.daily.firstOrNull { it.date == state.infoDate } ?: return null
    val today = forecast.current.observedAt.take(10)
    return InfoPage(place, day, today, forecast.current.takeIf { day.date == today })
}

@Composable
internal fun WeatherScreen(
    state: WeatherUiState,
    locating: Boolean,
    locationMessage: String?,
    onAction: (WeatherAction) -> Unit,
    onLocate: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Header(state.unit) { onAction(WeatherAction.UnitSelected(it)) }
        SearchPanel(state, locating, locationMessage, onAction, onLocate)
        when {
            state.selected == null -> EmptyState()
            state.forecast == null && state.forecastStatus is ForecastStatus.Failed -> {
                StatusCard(
                    message = failureText(state.forecastStatus.reason, forecast = true),
                    onRetry = { onAction(WeatherAction.RetryForecast) },
                )
            }
            state.forecast == null -> LoadingCard()
            else -> {
                if (state.forecastStatus is ForecastStatus.Failed) {
                    Text(stringResource(R.string.stale), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (state.forecastStatus is ForecastStatus.Loading) {
                    Text(stringResource(R.string.updating), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                CurrentConditions(state.selected, state.forecast, state.unit)
                DailyForecast(state.forecast, state.unit) { onAction(WeatherAction.DayOpened(it)) }
                HourlyForecast(state.forecast, state.unit)
            }
        }
        Text(
            stringResource(R.string.footnote),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }
}

@Composable
private fun Header(unit: TemperatureUnit, onUnit: (TemperatureUnit) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp),
        ) {
            UnitChip(stringResource(R.string.celsius), unit == TemperatureUnit.Celsius) {
                onUnit(TemperatureUnit.Celsius)
            }
            UnitChip(stringResource(R.string.fahrenheit), unit == TemperatureUnit.Fahrenheit) {
                onUnit(TemperatureUnit.Fahrenheit)
            }
        }
    }
}

@Composable
private fun UnitChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Text(
        text = label,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        fontSize = 14.sp,
    )
}

@Composable
private fun SearchPanel(
    state: WeatherUiState,
    locating: Boolean,
    locationMessage: String?,
    onAction: (WeatherAction) -> Unit,
    onLocate: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onAction(WeatherAction.QueryChanged(it)) },
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true,
            label = { Text(stringResource(R.string.search_label)) },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                val first = (state.search as? SearchState.Results)?.places?.firstOrNull()
                if (first != null) {
                    onAction(WeatherAction.PlaceSelected(first))
                    focus.clearFocus()
                }
            }),
            shape = RoundedCornerShape(18.dp),
        )
        TextButton(onClick = onLocate, enabled = !locating) {
            Text(if (locating) stringResource(R.string.locating) else stringResource(R.string.my_location))
        }
        locationMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (focused && state.query.isBlank()) {
            PlaceGroup(stringResource(R.string.recent), state.recents, onAction)
            PlaceGroup(stringResource(R.string.suggestions), suggestedPlaces, onAction)
        }
        if (state.query.isNotBlank()) {
            when (val search = state.search) {
                SearchState.Idle, SearchState.Loading -> Text(stringResource(R.string.searching))
                SearchState.Empty -> Text(stringResource(R.string.no_results, state.query.trim()))
                is SearchState.Failed -> {
                    Text(failureText(search.reason, forecast = false))
                    TextButton(onClick = { onAction(WeatherAction.RetrySearch) }) {
                        Text(stringResource(R.string.retry))
                    }
                }
                is SearchState.Results -> search.places.forEach { place ->
                    PlaceRow(place) {
                        onAction(WeatherAction.PlaceSelected(place))
                        focus.clearFocus()
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceGroup(title: String, places: List<Place>, onAction: (WeatherAction) -> Unit) {
    if (places.isEmpty()) return
    val focus = LocalFocusManager.current
    Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    places.forEach { place ->
        PlaceRow(place) {
            onAction(WeatherAction.PlaceSelected(place))
            focus.clearFocus()
        }
    }
}

@Composable
private fun PlaceRow(place: Place, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(place.name)
        if (place.subtitle.isNotBlank()) {
            Text(place.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusCard(message: String, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(message)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun LoadingCard() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
        repeat(3) {
            Box(
                Modifier
                    .fillMaxWidth(if (it == 0) 0.45f else 1f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.outline),
            )
        }
    }
}

@Composable
private fun failureText(reason: FailureReason, forecast: Boolean): String {
    return when (reason) {
        FailureReason.Timeout -> stringResource(R.string.failure_timeout)
        FailureReason.Network -> stringResource(
            if (forecast) R.string.failure_network_forecast else R.string.failure_network_search,
        )
        FailureReason.Http -> stringResource(
            if (forecast) R.string.failure_http_forecast else R.string.failure_http_search,
        )
        FailureReason.Invalid -> stringResource(
            if (forecast) R.string.failure_invalid_forecast else R.string.failure_invalid_search,
        )
        FailureReason.Unknown -> stringResource(
            if (forecast) R.string.failure_unknown_forecast else R.string.failure_unknown_search,
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun WeatherScreenEmptyPreview() {
    WeatherTheme {
        WeatherScreen(WeatherUiState(), locating = false, locationMessage = null, onAction = {}, onLocate = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun WeatherScreenLoadingPreview() {
    WeatherTheme {
        WeatherScreen(sampleLoadingState(), locating = false, locationMessage = null, onAction = {}, onLocate = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun WeatherScreenErrorPreview() {
    WeatherTheme {
        WeatherScreen(sampleErrorState(), locating = false, locationMessage = null, onAction = {}, onLocate = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
private fun WeatherScreenReadyPreview() {
    WeatherTheme {
        WeatherScreen(sampleReadyState(), locating = false, locationMessage = null, onAction = {}, onLocate = {})
    }
}
