package ar.viajes.semaforo.read

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.Product
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.service.TARGET_APP
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenReaderTest {
    private val reader = ScreenReader()

    private fun read(asset: String): Offer = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().context
        // Las capturas reales no están en el repo (pesadas y con datos de terceros): sin ellas, el test se saltea.
        assumeTrue("falta la captura $asset en androidTest/assets", asset in ctx.assets.list("").orEmpty())
        val bitmap = ctx.assets.open(asset).use(BitmapFactory::decodeStream)
        val lines = reader.recognize(bitmap)
        android.util.Log.i("OCR", "$asset\n" + lines.joinToString("\n") { "${it.top} ${it.left} ${it.text}" })
        // Las capturas son de la app real: se leen con la app configurada al compilar.
        val result = parseOffer(lines, TARGET_APP)
        assertTrue("$asset → $result\n${lines.joinToString("\n") { it.text }}", result is ParseResult.Ok)
        (result as ParseResult.Ok).offer
    }

    @Test fun recognizesPixel0() {
        val o = read("pixel-0.jpg")
        assertEquals(14980L, o.priceArs)
        assertEquals(5.00, o.rating!!, 1e-9)
        assertEquals(9, o.ratingCount)
        assertEquals(22.8, o.trip!!.km, 1e-9)
    }

    @Test fun recognizesPixel1() {
        val o = read("pixel-1.jpg")
        assertEquals(23208L, o.priceArs)
        assertEquals(Product.PRIORITY, o.product)
        assertEquals("Lomas de Zamora", o.trip?.place?.partido)
        assertTrue(o.longTripChip)
    }

    @Test fun recognizesTelB5705() {
        val o = read("telb-5705.jpg")
        assertEquals(5705L, o.priceArs)
        assertEquals(Dispatch.SHARED, o.dispatch)
        assertEquals(2115L, o.includedBonusArs)
    }
}
