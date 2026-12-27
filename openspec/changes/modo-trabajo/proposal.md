# Proposal

## Why

Un repartidor usa dos teléfonos: uno guardado, con la app de domicilios, y otro en el soporte de la moto, que recibe internet del punto de acceso del primero. La app de domicilios solo muestra su propio mapa, así que en cada pedido hay que leer la dirección en un teléfono y escribirla a mano en Waze o Google Maps en el otro.

## What Changes

- **Apartado nuevo, "Modo trabajo"**, separado del intercom. Cada teléfono se configura una vez como "de trabajo" o "de la moto" y se vinculan con un QR.
- **Enviar una captura**: en el teléfono de trabajo se comparte la captura con Intercom Moto y llega al de la moto por el punto de acceso, sin gastar datos móviles.
- **Leer la dirección**: el teléfono de la moto muestra la captura y las direcciones encontradas. El usuario elige una y puede corregirla.
- **Abrir la navegación**: botones grandes para llevar esa dirección a Waze o Google Maps.
- **Recientes**: las últimas capturas quedan en el teléfono de la moto mientras el modo esté activo.
- **Guía y README**: una sección sobre el modo trabajo.

- **Rediseño de toda la app**, pedido por el usuario: colores y letra propios, con un tema de día ("Señal") y otro de noche ("Nocturno").

Las funciones del intercom, la música y su emparejamiento no cambian.

**Fuera de alcance:**
- Duplicar la pantalla en vivo. Sería otra etapa si la captura no basta.
- Controlar la app de domicilios, leerla con permisos de accesibilidad o detectar capturas sin compartirlas.
- CarPlay o Android Auto.
- Usar el intercom y el modo trabajo a la vez.
- Funcionar sin que un teléfono use el punto de acceso del otro.

## Capabilities

### New Capabilities
- `companion-link`: vínculo permanente y privado entre el teléfono de trabajo y el de la moto sobre el punto de acceso.
- `destination-handoff`: envío de una captura, lectura de la dirección y apertura en la app de navegación.

### Modified Capabilities
- `user-guide`: la guía explica el modo trabajo.
- `intercom-ui`: identidad visual propia de día y de noche, y uso con letra grande.

## Impact

- Código: paquete nuevo `work` con sus pantallas y un servicio en primer plano; un botón en el inicio; textos, guía y README.
- Dependencia nueva: ML Kit para leer texto, incluido en la app. Funciona sin internet y sin costo, aumenta el tamaño del APK y envía a Google métricas de uso, no las capturas.
- Manifiesto: permiso `FOREGROUND_SERVICE_CONNECTED_DEVICE` y una entrada en el menú Compartir para imágenes. Ningún permiso nuevo que el usuario deba aceptar.
- Protocolo del intercom: sin cambios.
- Privacidad: las capturas pueden tener datos de clientes. Van cifradas entre los dos teléfonos y se borran al apagar el modo. La dirección elegida sí se entrega a Waze o Google Maps.
- Riesgo principal: que algún teléfono no acepte conexiones de quien usa su punto de acceso. Se comprueba antes de construir el resto.
- Sin confirmar: qué dicen las reglas de la app de domicilios sobre herramientas de este tipo.
