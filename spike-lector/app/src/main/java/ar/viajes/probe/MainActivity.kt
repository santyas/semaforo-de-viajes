package ar.viajes.probe

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.FileProvider
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        col.addView(TextView(this).apply {
            text = "Sonda ofertas (prueba)"
            textSize = 22f
            setPadding(0, 0, 0, pad)
        })
        status = TextView(this).apply { textSize = 15f }
        col.addView(status)
        col.addView(TextView(this).apply {
            textSize = 13f
            setPadding(0, pad, 0, pad)
            text = """
                Pasos:
                1) Si Android dice "Ajuste restringido", tocá "Info de la app" → menú ⋮ → "Permitir ajustes restringidos".
                2) Activá "Sonda ofertas (prueba)" en Accesibilidad.
                3) Usá la app de viajes normal. Cuando entra una oferta el globito SONDA se pone verde.
                   Si no se pone verde, tocá el globito para forzar la captura.
                4) Con 2–3 ofertas capturadas, tocá "Compartir capturas" y mandame el .zip.
                5) Anotá si el globito SONDA se seguía viendo encima de la tarjeta de la oferta.
            """.trimIndent()
        })
        fun button(label: String, action: () -> Unit) = col.addView(Button(this).apply {
            text = label
            setOnClickListener { action() }
        })
        button("Info de la app (ajustes restringidos)") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        button("Abrir Accesibilidad") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("Compartir capturas (.zip)") { share() }
        button("Borrar capturas") {
            Storage.capturesDir(this).listFiles()?.forEach { it.delete() }
            refresh()
        }
        val root = ScrollView(this).apply { addView(col) }
        // Android 15+ dibuja de borde a borde: dejamos lugar para las barras del sistema.
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val files = Storage.capturesDir(this).listFiles().orEmpty()
        val json = files.count { it.name.endsWith(".json") }
        val jpg = files.count { it.name.endsWith(".jpg") }
        status.text = buildString {
            append("Servicio: ").append(if (serviceEnabled()) "ACTIVO ✅" else "apagado ❌").append('\n')
            append("Capturas: $json (imágenes: $jpg)\n")
            append("App de viajes: ").append(targetVersion() ?: "no encontrado").append('\n')
            append("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        }
    }

    private fun serviceEnabled(): Boolean {
        val me = ComponentName(this, OfferProbeService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }

    private fun targetVersion(): String? = runCatching {
        packageManager.getPackageInfo(BuildConfig.TARGET_PACKAGE, 0).versionName
    }.getOrNull()

    private fun share() {
        val outDir = File(cacheDir, "export").apply { mkdirs() }
        val zip = File(outDir, "sonda-ofertas.zip")
        ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("info.txt"))
            z.write(status.text.toString().toByteArray())
            z.closeEntry()
            Storage.capturesDir(this).listFiles().orEmpty().sortedBy { it.name }.forEach { f ->
                z.putNextEntry(ZipEntry(f.name))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", zip)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Compartir capturas"))
    }
}
