# TetrisJACP 1.2.0

Implementación en Web/PWA y Android, sin cambios en `PuntajeStorage.js`, las entidades de Room, `AppDatabase` ni sus migraciones. No se hicieron commits, push, publicaciones ni instalaciones en dispositivos.

## Reglas compartidas

- Nivel: `floor(lineasTotales / 10) + 1`.
- Caída: `max(140, round(1000 * 0.86^(nivel - 1)))` ms; nivel 1: 1000 ms, nivel 2: 860 ms, nivel 6: 470 ms.
- Gracia de fijación: 500 ms de juego activo desde el contacto. Movimiento/rotación efectivos en el suelo reinician la gracia hasta 12 veces por pieza. Una rotación sin cambio de posición no consume reinicios. Pausar o pasar a segundo plano congela el tiempo. Caída rápida fija inmediatamente.
- Cada tablero tiene su propia bolsa Fisher-Yates de siete piezas; reiniciar partida descarta la bolsa anterior.
- Cada pieza que limpia líneas incrementa el combo; una pieza sin limpieza lo corta. Tetris consecutivos reciben Back-to-Back; una limpieza de 1–3 líneas corta esa racha, y una pieza sin limpieza la conserva.
- Base de puntos conservada: `100 * 2^(líneas - 1) * nivel * 2`; extra de combo: `(combo - 1) * 50 * nivel`; extra Back-to-Back: 50% de la base.
- XP por partida terminada, abandonada desde el menú o reiniciada: `floor(puntaje / 100) + líneas * 10 + (nivel - 1) * 30 + mejorCombo * 15 + Tetris * 60`. Se concede una vez al cerrar la sesión.
- Rangos por XP acumulada: Bronce 0, Plata 500, Oro 1500, Platino 3500, Diamante 7000, Leyenda 12000. Cada 250 XP se sube un nivel de experiencia.
- Diez logros persistentes, tres misiones generadas con la fecha local y recompensas reclamadas automáticamente una sola vez por día. Las misiones acumulan líneas/Tetris y conservan el máximo nivel/combo diario.
- Temas: Neon Cyber por defecto; Retro GameBoy, Vaporwave y Matrix requieren respectivamente rango Plata/Oro/Platino **o** 3/6/9 logros.

## Validación realizada

- `node --test web/tests/*.test.mjs`: **10 pruebas, 0 fallos**. Cubre velocidad, fijación, límite de reinicios, hard drop, distribución de bolsas, combos, Back-to-Back, niveles por líneas, perfil, cambio diario, versiones y SW offline/network-first.
- `node --check` en los 18 archivos JS/MJS/CJS de Web y herramientas, incluidos todos los modificados/nuevos, los módulos de pruebas y el servidor local.
- `.\gradlew.bat assembleDebug`: **BUILD SUCCESSFUL**; APK: `app/build/outputs/apk/debug/app-debug.apk`.
- `.\gradlew.bat testDebugUnitTest`: **BUILD SUCCESSFUL**, 6 tests totales (5 nuevos y 1 existente), 0 fallos/errores. Reporte: `app/build/reports/tests/testDebugUnitTest/index.html`.
- Navegador Orca: menú y perfil renderizados, 10 logros/3 misiones/4 temas, tablero a 390 × 844; sin errores de consola. Comprobada una actualización real del SW: estado `waiting`, banner, botón de actualización, `controllerchange`, recarga y conservación de un dato de `localStorage`.
- El JDK 25 preinstalado falló al iniciar Gradle 8.11.1. Se prepararon JDK 17 y SDK Android 35 fuera del repositorio, bajo `C:/Users/usuario/.cache/tetris-build-tools/`, y las compilaciones posteriores pasaron. No se modificaron variables globales ni `local.properties`.
- No se ejecutaron pruebas instrumentadas en emulador/dispositivo ni un workflow remoto de GitHub. La instalación APK y firma de producción requieren la prueba de dispositivo y las credenciales correspondientes.

Entorno utilizado para compilar en esta máquina:

