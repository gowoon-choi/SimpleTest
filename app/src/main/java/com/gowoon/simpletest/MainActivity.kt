package com.gowoon.simpletest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import com.gowoon.simpletest.ui.navigation.SimpleTestNavHost
import com.gowoon.simpletest.core.designsystem.theme.SimpleTestTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SimpleTestTheme {
                SimpleTestApp()
            }
        }
    }
}

@Composable
fun SimpleTestApp() {
    SimpleTestNavHost()
}
