# ClipBoard 01.01.03
Aplicativo Android nativo, historial local SQLite, sin permiso de Internet. Activación/desactivación con botón flotante dentro de la aplicación. No altera el portapapeles al guardar ni elimina entradas al pegar. Registra nuevos valores diferentes del último guardado, con fecha y hora del portapapeles. Omite clips marcados como sensibles por Android. El acceso se realiza cuando ClipBoard tiene foco o mediante el teclado ClipBoard si el usuario lo habilita y selecciona como predeterminado. El IME escucha cambios mientras Android mantiene su servicio activo; no se garantiza captura cuando el servicio no está activo. No registra pulsaciones, evita capturas durante campos de contraseña y omite clips marcados sensibles. No tiene permiso de red. No se usa accesibilidad ni permisos privilegiados.

Compilar con JDK 17, Gradle 8.9, Android SDK 35: gradle :app:assembleDebug

Historial: Limpiar (con confirmación, conserva portapapeles), Copiar y Compartir (texto plano con fecha, hora y separador por registro). La copia del historial no se registra a sí misma.

Activación IME: habilitar teclado desde Ajustes, seleccionarlo como predeterminado y activar monitoreo. El botón de cambio de teclado permite volver al anterior. Prueba: copiar tres enlaces distintos sin volver al aplicativo y verificar historial.
