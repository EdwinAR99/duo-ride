# Design

## Context

Motivación en proposal.md - Why. Condiciones que marcan el diseño:

- El teléfono de trabajo comparte internet por su punto de acceso. Wi-Fi Direct puede chocar con él, así que `WifiDirectLink` no sirve aquí. Ambos teléfonos ya están en la misma red local.
- El usuario confirmó que la captura de su app de domicilios sale bien y que la dirección aparece escrita.
- `IntercomService`, `SessionStateMachine` y `PairingPayload` están hechos para una sesión de voz: micrófono, rol temporal y QR de Wi-Fi Direct con secreto de un solo uso.

```
  TRABAJO (punto de acceso)              MOTO (cliente)
  Compartir captura                      WorkService activo
        |                                      |
  abre el puerto  <--- intenta cada 2 s -------+
        |                                      |
        +-------- captura cifrada ------------>|
        |<------------- recibido --------------+
  cierra el puerto                       leer texto -> elegir -> Waze/Maps
```

Comprobado el 26 de diciembre de 2026 con los dos teléfonos: el de la moto (Android 16) conecta con el de trabajo (Redmi Note 15 5G, Android 17) por la puerta de enlace, y sin nadie escuchando el rechazo tarda entre 21 y 352 ms.

## Goals / Non-Goals

**Goals:**
- Que el teléfono de trabajo no necesite ningún servicio permanente y pueda bloquearse tras enviar.
- No modificar las clases de sesión, enlace ni voz del intercom.
- Lógica de protocolo, direcciones y enlaces en clases puras con tests.

**Non-Goals:**
- Un canal genérico para futuros usos, como la pantalla en vivo.
- Descubrir teléfonos en una red Wi-Fi cualquiera.

## Decisions

### D1. Paquete `work`, sin reutilizar la sesión del intercom
Pantallas `WorkActivity` (los dos roles) y `ShareActivity` (destino de Compartir), servicio `WorkService` y almacén `WorkStore`. Lo único que cambia en lo existente es el botón del inicio, la comprobación de un solo modo activo y la guía.
- **Alternativa**: otra implementación de `LocalLink`. Arrastraría el micrófono, los reintentos con límite y los avisos de voz.

### D2. El de la moto se conecta; el de trabajo escucha solo al enviar
La dirección del teléfono de trabajo es la puerta de enlace de la red Wi-Fi del otro, que se obtiene de `LinkProperties`. Así no se guarda ninguna IP, que puede cambiar cada vez que se enciende el punto de acceso. `WorkService` intenta conectar al puerto cada 2 s; sin envío pendiente, la conexión se rechaza enseguida. `ShareActivity` abre el puerto un máximo de 30 s y lo cierra al recibir la confirmación.
- El socket se asocia a la red Wi-Fi, para que no salga por los datos móviles si ese teléfono tiene SIM.
- Puerto 47322, distinto del 47321 del intercom.
- **Alternativa**: que escuche el de la moto. El de trabajo tendría que averiguar su IP con mDNS, menos fiable en puntos de acceso.
- **Alternativa**: Bluetooth. Exige otro emparejamiento y es más lento con imágenes.

### D3. QR y clave
El teléfono de trabajo genera una clave aleatoria de 256 bits y la muestra en un QR con etiqueta propia (`icm-work`), que `PairingPayload` rechaza y viceversa. La clave se guarda en el almacenamiento privado de cada teléfono; la app ya tiene `allowBackup="false"`. Generar otro QR sustituye la clave.

### D4. Protocolo cifrado
Una conexión por captura:
1. Trabajo envía versión y un número aleatorio; la moto responde con otro y con una prueba, cifrada, de que tiene la clave. Sin ella, la conexión se cierra.
2. Trabajo envía la imagen con AES-256-GCM. Los dos números aleatorios van como datos autenticados, así un envío antiguo no se puede repetir.
3. La moto la descifra y devuelve una confirmación, también cifrada y ligada a los mismos números.

"Enviado" solo aparece tras validar la confirmación. Un tercero sin la clave no recibe ni siquiera la imagen cifrada. Cada conexión se atiende por separado, con 5 s de espera entre lecturas, para que una ajena no bloquee a la legítima. Límite de 10 MB por envío, comprobado antes de reservar memoria.
- **Alternativa**: enviar el secreto en claro, como la señalización del intercom. Aquí la clave es permanente y otros aparatos pueden usar el punto de acceso.

### D5. Preparar la imagen
`ShareActivity` acepta `ACTION_SEND` con `image/*`, la decodifica y la vuelve a codificar en JPEG de calidad 90, con 2400 px como máximo en el lado largo. Esto valida el archivo, elimina metadatos y mantiene legible el texto. La pantalla queda abierta hasta terminar: no hace falta servicio.

