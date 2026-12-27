package com.notrch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.notrch.app.ui.home.HomeScreen
import com.notrch.app.ui.theme.NotrchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NotrchTheme {
                HomeScreen()
            }
        }
    }
}
