package com.takehome.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takehome.weather.ui.theme.WeatherTheme
import com.takehome.weather.R
import com.takehome.weather.domain.dayLabel
import com.takehome.weather.domain.describeWeather
import com.takehome.weather.domain.displayTemperature
import com.takehome.weather.domain.formatClock
import com.takehome.weather.domain.formatMillimeters
import com.takehome.weather.domain.formatPercent
import com.takehome.weather.domain.formatPressure
import com.takehome.weather.domain.formatTemperature
import com.takehome.weather.domain.formatUv
import com.takehome.weather.domain.dayBulletin
import com.takehome.weather.domain.formatWind
import com.takehome.weather.domain.model.CurrentWeather
import com.takehome.weather.domain.model.DayForecast
import com.takehome.weather.domain.model.Forecast
import com.takehome.weather.domain.model.Place
import com.takehome.weather.domain.model.TemperatureUnit
import com.takehome.weather.domain.sparkline
import com.takehome.weather.ui.theme.LocalWeatherColors
import kotlin.math.roundToInt

private val CardShape = RoundedCornerShape(28.dp)
private val ColumnWidth = 72.dp

@Composable
fun CurrentConditions(place: Place, forecast: Forecast, unit: TemperatureUnit, modifier: Modifier = Modifier) {
    val current = forecast.current
    val description = describeWeather(current.weatherCode)
    val degrees = displayTemperature(current.temperature, unit)
    val spoken = stringResource(R.string.temperature_cd, degrees)
    val accent = LocalWeatherColors.current.accent
    Column(modifier.clip(CardShape).background(MaterialTheme.colorScheme.surface)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
        ) {
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                drawRect(color = accent)
            }
        }
        Column(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.current_weather), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(place.name, style = MaterialTheme.typography.titleLarge)
                    if (place.subtitle.isNotBlank()) {
                        Text(place.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                WeatherIcon(current.weatherCode, current.isDay, Modifier.width(52.dp).height(52.dp))
            }
            Text(
                text = "$degrees°",
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
            )
            Text(description.label, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp))
            Text(
                stringResource(R.string.feels_like, formatTemperature(current.apparentTemperature, unit)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.observed, formatClock(current.observedAt)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun MetricGrid(current: CurrentWeather) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(stringResource(R.string.humidity), formatPercent(current.humidity), Modifier.weight(1f))
            Metric(stringResource(R.string.wind), formatWind(current.windSpeed, current.windDirection), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(stringResource(R.string.pressure), formatPressure(current.pressure), Modifier.weight(1f))
            Metric(stringResource(R.string.precipitation), formatMillimeters(current.precipitation), Modifier.weight(1f))
        }
        Metric(stringResource(R.string.cloud), formatPercent(current.cloudCover))
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(value, fontFamily = FontFamily.Serif, fontSize = 20.sp)
    }
}

@Composable
fun DailyForecast(
    forecast: Forecast,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
    onDayClick: (String) -> Unit,
) {
    val today = forecast.current.observedAt.take(10)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.future_conditions),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 6.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            forecast.daily.forEach { day ->
                DayRow(day = day, today = today, unit = unit, onClick = { onDayClick(day.date) })
            }
        }
    }
}

@Composable
private fun DayRow(
    day: DayForecast,
    today: String,
    unit: TemperatureUnit,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dayLabel(day.date, today), Modifier.width(64.dp))
        WeatherIcon(day.weatherCode, true, Modifier.width(28.dp).height(28.dp))
        Text(
            describeWeather(day.weatherCode).label,
            Modifier.weight(1f).padding(start = 10.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(
                R.string.range,
                formatTemperature(day.tempMin, unit),
                formatTemperature(day.tempMax, unit),
            ),
            fontFamily = FontFamily.Serif,
            textAlign = TextAlign.End,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayInfoSheet(
    place: Place,
    day: DayForecast,
    today: String,
    unit: TemperatureUnit,
    current: CurrentWeather?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
        },
    ) {
        DayInfoBody(place, day, today, unit, current)
    }
}

@Composable
private fun DayInfoBody(
    place: Place,
    day: DayForecast,
    today: String,
    unit: TemperatureUnit,
    current: CurrentWeather?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.weather_info),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(dayLabel(day.date, today), style = MaterialTheme.typography.titleLarge)
                Text(place.name)
                if (place.subtitle.isNotBlank()) {
                    Text(place.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                Text(describeWeather(day.weatherCode).label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            WeatherIcon(day.weatherCode, current?.isDay ?: true, Modifier.width(52.dp).height(52.dp))
        }
        Text(
            stringResource(
                R.string.range,
                formatTemperature(day.tempMin, unit),
                formatTemperature(day.tempMax, unit),
            ),
            fontFamily = FontFamily.Serif,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp),
        )
        Text(dayBulletin(day, today, unit))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        InfoGrid(DayFacts(day))
        if (current != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Text(stringResource(R.string.observed_now), color = MaterialTheme.colorScheme.onSurfaceVariant)
            MetricGrid(current)
            current.windGust?.let { gust ->
                Text(
                    stringResource(R.string.gust, gust.roundToInt()),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DayFacts(day: DayForecast): List<Pair<String, String>> {
    return buildList {
        day.precipitationProbability?.let {
            add(stringResource(R.string.rain_chance) to formatPercent(it))
        }
        day.precipitationSum?.let {
            add(stringResource(R.string.precipitation_sum) to formatMillimeters(it))
        }
        add(stringResource(R.string.uv) to formatUv(day.uvIndex))
        add(stringResource(R.string.sunrise) to formatClock(day.sunrise))
        add(stringResource(R.string.sunset) to formatClock(day.sunset))
        day.windSpeedMax?.let {
            add(stringResource(R.string.wind_max) to formatWind(it, day.windDirection))
        }
    }
}

@Composable
private fun InfoGrid(items: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { (label, value) ->
                    Metric(label, value, Modifier.weight(1f))
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun DayInfoBodyPreview() {
    val forecast = previewForecast()
    WeatherTheme {
        DayInfoBody(
            place = previewPlace,
            day = forecast.daily.first(),
            today = forecast.current.observedAt.take(10),
            unit = TemperatureUnit.Celsius,
            current = forecast.current,
        )
    }
}

@Composable
fun HourlyForecast(forecast: Forecast, unit: TemperatureUnit, modifier: Modifier = Modifier) {
    val hours = forecast.hourly
    val scroll = rememberScrollState()
    val accent = LocalWeatherColors.current.accent
    Column(modifier) {
        Text(
            stringResource(R.string.hourly_title, hours.size),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
        )
        Column(Modifier.horizontalScroll(scroll)) {
            val temperatures = hours.map { it.temperature }
            Canvas(Modifier.width(ColumnWidth * hours.size).height(56.dp)) {
                val inset = if (hours.isEmpty()) 0f else size.width / hours.size / 2f
                val points = sparkline(temperatures, size.width, size.height, inset)
                if (points.size < 2) return@Canvas
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                points.forEach { drawCircle(accent, 3.dp.toPx(), Offset(it.x, it.y)) }
            }
            Row {
                hours.forEach { hour ->
                    Column(
                        Modifier.width(ColumnWidth).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(formatClock(hour.time), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        WeatherIcon(hour.weatherCode, hour.isDay, Modifier.width(24.dp).height(24.dp))
                        Text(formatTemperature(hour.temperature, unit), fontFamily = FontFamily.Serif, fontSize = 18.sp)
                        Text(
                            formatPercent(hour.precipitationProbability),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}
