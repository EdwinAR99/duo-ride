# Spec Delta

## Purpose

Permite usar la app en español o en inglés, siguiendo el idioma del teléfono o el que elija el usuario.

## ADDED Requirements

### Requirement: App en español e inglés
Todos los textos de la app, incluidos avisos, notificaciones, errores y descripciones para lectores de pantalla, SHALL estar en español y en inglés. En un mismo momento SHALL mostrarse en un solo idioma.

#### Scenario: Notificación
- **WHEN** la app está en inglés y hay una sesión activa
- **THEN** la notificación y sus botones están en inglés

#### Scenario: Texto largo
- **WHEN** la app está en cualquiera de los dos idiomas con la letra del teléfono al máximo
- **THEN** ningún texto necesario queda cortado y el botón de silenciar se ve sin desplazar

### Requirement: Idioma del teléfono por defecto
Mientras el usuario no elija otra cosa, la app SHALL usar el idioma del teléfono. Si no es español ni inglés, SHALL usar inglés.

#### Scenario: Teléfono en español
- **WHEN** el usuario con el teléfono en español actualiza desde una versión anterior
- **THEN** la app sigue en español

#### Scenario: Teléfono en otro idioma
- **WHEN** el teléfono está en francés
- **THEN** la app se muestra en inglés

### Requirement: Elegir el idioma
Los ajustes SHALL permitir elegir entre el idioma del teléfono, español e inglés. El cambio SHALL aplicarse al momento, conservarse al reiniciar y SHALL NOT interrumpir una sesión.

#### Scenario: Cambiar durante una sesión
- **WHEN** el usuario cambia el idioma con la sesión conectada
- **THEN** la pantalla y la notificación cambian de idioma y la voz no se corta

#### Scenario: Reabrir la app
- **WHEN** el usuario elige inglés, cierra la app y la abre de nuevo
- **THEN** la app sigue en inglés

#### Scenario: Ajustes de Android
- **WHEN** el usuario cambia el idioma de Dúo Ride en los ajustes de un teléfono con Android 13 o superior
- **THEN** la app usa ese idioma y sus ajustes lo muestran elegido

### Requirement: Teléfonos en idiomas distintos
Cada teléfono SHALL mostrar en su propio idioma los avisos que vienen del compañero. La diferencia de idioma o de versión SHALL NOT impedir la conexión.

#### Scenario: Error en una canción
- **WHEN** una canción falla en el teléfono del compañero, que está en español, y este teléfono está en inglés
- **THEN** este teléfono muestra el motivo en inglés

#### Scenario: Compañero con una versión anterior
- **WHEN** el compañero tiene la 0.8.1
- **THEN** ve los motivos en español, como hasta ahora, y todo lo demás funciona
