# Design

## Context

El README es público y ya enlaza a `docs/guia.md` y `docs/desarrollo.md`. Un teléfono con la 0.8.0 está disponible por `adb`; el segundo depende del usuario. Motivación en proposal.md, "Why".

## Goals / Non-Goals

**Goals:**
- Que se entienda qué hace la app sin instalarla.
- Que ninguna imagen publicada contenga datos personales ni secretos.

**Non-Goals:**
- Vídeos, capturas en varios idiomas o una página web.
- Simular pantallas: si falta una captura real, se deja fuera.

## Decisions

### D1. Capturas reales de la versión publicada
Se toman con `adb exec-out screencap -p` de `com.duoride.app`, todas con el mismo tema. No se instala nada ni se cambian ajustes del teléfono; la navegación por la app se acuerda antes con el usuario, porque crear un intercom o activar el modo trabajo inicia un servicio.
- **Alternativa**: maquetas o un emulador. No enseñarían la app real y el emulador no tiene Wi-Fi Direct.

### D2. Privacidad antes de entrar al repositorio
Los originales se guardan fuera del repositorio. Se recorta la barra de estado, se tapa por completo el QR (lleva el secreto de la sesión) y el modo trabajo usa una dirección inventada en una imagen creada para esto. Se comprueba cada imagen a tamaño completo, y el usuario las aprueba antes del commit: el historial público conserva lo que se suba.

### D3. Presentación
Una galería en tabla, con tres capturas por fila, el mismo ancho, una leyenda corta y texto alternativo. Las imágenes van en `docs/capturas/`, reducidas a unos 540 px de ancho. La tabla de características, los requisitos y la instalación se conservan.
- **Alternativa**: un único montaje. Se vería mal en el móvil y habría que rehacerlo con cada cambio.

### D4. Licencia MIT
Es corta, GitHub la reconoce y permite reutilizar el código conservando el aviso de autoría. `LICENSE` lleva el texto estándar sin cambios, "2026 Edwin Adrada Ruiz". Las excepciones se explican en el README: las letras siguen bajo SIL OFL y las dependencias, como ML Kit, bajo sus propios términos.
- **Apache-2.0**: añade una concesión de patentes, pero es más larga.
- **GPL-3.0**: obliga a compartir los derivados, pero plantea problemas al distribuir un APK con ML Kit, que no es libre.

## Risks / Trade-offs

- [La licencia no se puede retirar a quien ya recibió el código] → El usuario confirma el texto y el titular antes de publicarla.
- [Una imagen filtra un dato] → D2: recorte, tapado y aprobación del usuario.
- [Las capturas envejecen] → Nombres de archivo estables, para sustituirlas sin tocar el README.
- [No está el segundo teléfono] → El resto se completa y esas dos capturas quedan pendientes.
