# Design

## Context

Ver `proposal.md` para el porqué. Los ajustes son un único panel inferior (`SettingsSheet`) que se abre desde el inicio y desde la sesión. Cambiar el idioma recrea la actividad, y el micrófono de prueba se apaga en `onStop`. El nombre "trabajo" también está en el paquete `work/`, las preferencias y los identificadores de texto.

## Goals / Non-Goals

**Goals:** llegar a cualquier ajuste con dos toques y ver su valor sin entrar; no tocar nada que un teléfono con la 0.9.0 necesite para entenderse con la 0.9.1.

**Non-Goals:** cambiar qué ajustes hay, cómo se guardan o cómo se aplican.

## Decisions

### D1. Solo cambian los textos visibles
El paquete `work/`, los identificadores `work_*`, las preferencias, el puerto, el protocolo y el contenido del QR se quedan como están. Renombrarlos no aporta nada al usuario y podría romper los vínculos existentes.

El canal de notificación conserva su identificador, así que Android mantiene lo que el usuario haya configurado y solo actualiza el nombre.

### D2. Nombres

| Antes | Español | Inglés |
|---|---|---|
| Modo trabajo | Modo domicilios | Delivery mode |
| Teléfono de trabajo | Teléfono de pedidos | Orders phone |
| Teléfono de la moto | sin cambios | Bike phone |

"Modo domi" es más corto, pero solo se entiende en Colombia.

### D3. Apartados dentro del mismo panel
La lista y los cinco apartados viven en el panel actual, y se muestra uno cada vez con su título y un botón de volver. Atrás vuelve a la lista; desde la lista, cierra. Deslizar hacia abajo cierra siempre.

Se descartó una pantalla aparte porque taparía la sesión al ajustar el volumen o la sensibilidad en marcha, y los apartados desplegables porque la lista volvería a crecer al abrirlos.

El apartado abierto se guarda en el estado del panel. Sin eso, cambiar el idioma o girar el teléfono devolvería a la lista.

### D4. Contenido de cada apartado

| Fila | Valor que muestra | Contenido |
|---|---|---|
| Volumen del compañero | 100 % | Deslizador, a la vista |
| Voz y micrófono | Siempre abierto, o Por voz y la sensibilidad | Activación por voz, sensibilidad, probar micrófono, mostrar nivel |
| Audífonos | Botón de silenciar: sí o no | Silenciar con los audífonos |
| Idioma | Auto, Español o English | Selector |
| Actualizaciones | Versión instalada, o la nueva disponible | Buscar al abrir, buscar ahora |
| Ayuda y diagnóstico | Compartir, borrar, GitHub | Diagnóstico y página del proyecto |

El valor de cada fila sale de una función sin Android que devuelve `UiText`, para probarla en la JVM. La fila de Actualizaciones usa lo que la app ya sabe: abrir los ajustes no busca versiones.

### D5. El micrófono se apaga al salir del apartado
Volver a la lista termina la prueba igual que cerrar el panel. Así no queda el micrófono abierto sin que se vea la barra.

### D6. README principal en inglés
`README.md` será la versión completa en inglés y `README.es.md` la española, con el mismo contenido. `README.en.md` se elimina para no mantener tres. `docs/` sigue en español: sus enlaces de vuelta apuntan a `README.es.md`, y el README en inglés avisa de que la guía está en español.

Con las características retiradas quedan cuatro: voz, música, uso en moto y modo domicilios. La información útil no se pierde: cómo actualizar sigue en Instalación y en la guía. Los pies de las capturas tampoco repiten lo retirado.

### D7. Capturas
Las capturas en inglés van en `docs/capturas/en/` y las usa `README.md`. Inicio, QR, modo domicilios y ajustes se hacen con un teléfono. Sesión y música necesitan los dos; mientras no se hagan, se usan las actuales en español. En `docs/capturas/` se renuevan las que cambian: inicio, `modo-domicilios.png` y ajustes. El usuario aprueba cada imagen antes de publicarla, y el QR no puede ser de una sesión activa.

### D8. Repositorio
- Descripción: "Motorcycle intercom for two Android phones: voice and music over Wi-Fi Direct, no internet needed. Includes a delivery mode for couriers."
- Temas: `android`, `intercom`, `motorcycle`, `wifi-direct`, `webrtc`, `kotlin`.

Se cambian al publicar el README, con aprobación del usuario.

## Risks / Trade-offs

- [Quien ya usa la app no encuentra un ajuste] → Las filas muestran el valor, y las novedades de la versión lo explican.
- [Un teléfono dice "Modo trabajo" y el otro "Modo domicilios" hasta actualizar los dos] → Funcionan juntos, y las novedades indican el nombre anterior.
- [Los enlaces a `README.en.md` o a `docs/guia.md#modo-trabajo` dejan de llevar al sitio] → Se corrigen todos los del repositorio. Los externos a la guía siguen abriendo el documento.
- [Los dos README se separan con el tiempo] → Mismo orden de secciones, y se revisan juntos en cada versión.
