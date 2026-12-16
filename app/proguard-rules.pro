# Reglas de R8 propias del proyecto.
#
# No hace falta ninguna para que la app funcione: el servicio de accesibilidad y la actividad se conservan
# por el manifiesto, y ML Kit, kotlinx.serialization (RuleConfig se serializa con el serializer generado,
# sin reflexión), coroutines y Compose traen sus reglas dentro de sus librerías.

# Nombres de archivo y números de línea en los stack traces, para poder leer un error de la versión release.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
