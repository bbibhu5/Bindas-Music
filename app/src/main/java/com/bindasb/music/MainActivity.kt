package com.bindasb.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bindasb.music.ui.BindasMusicViewModel
import com.bindasb.music.ui.screens.BindasMusicRoot
import com.bindasb.music.ui.theme.BindasMusicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: BindasMusicViewModel = viewModel()
            val uiState by vm.uiState.collectAsState()
            BindasMusicTheme(dynamicColor = uiState.useMonetDynamicColor) {
                BindasMusicRoot(viewModel = vm)
            }
        }
    }
}
