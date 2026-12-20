package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.AividroApp
import com.example.ui.AividroViewModel
import com.example.ui.theme.AividroTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Must configure App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AividroTheme {
                val vm: AividroViewModel = viewModel()
                LaunchedEffect(Unit) {
                    if (intent?.action == Intent.ACTION_VIEW) {
                        intent.data?.let { uri ->
                            vm.openLocalUri(this@MainActivity, uri, autoOpenPlayer = true)
                            intent.action = Intent.ACTION_MAIN
                        }
                    }
                }
                AividroApp(viewModel = vm)
            }
        }
    }
}
