package ar.viajes.semaforo.service

import ar.viajes.semaforo.BuildConfig
import ar.viajes.semaforo.core.model.TargetApp

/** La app de viajes que se observa, tal como se configuró al compilar (local.properties). */
val TARGET_APP = TargetApp(packageName = BuildConfig.TARGET_PACKAGE, brand = BuildConfig.TARGET_BRAND)
