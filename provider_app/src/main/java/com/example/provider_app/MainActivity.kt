package com.example.provider_app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.common.ui.theme.RepartoDeAguaCDLCTheme
import com.example.provider_app.navigation.AppNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RepartoDeAguaCDLCTheme {
                AppNavHost()
            }
        }
    }
}
