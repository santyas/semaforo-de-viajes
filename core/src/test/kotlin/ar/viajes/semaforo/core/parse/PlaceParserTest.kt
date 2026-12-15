package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Jurisdiction
import ar.viajes.semaforo.core.model.Jurisdiction.CABA
import ar.viajes.semaforo.core.model.Jurisdiction.GBA
import ar.viajes.semaforo.core.model.names
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceParserTest {
    private fun check(raw: String, j: Jurisdiction, barrio: String?, locality: String?, partido: String?) {
        val p = parsePlace(raw)
        assertEquals(raw, p.raw)
        assertEquals(j, p.jurisdiction, raw)
        assertEquals(barrio, p.barrio, raw)
        assertEquals(locality, p.locality, raw)
        assertEquals(partido, p.partido, raw)
    }

    @Test fun cabaWithDash() {
        check("Campana, CABA - Villa Pueyrredón", CABA, "Villa Pueyrredón", null, null)
        check("Concordia 1530, CABA - Villa Devoto", CABA, "Villa Devoto", null, null)
        check("Cdad. de la Paz, CABA - Nuñez", CABA, "Nuñez", null, null)
    }

    @Test fun cabaUnderscoreFormat() = check("Maure 1270, BA_CABA_Colegiales", CABA, "Colegiales", null, null)

    @Test fun gbaLocalityAndPartido() {
        check("Junín 1120, Ciudad Madero, La Matanza", GBA, null, "Ciudad Madero", "La Matanza")
        check("Barrio Obrero, Lima y Salta, Ingeniero Budge, Lomas de Zamora", GBA, null, "Ingeniero Budge", "Lomas de Zamora")
        check("Lavalle 41, Tigre, Tigre", GBA, null, "Tigre", "Tigre")
        check("Av. Torcuato de Alvear, Don Torcuato, Tigre", GBA, null, "Don Torcuato", "Tigre")
        check("Lavalle 1840, Villa Ballester, San Martin", GBA, null, "Villa Ballester", "San Martin")
    }

    @Test fun namesListsKnownParts() =
        assertEquals(listOf("Ciudad Madero", "La Matanza"), parsePlace("Junín 1120, Ciudad Madero, La Matanza").names())

    @Test fun normalization() {
        assertEquals(normalizeName("Núñez"), normalizeName("Nuñez"))
        assertEquals("nunez", normalizeName(" NÚÑEZ "))
        assertEquals("caba colegiales", normalizeName("CABA_Colegiales"))
    }
}
