package com.prefixguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.prefixguard.app.ui.MainViewModel
import com.prefixguard.app.ui.PrefixGuardRoot
import com.prefixguard.app.ui.theme.PrefixGuardTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrefixGuardTheme {
                PrefixGuardRoot(viewModel = viewModel)
            }
        }
    }
}
