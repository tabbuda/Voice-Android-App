package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BolScriptApp
import com.example.ui.BolScriptViewModel
import com.example.ui.theme.BolScriptTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      BolScriptTheme {
        val vm: BolScriptViewModel = viewModel(
          factory = BolScriptViewModel.Factory(application)
        )
        BolScriptApp(viewModel = vm)
      }
    }
  }
}
