package ar.viajes.semaforo.core.model

enum class Jurisdiction { CABA, GBA, UNKNOWN }

/** Lugar tal como lo muestra la tarjeta, con barrio (CABA) o localidad/partido (conurbano). */
data class Place(
    val raw: String,
    val jurisdiction: Jurisdiction,
    val barrio: String?,
    val locality: String?,
    val partido: String?,
)

fun Place.names(): List<String> = listOfNotNull(barrio, locality, partido)
