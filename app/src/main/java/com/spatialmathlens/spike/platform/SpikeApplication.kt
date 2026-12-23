package com.spatialmathlens.spike.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.spatialmathlens.spike.mainApp

class SpikeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
