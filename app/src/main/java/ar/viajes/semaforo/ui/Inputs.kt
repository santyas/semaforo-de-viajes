package ar.viajes.semaforo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import ar.viajes.semaforo.core.rules.arsDigits
import ar.viajes.semaforo.core.rules.formatArs
import ar.viajes.semaforo.core.rules.formatClock

/** Desplegable de solo lectura: no se puede elegir un valor inválido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceField(
    label: String,
    value: T,
    options: List<T>,
    display: (T) -> String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onChange: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = display(value),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(display(option)) },
                    onClick = { onChange(option); expanded = false },
                )
            }
        }
    }
}

/** Pesos: guarda solo dígitos y los muestra como "$ 18.000". */
@Composable
fun MoneyField(label: String, digits: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) =
    OutlinedTextField(
        value = digits,
        onValueChange = { onChange(arsDigits(it)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = ArsTransformation,
        modifier = modifier,
    )

private object ArsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        if (digits.isEmpty() || digits.any { !it.isDigit() }) return TransformedText(text, OffsetMapping.Identity)
        val shown = "$ " + formatArs(digits.toLong())
        // Posición en `shown` justo después de cada dígito original.
        val afterDigit = shown.indices.filter { shown[it].isDigit() }.map { it + 1 }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                if (offset == 0) 2 else afterDigit[(offset - 1).coerceAtMost(afterDigit.lastIndex)]

            override fun transformedToOriginal(offset: Int): Int =
                shown.take(offset).count { it.isDigit() }.coerceAtMost(digits.length)
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}

/** Hora: al tocar abre el reloj de Android (24 h). Con [clearable] se puede dejar sin hora. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockField(
    label: String,
    minuteOfDay: Int?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    clearable: Boolean = false,
    onChange: (Int?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = minuteOfDay?.let(::formatClock) ?: "",
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { open = true })
    }
    if (open) {
        val start = minuteOfDay ?: 0
        val state = rememberTimePickerState(initialHour = start / 60, initialMinute = start % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = { onChange(state.hour * 60 + state.minute); open = false }) { Text("Listo") }
            },
            dismissButton = {
                if (clearable && minuteOfDay != null) {
                    TextButton(onClick = { onChange(null); open = false }) { Text("Quitar") }
                } else {
                    TextButton(onClick = { open = false }) { Text("Cancelar") }
                }
            },
        )
    }
}
