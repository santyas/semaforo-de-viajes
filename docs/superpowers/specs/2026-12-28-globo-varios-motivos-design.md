# Globo con varios motivos

**Para qué:** decidir de un vistazo cuando una oferta es roja por un motivo que a veces se acepta (por
ejemplo, pasajero nuevo) pero el resto conviene o no. Hoy el globo achicado muestra un solo motivo y los
números en blanco; los demás motivos se ven recién al tocarlo, y manejando no conviene tocar.

## Diseño

```
Pasajero nuevo · 14 · ★5,00     ← motivo principal, en el color del semáforo
650/km · 14.200/h               ← cada número en su color
Zona a evitar (destino)         ← hasta 2 motivos más, cada uno en su color
+1 más                          ← el resto se ve al tocar
```

- **Números:** rojo si no llega al mínimo de la franja, amarillo si está justo, verde si llega cómodo.
  Sin color si falta el dato. Si la lectura es dudosa, ningún número se pinta de verde.
- **Motivos:** primero los rojos y después los amarillos, por prioridad. `$/km` y `$/h` no ocupan un
  renglón extra ni suman a "+N más", porque ya los dice el color del número.
- **Datos en el motivo:** el del pasajero lleva la cantidad de viajes y el puntaje; el de viaje largo, los km.
- **Expandido:** números, todos los demás motivos, puntaje del pasajero (si no está en su motivo), paradas,
  tarifa dinámica, destino preferido y reoferta. No repite el título ni lo que ya dice la tarjeta al lado
  ("Me interesa", "Verificado").

**No cambia:** el color general (un solo rojo da rojo), las reglas ni la prioridad de los motivos.

## Alternativas descartadas

- **Listar todos los motivos como texto:** el globo taparía la oferta y repetiría lo que dice el color.
- **Dejarlo en el toque:** ya existe, pero obliga a tocar mientras se maneja.
