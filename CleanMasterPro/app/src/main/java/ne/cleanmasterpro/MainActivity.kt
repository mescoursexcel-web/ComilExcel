package ne.cleanmasterpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import ne.cleanmasterpro.ui.Application

class MainActivity : ComponentActivity() {
    private val modele: ModeleVue by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Application(modele) }
    }

    override fun onResume() {
        super.onResume()
        modele.actualiser() // au retour des paramètres Android
    }
}
