package io.github.antoniorb1913.controlpc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.antoniorb1913.controlpc.ui.ControlPcHome
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ControlPcTheme {
                ControlPcHome()
            }
        }
    }
}
