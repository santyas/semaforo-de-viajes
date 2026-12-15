package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.testing.TEST_TARGET

/** Los tests clasifican los fixtures con la app ficticia [TEST_TARGET]. */
fun classify(windows: List<WindowSnapshot>): ScreenState = classify(windows, TEST_TARGET)