```powershell
$env:JAVA_HOME = 'C:/Users/usuario/.cache/tetris-build-tools/jdk17/jdk-17.0.21.1+2'
$env:ANDROID_HOME = 'C:/Users/usuario/.cache/tetris-build-tools/android-sdk'
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

## Cómo probar los tres pilares

1. **Jugabilidad**: ejecutar `node tools/serve-web.cjs` y abrir `http://127.0.0.1:4173/`, o instalar el APK debug. Dejar tocar el suelo a una pieza, moverla/rotarla durante la gracia y comprobar que se fija tras 500 ms sin interacción. Tras 12 reinicios, el movimiento no prolonga la gracia. Usar caída rápida para fijación inmediata. Completar diez líneas para subir de nivel; el HUD muestra el total y el progreso sobre diez. Pausar y volver desde segundo plano no debe fijar la pieza durante la pausa. Los tests permiten comprobar estos límites sin jugar hasta niveles altos.
2. **Gamificación**: limpiar en piezas consecutivas para ver combos, limpiar cuatro para Tetris y repetir para Back-to-Back. Revisar puntos y textos flotantes, finalizar una partida y volver al menú para ver XP/rango. Abrir Perfil para ver logros, progreso diario y seleccionar temas desbloqueados. Recargar/reabrir conserva perfil y puntuaciones. Las pruebas Web cubren persistencia, recompensas únicas y cambio de fecha con reloj inyectado; las fórmulas nativas se verifican con JUnit.
3. **Actualizaciones**: en Web, mantener una pestaña abierta, desplegar una versión con SW distinto y `version.json` superior; enfocar la pestaña y pulsar «Actualizar ahora». Debe activar el SW en espera y recargar conservando perfil/puntuaciones. Sin red, la partida sigue usando módulos en caché. Para Android, ejecutar el workflow manual o crear un tag `v*` que coincida con `versionName`; el release adjunta el APK. Con una instalación anterior y la misma clave de firma, buscar actualizaciones, revisar notas, descargar, autorizar instalación si Android lo solicita y confirmar en el instalador. Comprobar también sin conexión, descarga fallida, «Más tarde» y retorno desde segundo plano.

## Publicación y límites

- El workflow usa `assembleRelease` con las cuatro secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; de faltar alguna, usa `assembleDebug`. No publica un release APK sin firmar.
- El fallback debug es instalable, pero las claves debug de distintos equipos/runners pueden diferir. Para actualizar una instalación sin perder datos debe conservarse la misma firma; producción necesita las secrets de la clave original y un `versionCode` creciente.
- El actualizador APK usa HTTPS y el release estable público del repositorio solicitado, valida el origen del asset, el paquete y la versión del APK y entrega el permiso de lectura únicamente mediante FileProvider. Android pide la confirmación de instalación.
- Para otra versión se deben incrementar `versionName`/`versionCode`, `APP_VERSION`, `version.json` y el nombre de caché del SW. La precarga de módulos locales debe completarse antes de aceptar la nueva versión; Tailwind externo es opcional y tiene caché.
- Se usaron transiciones CSS de `transform`/`opacity`, con `prefers-reduced-motion`. No se añadieron Anime.js, Three.js, Spline ni Barba.js: los avisos, textos y barras requeridos se resuelven sin otra dependencia de red o de renderizado.

## Archivos creados

- `.github/workflows/release-apk.yml`
- `app/src/main/java/com/example/practicaanimacion/models/GameRules.kt`
- `app/src/main/java/com/example/practicaanimacion/models/SemanticVersion.kt`
- `app/src/main/java/com/example/practicaanimacion/repositories/PlayerProfileRepository.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/components/GameTheme.kt`
- `app/src/main/java/com/example/practicaanimacion/updates/UpdateManager.kt`
- `app/src/main/res/xml/file_paths.xml`
- `app/src/test/java/com/example/practicaanimacion/GameRulesTest.kt`
- `web/js/models/GameRules.js`
- `web/js/storage/PlayerProfile.js`
- `web/js/ui/ProfilePanel.js`
- `web/js/updates.js`
- `web/version.json`
- `web/tests/game.test.mjs`
- `web/tests/service-worker.test.mjs`
- `tools/serve-web.cjs`
- `docs/IMPLEMENTACION-1.2.0.md`

## Archivos modificados

- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/example/practicaanimacion/models/EstadoJuego.kt`
- `app/src/main/java/com/example/practicaanimacion/models/FabricarPiezas.kt`
- `app/src/main/java/com/example/practicaanimacion/models/TableroJuego.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/ViewModels/TetrisViewModel.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/activities/MainActivity.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/activities/MenuPrincipal.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/components/SiguientePiezaView.kt`
- `app/src/main/java/com/example/practicaanimacion/ui/components/TableroTetris.kt`
- `app/src/main/res/layout/activity_menu_principal.xml`
- `web/_headers`
- `web/css/style.css`
- `web/index.html`
- `web/js/app.js`
- `web/js/audio/SoundEffects.js`
- `web/js/models/FabricarPiezas.js`
- `web/js/models/TableroJuego.js`
- `web/js/ui/Controller.js`
- `web/js/ui/Renderer.js`
- `web/sw.js`

Los archivos de skills `.agents/` y `skills-lock.json` ya estaban sin seguimiento al comenzar y se conservaron.
