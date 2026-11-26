package com.takehome.weather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.takehome.weather.ui.WeatherRoute
import com.takehome.weather.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WeatherApplication
        setContent {
            val viewModel: WeatherViewModel = viewModel(factory = app.factory)
            WeatherRoute(viewModel)
        }
    }
}
