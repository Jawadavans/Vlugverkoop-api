package nl.vlugverkoop.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import nl.vlugverkoop.app.ui.AppRoot
import nl.vlugverkoop.app.ui.theme.VlugVerkoopTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VlugVerkoopApp).container
        setContent {
            VlugVerkoopTheme {
                LocalServerAccess { AppRoot(container) }
            }
        }
    }
}
