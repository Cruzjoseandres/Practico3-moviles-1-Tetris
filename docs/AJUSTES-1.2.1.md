# Ajustes Web y APK 1.2.1

La Web/PWA activa las actualizaciones silenciosamente. Se eliminaron el banner, su botón, sus estilos y el módulo `web/js/updates.js`; `app.js` registra el SW y busca cambios al recuperar foco/visibilidad. La caché `tetrisjacp-v14` se activa mediante `skipWaiting()` tras precargar los recursos locales. Se mantienen network-first, el modo offline, el perfil, el rediseño y el enlace `/download/TetrisJACP.apk`. La activación no fuerza una recarga de la partida en curso; los nuevos documentos usan los recursos actualizados.

Android usa `applicationId = "com.tetrisjacp.arcade"`, `versionCode = 4` y `versionName = "1.2.1"`. El namespace Kotlin sigue siendo `com.example.practicaanimacion`. El FileProvider del manifest conserva `${applicationId}.fileprovider`; el actualizador utiliza `${context.packageName}.fileprovider` y valida el paquete descargado contra `context.packageName`.

La configuración de firma release se crea solamente cuando están presentes `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD`. El workflow existente se verificó: decodifica `KEYSTORE_BASE64`, exporta `KEYSTORE_FILE`, ejecuta `assembleRelease testDebugUnitTest` cuando existen las cuatro secrets y conserva `assembleDebug testDebugUnitTest` como fallback. No se modificaron el manifest ni el workflow porque ya cumplían estos requisitos.

El nuevo identificador permite instalar esta app junto a la instalación antigua sin el conflicto de firma de su paquete. Los datos anteriores permanecen en la app antigua y no se trasladan automáticamente al paquete nuevo. Las siguientes actualizaciones del paquete nuevo necesitan la misma clave de firma; el fallback debug no garantiza una firma estable entre distintos runners. No se cambiaron secrets ni se publicó una release.

## Archivos de este ajuste

- Modificados: `app/build.gradle.kts`, `app/src/main/java/com/example/practicaanimacion/updates/UpdateManager.kt`, `web/index.html`, `web/css/style.css`, `web/js/app.js`, `web/sw.js`, `web/tests/game.test.mjs`, `web/tests/service-worker.test.mjs`.
- Eliminado: `web/js/updates.js`.
- Creado: `docs/AJUSTES-1.2.1.md`.

## Validación

- `node --test web/tests/*.test.mjs`: 10 pruebas aprobadas, sin fallos. Incluye activación automática sin clics, eliminación de la UI de actualización, conservación del enlace APK y funcionamiento offline/network-first.
- `node --check`: correcto en `web/js/app.js`, `web/sw.js` y ambos archivos de pruebas modificados.
- `git diff --check`: sin errores de espacios.
- `.\gradlew.bat assembleDebug`: **BUILD SUCCESSFUL**; el metadata del APK confirma `com.tetrisjacp.arcade`, código 4 y versión 1.2.1. El manifest fusionado confirma `com.tetrisjacp.arcade.fileprovider` y mantiene las clases de actividades bajo el namespace original.
- `.\gradlew.bat testDebugUnitTest`: **BUILD SUCCESSFUL**, 6 pruebas, 0 fallos y 0 errores.

Los comandos Android usan el JDK 17 y SDK 35 preparados fuera del repositorio:

```powershell
$env:JAVA_HOME = 'C:/Users/usuario/.cache/tetris-build-tools/jdk17/jdk-17.0.21.1+2'
$env:ANDROID_HOME = 'C:/Users/usuario/.cache/tetris-build-tools/android-sdk'
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

La compilación crea `app/build/outputs/apk/debug/app-debug.apk`; los resultados JUnit están en `app/build/reports/tests/testDebugUnitTest/index.html`. La firma de producción y el flujo de instalación se deben comprobar con la clave de release y un dispositivo. El enlace Web sirve la última release a través de `worker.js`; para distribuir este cambio se deberá publicar el APK 1.2.1 y desplegar la Web, sin modificar ese enlace. No se hicieron commits ni push.
