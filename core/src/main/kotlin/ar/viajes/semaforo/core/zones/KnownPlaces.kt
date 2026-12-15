package ar.viajes.semaforo.core.zones

import ar.viajes.semaforo.core.parse.normalizeName

val CABA_BARRIOS: List<String> = listOf(
    "Agronomía", "Almagro", "Balvanera", "Barracas", "Belgrano", "Boedo", "Caballito", "Chacarita",
    "Coghlan", "Colegiales", "Constitución", "Flores", "Floresta", "La Boca", "La Paternal", "Liniers",
    "Mataderos", "Monte Castro", "Monserrat", "Nueva Pompeya", "Núñez", "Palermo", "Parque Avellaneda",
    "Parque Chacabuco", "Parque Chas", "Parque Patricios", "Puerto Madero", "Recoleta", "Retiro",
    "Saavedra", "San Cristóbal", "San Nicolás", "San Telmo", "Vélez Sársfield", "Versalles",
    "Villa Crespo", "Villa del Parque", "Villa Devoto", "Villa General Mitre", "Villa Lugano",
    "Villa Luro", "Villa Ortúzar", "Villa Pueyrredón", "Villa Real", "Villa Riachuelo",
    "Villa Santa Rita", "Villa Soldati", "Villa Urquiza",
)

val GBA_PARTIDOS: List<String> = listOf(
    "Almirante Brown", "Avellaneda", "Berazategui", "Esteban Echeverría", "Ezeiza", "Florencio Varela",
    "General San Martín", "Hurlingham", "Ituzaingó", "José C. Paz", "La Matanza", "Lanús",
    "Lomas de Zamora", "Malvinas Argentinas", "Merlo", "Moreno", "Morón", "Quilmes", "San Fernando",
    "San Isidro", "San Miguel", "Tigre", "Tres de Febrero", "Vicente López",
)

/** Partidos del AMBA fuera del conurbano, para reconocer destinos (no cuentan en GBA_PARTIDOS). */
val OUTER_PARTIDOS: List<String> = listOf(
    "Pilar", "Escobar", "Exaltación de la Cruz", "Campana", "Zárate", "Luján", "General Rodríguez",
    "Marcos Paz", "Cañuelas", "San Vicente", "Presidente Perón", "La Plata", "Ensenada", "Berisso",
)

private val KNOWN: Set<String> by lazy { (CABA_BARRIOS + GBA_PARTIDOS + OUTER_PARTIDOS).map(::canonicalPlace).toSet() }

/** Si el nombre es un barrio o partido conocido (para saber si la dirección se leyó bien). */
fun isKnownPlace(name: String): Boolean = canonicalPlace(name) in KNOWN

/** Nombres que la app de viajes muestra distinto del nombre oficial. */
private val ALIASES: Map<String, String> = mapOf(
    "san martin" to "general san martin",
    "montserrat" to "monserrat",
)

/** Nombre normalizado y unificado, para comparar zonas con lo que dice la tarjeta. */
fun canonicalPlace(name: String): String = normalizeName(name).let { ALIASES[it] ?: it }

/** Sugerencias para el buscador de zonas: primero los que empiezan con el texto, luego los que lo contienen. */
fun suggestPlaces(query: String): List<String> {
    val q = normalizeName(query)
    if (q.isEmpty()) return emptyList()
    val all = CABA_BARRIOS + GBA_PARTIDOS + OUTER_PARTIDOS
    val starts = all.filter { normalizeName(it).startsWith(q) }
    val wordStarts = all.filter { n -> n !in starts && normalizeName(n).split(' ').any { it.startsWith(q) } }
    val contains = all.filter { it !in starts && it !in wordStarts && q in normalizeName(it) }
    return starts + wordStarts + contains
}
