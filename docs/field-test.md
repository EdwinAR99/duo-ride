# Pruebas de campo

Resultados de las pruebas que solo se pueden hacer con los teléfonos y en la moto. Cada sección corresponde a una tarea de [tasks.md](../openspec/changes/intercom-moto-local/tasks.md).

## Equipos

| | Teléfono (modelo, Android) | Audífonos (modelo) |
|---|---|---|
| Piloto | | |
| Copiloto | | |

## 0.1 Llamada de WhatsApp en marcha (antes de usar la app)

- Fecha / recorrido / velocidad:
- ¿Se entiende la voz con el viento? (1-5):
- Música en modo llamada (1-5, comentarios):
- Minutos hasta que se agotaron los audífonos (o % gastado en X min):

## 0.2 LE Audio

- Teléfono piloto: sí / no
- Teléfono copiloto: sí / no
- Audífonos piloto: sí / no
- Audífonos copiloto: sí / no

## 2.2 Banda del grupo Wi-Fi Direct

La app la muestra en la línea de detalle ("Wi-Fi 5 GHz" / "Wi-Fi 2.4 GHz").

- Banda obtenida:
- ¿Cortes audibles en los audífonos? (si es 2.4 GHz):

## 2.7 ¿Hizo falta LocalOnlyHotspot?

- Sí / no. Motivo:

## 3.2 Bitrate (DTX)

`adb logcat` o depuración con `RtcSession.fetchAudioBytes`:

- Hablando: ___ kbps
- En silencio: ___ kbps

## 3.8 Latencia boca-oído

- Método:
- Resultado (ms):

## 6.2 Prueba en ruta (≥ 1 h)

- Duración:
- Cortes y si se recuperaron solos:
- Batería teléfono piloto (inicio → fin):
- Batería teléfono copiloto (inicio → fin):
- Batería audífonos:
- Observaciones:
