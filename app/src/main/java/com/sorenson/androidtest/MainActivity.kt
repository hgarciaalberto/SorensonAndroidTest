package com.sorenson.androidtest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sorenson.androidtest.navigation.AppNavHost
import com.sorenson.androidtest.ui.theme.SorensonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SorensonTheme {
                AppNavHost()
            }
        }
    }
}
