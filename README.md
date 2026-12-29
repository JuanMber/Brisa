# Brisa para Android

Aplicación personal para revisar fotos y vídeos locales en Android 11 o posterior. Interfaz en español con Kotlin y Jetpack Compose. La galería funciona sin conexión y sin analítica. La conexión a Internet se usa para consultar y descargar versiones desde GitHub. El proyecto no contiene archivos de la galería.

## Primera sesión

1. Instala **Brisa Personal** desde [Releases](https://github.com/JuanMber/Brisa/releases/latest) y da permiso para ver fotos y vídeos. Si eliges acceso parcial en Android 14 o posterior, los totales solo incluyen los archivos visibles.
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

Desde **0.1.4**, Brisa Personal busca nuevas versiones públicas sin pedir cuenta ni token. Para instalarla por primera vez o actualizar desde 0.1.2 o 0.1.3, abre [Releases](https://github.com/JuanMber/Brisa/releases/latest), pulsa el enlace del APK y elige **Instalar** o **Actualizar** en Android. Si tienes Brisa Personal, conserva la instalación anterior para mantener las preferencias.

- **Desde Brisa**. Abre **Ajustes → Actualizaciones**, pulsa **Descargar** y después **Instalar**. Android puede pedir que permitas instalar desde Brisa y siempre muestra su propio diálogo de instalación. Se comprueba el identificador de la app, la firma y que el código de versión sea superior.
- **Con el navegador**. Si GitHub limita las consultas, pulsa **Abrir última versión**, descarga el APK y vuelve a Brisa para pulsar **Seleccionar APK descargado**.

Desde 0.1.5, Brisa comprueba la última versión estable al abrir la app o volver a ella y cada cinco minutos mientras esté activa. Para evitar consultas repetidas, deja al menos un minuto entre comprobaciones automáticas. El aviso aparece en Inicio o Ajustes y espera si estás revisando archivos. **Instalar actualización** descarga y verifica el APK y abre la confirmación de Android. **Más tarde** oculta esa versión durante la sesión. Puedes recuperarla desde Ajustes → Actualizaciones. Si Android solicita permiso para instalar aplicaciones, concédelo a Brisa y vuelve a la app. No hay notificaciones fuera de la aplicación. La consulta y la descarga sin cuenta requieren que el repositorio sea público. GitHub recibe la solicitud de red, sin imágenes, nombres de archivo de la galería ni decisiones. Al iniciar la versión 0.1.4 se elimina el token guardado por 0.1.3. Si lo creaste solo para Brisa, puedes [revocarlo en GitHub](https://github.com/settings/personal-access-tokens).

Brisa Personal usa `es.brisa.personal` y se instala junto a la antigua Brisa de prueba (`es.brisa`). Las dos aplicaciones ven los mismos archivos del móvil si les das permiso, pero cada una guarda sus propias decisiones. La selección, el historial y las protecciones locales antiguas no se transfieren. Comprueba tus protecciones antes de enviar archivos a la papelera.

Para actualizar Brisa Personal se mantiene el identificador, se aumenta versionCode y se firma con la misma clave. El APK de Actions se reserva para pruebas en el emulador. GitHub compila la versión de distribución sin firmar. La firma y publicación se realizan por separado.

### Preparar una versión

Con JDK 17 y ANDROID_HOME apuntando al SDK, ejecuta `./gradlew testReleaseUnitTest assembleRelease` y luego `scripts/sign-personal.sh`. El script valida el certificado y el identificador antes de escribir el APK en `app/build/outputs/apk/release/`. Con el código ya en main, ejecuta `scripts/publish-personal.sh 0.1.4` sustituyendo el número por la versión nueva. El script valida el APK, lo guarda en la rama distribucion y comprueba su identidad antes de publicar la versión estable. Usa etiquetas vX.Y.Z e incrementa tanto versionName como versionCode. Un push de código por sí solo no anuncia una actualización.

El directorio privado BRISA_SIGNING_DIR (por defecto `../brisa-signing`) contiene `brisa.p12` y el fichero `password`. Mantén una copia segura fuera del repositorio y separa la contraseña de la clave. Perder la clave impide actualizar las instalaciones existentes. No generes una nueva para una actualización.

## Vídeos en la versión 0.1.1

Pulsa **Reproducir** durante la revisión. Toca el vídeo para mostrar los controles de Media3 y arrastra la barra para avanzar. **Volver a la revisión** o Atrás devuelve la misma ficha sin marcarla. Si el vídeo falla, puedes reintentar o dar a otro reproductor acceso de lectura a ese archivo.

Para probar la reproducción en GitHub Actions, ejecuta el flujo manualmente o incluye `[video-test]` en el mensaje del commit. La prueba también instala las últimas dos versiones firmadas y comprueba el aviso con un cliente de prueba que simula una versión nueva usando un APK local. Usa un emulador Android 14 vacío y un vídeo sintético sin sonido. Comprueba que se muestran fotogramas de dos colores distintos y que es posible volver a la ficha, conservar y deshacer.
