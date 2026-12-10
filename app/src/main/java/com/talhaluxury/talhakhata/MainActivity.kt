package com.talhaluxury.talhakhata

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.talhaluxury.talhakhata.ui.navigation.TalhaKhataNavHost
import com.talhaluxury.talhakhata.ui.theme.TalhaKhataTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TalhaKhataApp).container
        setContent {
            TalhaKhataTheme {
                TalhaKhataNavHost(container)
            }
        }
    }
}
