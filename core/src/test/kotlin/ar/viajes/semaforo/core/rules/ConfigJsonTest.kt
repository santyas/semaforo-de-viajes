package ar.viajes.semaforo.core.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigJsonTest {
    @Test fun roundTrip() {
        val c = RuleConfig(
            bands = listOf(Band("Madrugada", 0, 2500, 30000), Band("Día", 360, 1800, 22000), Band("Noche", 1200, 2200, 26000)),
            maxTripKm = 25.0,
            minFareArs = null,
            zones = listOf(NamedZone("Tigre", ZoneCategory.AVOID), NamedZone("Núñez", ZoneCategory.PREFERRED, Schedule(1320, 360))),
            originMustBePreferred = true,
        )
        assertEquals(c, ruleConfigFromJson(c.toJson()))
    }
}
