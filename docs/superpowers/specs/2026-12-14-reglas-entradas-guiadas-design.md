# Reglas: entradas guiadas en vez de texto libre

## Por qué
Cargar los parámetros a mano generaba dudas sobre el formato (coma o punto, "HH:MM", puntajes) y el botón
quedaba en "Revisá los valores" sin decir qué fallaba. Cada campo pasa a aceptar solo valores válidos.

## Qué cambia
| Campo | Entrada |
|---|---|
| Recogida máx. km | desplegable 0,5–6 cada 0,5 |
| Recogida máx. min | desplegable 1–20 |
| Viaje largo (km) | desplegable "Sin límite", 10, 15, 20, 25, 30, 40, 50 |
| Desde de cada franja | reloj de Android (TimePicker, 24 h) |
| Desde/Hasta de una zona | reloj de Android, con opción de quitar el horario |
| $/km, $/h, monto mínimo | solo dígitos, se muestra "$ 18.000" mientras se escribe |
| Puntaje mín. | desplegable 4,50–5,00 cada 0,05, mostrado "★ 4,80" |
| Viajes mín. | desplegable 0, 5, 10, 20, 30, 50, 100 |
| Margen amarillo | desplegable 0, 5, 10, 15, 20, 25 % |

- Un valor guardado que no esté en la lista se agrega a las opciones (no se pierde).
- La primera configuración usa los mismos campos de plata.

## Enfoques considerados
- **Desplegables + reloj + campo de plata con formato** (elegido): imposible cargar un valor inválido, rápido con el pulgar.
- Deslizadores: imprecisos para montos y lentos para elegir 4,85 exacto.
- Mantener texto libre con validación por campo: sigue pidiendo tipear formatos.

## Fuera de alcance
El modelo `RuleConfig` y su JSON no cambian.

## Decisiones mías (corregibles)
Rangos de km, viajes y margen; "Sin límite" como primera opción de viaje largo.
