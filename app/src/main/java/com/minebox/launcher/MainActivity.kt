package com.minebox.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.minebox.launcher.ui.MineBoxRoot
import com.minebox.launcher.ui.theme.MineBoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MineBoxTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MineBoxRoot()
                }
            }
        }
    }
}
