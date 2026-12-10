package com.talhaluxury.talhakhata

import android.app.Application
import com.talhaluxury.talhakhata.di.AppContainer

class TalhaKhataApp : Application() {
    val container by lazy { AppContainer(this) }
}
