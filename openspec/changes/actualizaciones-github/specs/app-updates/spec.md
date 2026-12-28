# Spec Delta

## Purpose

Mantiene al día la app en cada teléfono, avisando de las versiones nuevas e instalándolas cuando el usuario lo decide, sin interrumpir un viaje ni una jornada.

## ADDED Requirements

### Requirement: Comprobación automática
Al abrir la app sin un intercom ni el modo domicilios activos, el sistema SHALL comprobar si hay una versión publicada más nueva, como máximo una vez cada 24 horas. Un fallo de esta comprobación SHALL NOT mostrar ningún error ni retrasar el uso de la app.

#### Scenario: Hay una versión nueva
- **WHEN** el usuario abre la app y hay publicada una versión más nueva que la instalada
- **THEN** la pantalla de inicio muestra un aviso con el número de la versión nueva

#### Scenario: App al día
- **WHEN** la versión instalada es igual o más nueva que la publicada
- **THEN** no aparece ningún aviso

#### Scenario: Sin internet
- **WHEN** el usuario abre la app sin conexión a internet
- **THEN** la app funciona igual y no muestra ningún error

### Requirement: Control de la comprobación
Los ajustes SHALL mostrar la versión instalada, un botón para buscar actualizaciones y un interruptor para la comprobación automática, encendido por defecto. La búsqueda manual SHALL informar siempre del resultado.

#### Scenario: Búsqueda manual sin novedades
- **WHEN** el usuario busca actualizaciones y ya tiene la última versión
- **THEN** los ajustes indican que la app está al día

#### Scenario: Búsqueda manual fallida
- **WHEN** el usuario busca actualizaciones y no se puede consultar GitHub
- **THEN** los ajustes indican que no se pudo comprobar y permiten repetirlo

#### Scenario: Comprobación apagada
- **WHEN** el usuario apaga la comprobación automática y vuelve a abrir la app
- **THEN** la app no consulta GitHub hasta que el usuario lo pida

### Requirement: Descarga decidida por el usuario
Antes de descargar, el sistema SHALL mostrar las novedades y el tamaño de la versión nueva. SHALL NOT descargarla hasta que el usuario lo pida, y durante la descarga SHALL mostrar el avance y permitir cancelarla.

#### Scenario: Ver antes de descargar
- **WHEN** el usuario toca el aviso de versión nueva
- **THEN** ve el número de versión, las novedades y el tamaño, y no se ha descargado nada

#### Scenario: Conexión perdida
- **WHEN** la conexión se pierde durante la descarga
- **THEN** la descarga continúa al volver la conexión o se informa del fallo y se ofrece reintentar

#### Scenario: Sin espacio
- **WHEN** no hay espacio suficiente en el teléfono
- **THEN** se informa de que falta espacio y la versión instalada sigue funcionando

### Requirement: Instalación confirmada
Al terminar la descarga, el sistema SHALL comprobar que el archivo es el publicado y pedir a Android que lo instale, con la confirmación del usuario. SHALL avisar antes de que la app se cerrará. La actualización SHALL conservar los ajustes y el vínculo del modo domicilios.

#### Scenario: Actualización correcta
- **WHEN** el usuario confirma la instalación
- **THEN** al abrir la app de nuevo tiene la versión nueva, con sus ajustes y su vínculo, y sin aviso de actualización

#### Scenario: Primera vez
- **WHEN** Android aún no permite a la app instalar actualizaciones
- **THEN** se explica por qué hace falta y se abre el ajuste de Android, y al volver con el permiso concedido se puede continuar sin repetir la descarga

#### Scenario: Archivo alterado o incompleto
- **WHEN** el archivo descargado no coincide con el publicado
- **THEN** no se instala, se borra y se ofrece descargarlo otra vez

#### Scenario: Instalación cancelada
- **WHEN** el usuario rechaza la confirmación de Android
- **THEN** la app sigue en la versión actual y permite instalar más tarde

### Requirement: Sin interrumpir el uso
Con un intercom o el modo domicilios activos, el sistema SHALL NOT buscar versiones, iniciar descargas ni instalar. Una descarga ya iniciada puede terminar, pero SHALL NOT instalarse hasta que ambos estén apagados y el usuario lo pida.

#### Scenario: Intercom activo
- **WHEN** el usuario abre los ajustes durante un intercom
- **THEN** la búsqueda está desactivada y se indica que hay que terminar antes la sesión

#### Scenario: La descarga termina durante una sesión
- **WHEN** el usuario crea un intercom con una descarga en curso y esta termina
- **THEN** la voz no se corta, y la instalación se ofrece al terminar la sesión

### Requirement: Aviso de versiones distintas
Al conectar el intercom, si los dos teléfonos tienen versiones distintas, el sistema SHALL avisar e indicar cuál conviene actualizar. El aviso SHALL NOT impedir la conexión.

#### Scenario: Compañero más nuevo
- **WHEN** el intercom conecta y el compañero tiene una versión más nueva
- **THEN** la pantalla indica que conviene actualizar este teléfono al terminar la sesión, y la voz funciona

#### Scenario: Compañero que no informa de su versión
- **WHEN** el intercom conecta con una versión anterior a la 0.8.0
- **THEN** la pantalla indica que el otro teléfono necesita actualizarse, y la voz funciona

#### Scenario: Misma versión
- **WHEN** los dos teléfonos tienen la misma versión
- **THEN** no aparece ningún aviso
