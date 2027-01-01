package com.jwflix.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.jwflix.mobile.ui.components.Logo
import com.jwflix.mobile.ui.theme.AmbientBackground
import com.jwflix.mobile.ui.theme.AmbientState
import com.jwflix.mobile.ui.theme.JWFlixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JWFlixTheme("azul") { AmbientBackground(AmbientState()) { Logo(animated = true) } } }
    }
}