### D6. Servicio en el teléfono de la moto
`WorkService` es un servicio en primer plano de tipo `connectedDevice`. Su requisito se cumple con `CHANGE_WIFI_STATE`, ya declarado.
- **Alternativa**: `dataSync`. Android 15 lo limita a 6 horas al día, menos que una jornada.

Al llegar una captura publica una notificación de prioridad alta. No abre la pantalla por sí solo: Android lo restringe desde segundo plano, y tapar el mapa en marcha sería peligroso.

### D7. Lectura del texto
ML Kit Text Recognition, alfabeto latino, con el modelo incluido en la app: funciona desde el primer uso y sin internet. Se ejecuta en el teléfono de la moto, donde se confirma el resultado.
- **Alternativa**: modelo descargado por Google Play. El APK pesa menos, pero puede no estar listo la primera vez.
- No envía la imagen ni el texto, pero sí métricas de uso y datos del dispositivo a Google. El README y la guía lo dicen.
- El APK de depuración pasa de 60 a 104 MB, porque lleva la biblioteca para cuatro tipos de procesador. Por decisión del usuario se quitan las de x86 (`abiFilters`): no funciona en emuladores x86. Sin ellas, el de depuración pesa unos 57 MB (compilación del 26-12-2026).
- Primera captura real de un pedido de la app de domicilios (26-12-2026): 1 de 1 direcciones leída bien, según el usuario. Falta probar más y en modo avión.

### D8. `AddressFinder`
Clase pura que recibe las líneas leídas y devuelve candidatas. Se asume el formato colombiano: tipo de vía (Calle, Cl, Carrera, Cra, Kr, Avenida, Av, Diagonal, Dg, Transversal, Tv, Circular) seguido de número, `#` o `No.`, y placa. Admite letras, "Bis", puntos cardinales, espacios irregulares y direcciones partidas en dos líneas. No corrige dígitos dudosos: eso lo hace el usuario.

En cualquier otro formato se ofrecen todas las líneas leídas, así que el modo sigue siendo útil.

### D9. Abrir la navegación
Enlaces públicos, con el paquete de cada app fijado y el texto codificado:
- Waze: `https://waze.com/ul?q=<dirección>&navigate=yes`
- Maps: `https://www.google.com/maps/dir/?api=1&destination=<dirección>&dir_action=navigate`

Comprobado en Ibagué: los dos empiezan a navegar solos. Con `travelmode=two-wheeler`, Maps no ofrece el modo moto allí y se queda en la vista de la ruta, así que no se usa. Los dos paquetes se declaran en `<queries>` para saber si están instalados.

### D10. Recientes
Archivos en el almacenamiento privado, con un índice de máximo 10. Se borran al apagar el modo y, si quedó algo de un cierre inesperado, al abrir la app con el modo apagado.

### D11. Rediseño
El usuario eligió, sobre muestras, "Señal" para el tema claro y "Nocturno" para el oscuro.
- Colores, esquinas y letra viven en recursos (`colors`, `dimens` y `font`, con su variante `-night`); los diseños no fijan valores. Se deja de usar Material You: los colores dependían del fondo de pantalla.
- Letra: Overpass de día y Barlow Semi Condensed de noche, incluidas en la app con su licencia OFL.
- La cabecera del inicio llega hasta el borde de la pantalla y su color indica el estado, junto con el texto y el icono.
- Las pantallas se revisaron dibujándolas en el PC con Robolectric, en un montaje temporal fuera del repositorio. No sustituye la revisión en un teléfono.

## Risks / Trade-offs

- [El punto de acceso bloquea conexiones hacia el teléfono que lo comparte] → La tarea 1.1 lo comprueba en los teléfonos reales. Si falla, se para y se revisa D2.
- [El fabricante cierra `WorkService`] → Se reutilizan el aviso y la exclusión del ahorro de batería existentes.
- [Dirección ambigua o en otra ciudad] → Se ve y se puede corregir antes de abrir, y la app de navegación muestra el destino.
- [Lectura errónea de un dígito] → La captura queda visible junto a la dirección para compararlas.
- [Intentar conectar cada 2 s gasta batería] → Solo ocurre en el teléfono de la moto, con el modo activo y Wi-Fi conectado. Se mide en la prueba final.
- [Datos de clientes en las capturas] → Cifrado, almacenamiento privado y borrado. La captura original sigue en la galería del teléfono de trabajo; la guía lo avisa.
- [Distracción al conducir] → Nada se abre solo y la guía pide usarlo con la moto detenida.

## Migration Plan

Se publica como 0.7.0. No hay datos que migrar y el protocolo del intercom no cambia. Para volver atrás, basta con instalar la versión anterior; el modo trabajo desaparece.
