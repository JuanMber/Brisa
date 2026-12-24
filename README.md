# Brisa para Android

Aplicación personal para revisar fotos y vídeos locales en Android 11 o posterior. Interfaz en español con Kotlin y Jetpack Compose. Sin cuentas, permiso de Internet ni servicios de análisis. El proyecto no contiene archivos de la galería.

## Primera sesión

1. Instala el APK de prueba y da permiso para ver fotos y vídeos. Si eliges acceso parcial en Android 14 o posterior, los totales solo incluyen los archivos visibles.
2. Pulsa **Sesión rápida** para revisar hasta 200 archivos recientes. También puedes abrir una carpeta, un mes, las capturas antiguas, los vídeos de 100 MB o más, los chats y descargas, o usar el orden por tamaño o al azar.
3. Desliza a la derecha para conservar, arriba para proteger en Brisa o a la izquierda para marcar. Puedes usar los botones. **Deshacer** retrocede dentro de la sesión. Al salir, las decisiones quedan guardadas en las preferencias privadas de la app.
4. Abre **Selección**. Toca una fila para quitarla o desmarca todo. Solo al pulsar **A la papelera** se solicita la confirmación de Android, en lotes de hasta 200 elementos. Los archivos que hayan cambiado deben revisarse otra vez.
5. Para recuperar un elemento enviado, busca la papelera de la galería del sistema. El plazo depende del dispositivo. El espacio indicado es una estimación del tamaño de los archivos, no espacio libre inmediato. Comprueba la recuperación con una foto de prueba antes de limpiar tu galería.

Brisa usa MediaStore y createTrashRequest. No borra definitivamente ni consulta Google Fotos. Comprueba las reglas de sincronización de tus otras aplicaciones. Los favoritos de Android se omiten por defecto. Los ajustes permiten cambiar esta opción, excluir carpetas, elegir la antigüedad de las capturas y volver a revisar archivos conservados o protegidos.

## Desarrollo

Abre el proyecto en Android Studio con JDK 17 y SDK 35. Configura ANDROID_HOME o la ruta sdk.dir en local.properties.

```sh
./gradlew testDebugUnitTest assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. Las pruebas unitarias cubren gestos, filtros, protección e identidad de archivos. Para probar en un móvil, verifica además permisos parciales, reproducción, giro de pantalla, deshacer, cancelación del diálogo, cierre y reapertura, envío de una foto de prueba y recuperación desde la galería.

## Actualizaciones

El flujo de GitHub Actions compila y ejecuta las pruebas en cada push y pull request. En **Actions → Brisa Android** se puede descargar el artefacto de cada ejecución correcta. No instala automáticamente en el móvil. Los APK de depuración de máquinas distintas pueden llevar firmas diferentes. Para instalar actualizaciones conservando decisiones se necesita la misma clave de firma. No subas claves al repositorio. Desinstalar borra las preferencias de Brisa.

Quedan para siguientes versiones el análisis de duplicadas y nitidez, las estadísticas históricas y una firma de distribución estable.

## Vídeos en la versión 0.1.1

Pulsa **Reproducir** durante la revisión. Toca el vídeo para mostrar los controles de Media3 y arrastra la barra para avanzar. **Volver a la revisión** o Atrás devuelve la misma ficha sin marcarla. Si el vídeo falla, puedes reintentar o dar a otro reproductor acceso de lectura a ese archivo.

Para probar la reproducción en GitHub Actions, ejecuta el flujo manualmente o incluye `[video-test]` en el mensaje del commit. La prueba usa un emulador Android 14 vacío y un vídeo sintético sin sonido. Comprueba que se muestran fotogramas de dos colores distintos y que es posible volver a la ficha, conservar y deshacer.
