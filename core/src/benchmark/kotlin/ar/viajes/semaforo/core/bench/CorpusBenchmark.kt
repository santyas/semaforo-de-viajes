package ar.viajes.semaforo.core.bench

import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.OcrLine
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.TargetApp
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.core.rules.NamedZone
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.Schedule
import ar.viajes.semaforo.core.rules.ZoneCategory
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.evaluate
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.BenchmarkMode
import kotlinx.benchmark.Blackhole
import kotlinx.benchmark.Mode
import kotlinx.benchmark.OutputTimeUnit
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State

/**
 * Parseo y reglas sobre todas las lecturas reales de ML Kit del corpus de tests (ocr-corpus y ocr-real).
 * Cada operación procesa el corpus completo: para el costo por lectura, dividir por [reads].
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
open class CorpusBenchmark {
    private val target = TargetApp("com.example.driver", "Acme")
    private lateinit var reads: List<List<OcrLine>>
    private lateinit var offers: List<Pair<Offer, Set<Field>>>

    // Una config realista: franjas, límites y algunas zonas, para que las reglas recorran todo.
    private val config = RuleConfig(
        bands = defaultBands(minArsPerKm = 900, minArsPerHour = 20000),
        zones = listOf(
            NamedZone("Núñez", ZoneCategory.PREFERRED),
            NamedZone("Vicente López", ZoneCategory.PREFERRED),
            NamedZone("La Matanza", ZoneCategory.AVOID),
            NamedZone("Quilmes", ZoneCategory.AVOID, Schedule(1320, 360))
        )
    )

    @Setup
    fun load() {
        reads = listOf("/ocr-corpus", "/ocr-real").flatMap { dir ->
            val folder = File(checkNotNull(javaClass.getResource(dir)) { "falta $dir" }.toURI())
            folder.listFiles()!!.sortedBy { it.name }.map(::readOcr)
        }
        offers = reads.mapNotNull { lines ->
            val ok = parseOffer(lines, target) as? ParseResult.Ok
            ok?.let { it.offer to it.unreadable }
        }
        check(reads.size >= 90 && offers.size >= 80) {
            "corpus incompleto: ${reads.size} lecturas, ${offers.size} ofertas"
        }
    }

    @Benchmark
    fun parseCorpus(bh: Blackhole) {
        for (lines in reads) bh.consume(parseOffer(lines, target))
    }

    @Benchmark
    fun evaluateCorpus(bh: Blackhole) {
        for ((offer, unreadable) in offers) bh.consume(evaluate(offer, unreadable, config, minuteOfDay = 14 * 60))
    }

    private fun readOcr(f: File) = f.readLines().filter { it.isNotBlank() }.map {
        val (top, left, text) = it.split(" ", limit = 3)
        OcrLine(text, top.toInt(), left.toInt())
    }
}
