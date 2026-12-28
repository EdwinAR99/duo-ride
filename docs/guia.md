# Guía de uso

[← Volver al README](../README.es.md)

- [Conectar el intercom](#conectar-el-intercom)
- [Instalar y actualizar](#instalar-y-actualizar)
- [Música](#música)
- [Modo domicilios](#modo-domicilios)
- [Ajustes](#ajustes)
- [Problemas frecuentes](#problemas-frecuentes)

## Conectar el intercom

1. [Instala la app](#instalar-y-actualizar) en los dos teléfonos. La primera vez, un recorrido explica cada función y pide los permisos. Se puede saltar.
2. En uno, pulsa **Crear intercom**. Aparece un QR.
3. En el otro, pulsa **Unirse** y escanéalo.
4. Cuando ponga **Conectado**, ya pueden hablar. Pueden bloquear los teléfonos.

No conectes un teléfono al punto de acceso del otro: la app crea su propia red. Deja el Wi-Fi encendido y el punto de acceso apagado en los dos.

El icono de información, arriba a la derecha, abre una guía de uso, también durante una sesión. Desde ella se puede repetir el recorrido.

**Silenciar** y **Terminar** también están en la notificación.

Si se pierde la conexión, la app reintenta sola durante 2 minutos y avisa con un tono. Mientras el anfitrión no termine la sesión, el invitado puede volver con **Reconectar con el último anfitrión**, sin escanear.

> [!TIP]
> Antes del primer viaje, excluye la app del [ahorro de batería](#la-app-se-cierra-sola). Es la causa más habitual de cortes con la pantalla apagada.

## Instalar y actualizar

Desde cada teléfono, descarga `duo-ride.apk` de la [última versión](https://github.com/EdwinAR99/duo-ride/releases/latest) y ábrelo. Android te pedirá permitir instalar apps desde el navegador.

Después, la app avisa en el inicio cuando hay una versión nueva. Tócalo para ver las novedades, descargarla e instalarla. La primera vez, Android pide permitir que Dúo Ride instale aplicaciones.

- Los dos teléfonos deben tener la misma versión. Si no, la app avisa al conectar.
- Si la descarga o la instalación falla, **Descargar desde GitHub** abre la página para hacerlo a mano. Instala el archivo encima, sin desinstalar la app.
- Si falta espacio, la app dice cuánto necesita y **Liberar espacio** abre el gestor de almacenamiento del teléfono.
- En **Ajustes > Ayuda y diagnóstico**, **Ver el proyecto en GitHub** abre la página del proyecto.
- No busca ni instala nada durante un intercom o con el modo domicilios activo.
- Los ajustes y el vínculo del modo domicilios, que hasta la 0.9.0 se llamaba "Modo trabajo", se conservan.

> [!IMPORTANT]
> Si tenías "Intercom Moto", el nombre anterior, desinstálala: para Android, Dúo Ride es otra app. Se pierden los ajustes y el vínculo del modo domicilios, solo esa vez.

## Música

Hay dos formas de compartirla, siempre con el intercom conectado:

| | Transmitir audio | Canciones del teléfono |
|---|---|---|
| **Para** | YouTube Music y otras apps | Archivos MP3, M4A... |
| **Internet** | Solo en el teléfono que transmite | No hace falta |
| **Si se corta el enlace** | Se detiene y vuelve sola | Sigue sonando |
| **Suena en los dos** | Con un pequeño retraso | A la vez |

Los botones de anterior, reproducir y siguiente funcionan desde cualquiera de los dos teléfonos. El volumen de la música es propio de cada uno. Con la app abierta y música sonando, las teclas de volumen cambian la voz y la música a la vez.

### Transmitir audio

Pulsa **Transmitir audio**, acepta el aviso de Android y pon música en tu app.

- Android pide permiso cada vez y habla de capturar la pantalla. La app solo usa el sonido, no la imagen.
- Se transmite todo el audio multimedia, también el de vídeos. No se transmiten llamadas ni notificaciones.
- Algunas apps o canciones no permiten la captura. Si no llega sonido, la app avisa.
- Transmite un solo teléfono a la vez.

### Canciones del teléfono

Pulsa **Canciones** y elige los archivos. La app los copia al otro teléfono y los reproduce en ambos.

- Hasta 50 archivos de 200 MB cada uno. Las copias se borran al terminar la sesión.
- En **Lista** se eligen o se quitan canciones.
- Una llamada pausa la música en los dos.

## Modo domicilios

Para repartidores con dos teléfonos: uno guardado, con la app de domicilios, y otro en el soporte con el mapa. Es un apartado distinto del intercom y no se usan a la vez.

**Al contrario que el intercom, necesita el punto de acceso encendido** en el teléfono de pedidos, con el de la moto conectado a él.

Una sola vez:

1. En el teléfono de pedidos, abre **Modo domicilios** y elige **Teléfono de pedidos**. Aparece un QR.
2. En el de la moto, elige **Teléfono de la moto** y escanéalo.

Cada día, pulsa **Activar modo domicilios** en el de la moto. En cada pedido:

1. En el teléfono de pedidos, haz una captura donde se vea la dirección, pulsa **Compartir** y elige **Enviar a la moto**. Cuando ponga **Enviado**, puedes bloquearlo.
2. En el de la moto, toca el aviso, comprueba la dirección y pulsa **Waze** o **Maps**.

- Elige la dirección siempre con la moto detenida.
- Reconoce direcciones colombianas, como "Cra 15 # 93-60". Con otras, elige una de las líneas leídas o escríbela.
- La captura no gasta datos móviles y se lee sin internet. Waze y Maps sí los usan.
- Se guardan las 10 últimas capturas hasta que apagas el modo.

## Ajustes

Se abren con el icono de arriba a la derecha y se recuerdan entre viajes. El volumen del compañero está a la vista; lo demás se agrupa en apartados, y cada fila muestra su valor actual. **Ayuda y diagnóstico** reúne el [diagnóstico](#hay-cortes-o-algo-falla-durante-un-viaje) y el enlace a GitHub.

| Apartado | Ajuste | Por defecto | Qué hace |
|---|---|---|---|
| | **Volumen del compañero** | 100 % | Cambia su voz del 10 % al 200 %, sin tocar la música. También está en la sesión. |
| Voz y micrófono | **Activación por voz** | Apagada | Transmite solo cuando hablas. Si el viento la activa, baja la sensibilidad; si corta tu voz, súbela. En la versión 0.8.0 no funciona: actualiza a la 0.8.1. |
| Audífonos | **Silenciar con los audífonos** | Apagado | El botón de reproducir o de llamada silencia tu micrófono, con un tono. Depende del modelo, y ese botón puede dejar de controlar la música. |
| Idioma | **Idioma** | Auto | Auto usa el idioma del teléfono, o inglés si no es español ni inglés. También puedes fijar español o inglés. Se puede cambiar durante una sesión, y cada teléfono puede usar el suyo. |
| Actualizaciones | **Buscar al abrir la app** | Encendido | Comprueba como máximo una vez al día si hay una versión nueva. También se puede buscar a mano. |

### Probar el micrófono

En **Ajustes > Voz y micrófono**, bajo la sensibilidad, pulsa **Probar micrófono** y habla. No hace falta una sesión. La barra muestra lo que capta tu micrófono:

- **Verde:** tu compañero te oiría.
- **Gris:** el micrófono capta sonido, pero no se envía.
- **Raya vertical:** el sonido que activa tu voz. Sube con el ruido de fondo y baja al aumentar la sensibilidad. Solo aparece con la activación por voz encendida.

Si hablas y la barra no pasa de la raya, sube la sensibilidad. Si la pasa el viento, bájala.

El sonido de la prueba no se guarda ni sale del teléfono. El micrófono se apaga al terminar la prueba, salir del apartado, cerrar los ajustes o apagar la pantalla. Con audífonos Bluetooth, la música puede oírse peor mientras dura.

Para ver la barra también en tu tarjeta durante el intercom, enciende ahí mismo **Mostrar el nivel durante la sesión**.

## Problemas frecuentes

### La app se cierra sola

Si la app muestra un aviso de batería, pulsa **Excluir del ahorro de batería**. Algunos fabricantes, además, cierran apps en segundo plano por su cuenta:

- **Samsung**: Ajustes > Batería > Límites de uso en segundo plano > quitar Dúo Ride de "Aplicaciones en suspensión" y "en suspensión profunda". En Ajustes > Aplicaciones > Dúo Ride > Batería, elegir **Sin restricciones**.
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Ajustes > Aplicaciones > Administrar aplicaciones > Dúo Ride > activar **Inicio automático**, y en Ahorro de batería elegir **Sin restricciones**. En la vista de apps recientes, mantener pulsada la app y tocar el **candado**.
- Otros fabricantes: ver <https://dontkillmyapp.com>.

### No se crea la red o no aparece el QR

- Apaga el **punto de acceso** móvil: muchos teléfonos no pueden mantenerlo junto con Wi-Fi Direct.
- Enciende el **Wi-Fi**, aunque no esté conectado a ninguna red.
- La app reintenta durante unos 30 segundos. Si se detiene, pulsa **Reintentar**.

### No encuentra el otro teléfono

- En Android 10 a 12, activa la **ubicación**. La app no la usa, pero el sistema la exige para Wi-Fi Direct.
- Si el anfitrión empezó una sesión nueva, escanea su nuevo QR.

### La música suena como una llamada

Muchos audífonos Bluetooth bajan la calidad mientras el micrófono está activo. Es un límite del perfil Bluetooth HFP, no de la app. Con teléfono y audífonos compatibles con **LE Audio**, la app lo usa automáticamente.

### La batería de los audífonos no aparece

Android no ofrece a las apps una forma oficial de leerla. Si no se puede, aparece "no disponible".

### Hay cortes o algo falla durante un viaje

La app anota cada sesión en un diagnóstico: conexiones y cortes con su hora, calidad de la red, audífonos en uso y nivel del micrófono. También anota por qué falló una actualización. Para enviarlo, abre **Ajustes > Ayuda y diagnóstico** y pulsa **Compartir diagnóstico**, si puedes en los dos teléfonos.

- Se guarda solo en el teléfono, ocupa 1 MB como máximo y descarta lo más antiguo.
- No contiene tu voz, claves, nombres de redes o dispositivos, direcciones IP ni direcciones de pedidos.
- No se envía a nadie si no lo compartes. **Borrar diagnóstico** lo vacía.
