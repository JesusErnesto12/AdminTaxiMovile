package com.base50.admintaxi

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.base50.admintaxi.platform.AndroidContextHolder
import com.base50.admintaxi.sensors.AndroidSensorContextHolder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidContextHolder.appContext = applicationContext
        AndroidSensorContextHolder.appContext = applicationContext

        val permisos = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permisos.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
            .launch(permisos.toTypedArray())

        setContent { App() }
    }
}