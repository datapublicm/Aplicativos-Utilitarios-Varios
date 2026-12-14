# ClipBoard 01.01.02
Aplicativo Android nativo, historial local SQLite, sin permiso de Internet. Activación/desactivación con botón flotante dentro de la aplicación. No altera el portapapeles al guardar ni elimina entradas al pegar. Registra nuevos valores diferentes del último guardado, con fecha y hora del portapapeles. Omite clips marcados como sensibles por Android. El acceso se realiza únicamente cuando ClipBoard tiene foco: Android 10+ restringe el monitoreo entre aplicaciones y pueden perderse copias intermedias. No se usa accesibilidad ni permisos privilegiados.

Compilar con JDK 17, Gradle 8.9, Android SDK 35: gradle :app:assembleDebug

Historial: Limpiar (con confirmación, conserva portapapeles), Copiar y Compartir (texto plano con fecha, hora y separador por registro). La copia del historial no se registra a sí misma.
