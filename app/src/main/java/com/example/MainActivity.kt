package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ai.configureAppCheck
import com.example.ui.IlanUstasiScreen
import com.example.ui.ListingViewModel
import com.example.ui.theme.IlanUstasiTheme

class MainActivity : ComponentActivity() {
    private val listingViewModel: ListingViewModel by viewModels { ListingViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check MUST be configured with launch intent before any UI or Firebase AI operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            IlanUstasiTheme {
                IlanUstasiScreen(viewModel = listingViewModel)
            }
        }
    }
}
