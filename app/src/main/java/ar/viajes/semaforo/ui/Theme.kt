package ar.viajes.semaforo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta de marca: lavanda, durazno y petróleo. Verde/amarillo/rojo quedan reservados al veredicto. */
object Brand {
    val Background = Color(0xFF0E0F0F)
    val Card = Color(0xFF1B1D1D)
    val Lavender = Color(0xFFA99BF5)
    val Peach = Color(0xFFF4C99A)
    val Petrol = Color(0xFF1F4E4A)
    val Text = Color(0xFFEDEDED)
    val Muted = Color(0xFF9E9E9E)
}

private val colors = darkColorScheme(
    primary = Brand.Lavender,
    onPrimary = Color(0xFF14112A),
    secondary = Brand.Peach,
    background = Brand.Background,
    surface = Brand.Card,
    onBackground = Brand.Text,
    onSurface = Brand.Text,
)

@Composable
fun SemaforoTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)

/** Tarjeta tipo "bento": radio grande, sin sombra. */
@Composable
fun BentoCard(modifier: Modifier = Modifier, color: Color = Brand.Card, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(28.dp))
            .padding(20.dp),
        content = content,
    )
}

/** Etiqueta en mayúsculas, estilo chip. */
@Composable
fun Chip(text: String, color: Color = Brand.Lavender) {
    Text(
        text.uppercase(),
        color = Color(0xFF14112A),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
fun BigNumber(text: String) = Text(text, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Brand.Text)
