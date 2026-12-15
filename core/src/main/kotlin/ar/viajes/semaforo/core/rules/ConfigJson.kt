package ar.viajes.semaforo.core.rules

import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun RuleConfig.toJson(): String = json.encodeToString(RuleConfig.serializer(), this)

fun ruleConfigFromJson(s: String): RuleConfig = json.decodeFromString(RuleConfig.serializer(), s)
