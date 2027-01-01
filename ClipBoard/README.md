# ClipBoard 01.01.04
Aplicativo Android nativo, historial local SQLite, sin permiso de Internet. Activación/desactivación con botón flotante dentro de la aplicación. No altera el portapapeles al guardar ni elimina entradas al pegar. Registra nuevas copias y evita repetir la misma marca temporal y contenido, con fecha y hora del portapapeles. Omite clips marcados como sensibles por Android. El acceso se realiza cuando ClipBoard tiene foco o mediante el teclado ClipBoard si el usuario lo habilita y selecciona como predeterminado. El IME escucha cambios mientras Android mantiene su servicio activo; no se garantiza captura cuando el servicio no está activo. No registra pulsaciones, evita capturas durante campos de contraseña y omite clips marcados sensibles. No tiene permiso de red. No se usa accesibilidad ni permisos privilegiados.

Compilar con JDK 17, Gradle 8.9, Android SDK 35: gradle :app:assembleDebug

Historial: Limpiar (con confirmación, conserva portapapeles), Copiar y Compartir (texto plano con fecha, hora y separador por registro). La copia del historial no se registra a sí misma.

Activación IME: habilitar teclado desde Ajustes, seleccionarlo como predeterminado y activar monitoreo. El botón de cambio de teclado permite volver al anterior. Prueba: copiar tres enlaces distintos sin volver al aplicativo y verificar historial.

V01.01.04: servicio en primer plano con notificación y desactivación explícita, listener adicional y comprobación de metadatos cada 500 ms exclusivamente si ClipBoard es el IME predeterminado. No concede acceso adicional ni recupera textos que Android ya reemplazó. Diagnóstico local sin contenido de copias y contador. Permitir notificaciones para usar servicio. Prueba pendiente en equipo físico: copiar 20 textos distintos y comprobar historial.

V01.01.05: historial inicial, grupos y subgrupos locales, selección múltiple, detección por dominio, guardado manual/automático configurable, búsqueda y movimiento. La migración SQLite conserva clips existentes. Limpiar historial no elimina los guardados. Sin nuevos permisos ni red.

V01.01.06: diseño verde, inicio compacto, exportación listado/TXT/CSV/XLSX/clipjson, almacenamiento mediante selector Android, compartir archivos mediante URI temporal, importación desde selector o ACTION_SEND, vista previa, destino y duplicados por contenido. Sin permisos de red. Se conserva esquema v2 y captura V01.01.05.

V01.01.07: teclado claro en español, eliminación y movimiento selectivo de historial, regreso de configuración, ZIP recursivo multicarpetas, validación previa de formatos estructurados y ZIP. Se conserva el esquema de datos v2. Los listados legibles sin estructura no se importan como archivo de registros.
