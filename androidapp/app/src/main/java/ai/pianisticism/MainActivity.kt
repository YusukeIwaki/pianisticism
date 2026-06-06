package ai.pianisticism

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import ai.pianisticism.ui.PianisticismApp
import ai.pianisticism.ui.theme.PianisticismTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PianisticismTheme {
                Surface(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                    PianisticismApp()
                }
            }
        }
    }
}
