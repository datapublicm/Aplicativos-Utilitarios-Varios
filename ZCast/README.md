# ZCast V01.01.01 — Dev
Aplicativo Android 10+ independiente. Diseño verde inspirado en el mockup aprobado, con barras del sistema fuera del contenido.
- Wi-Fi: receptor HTTP privado para pantalla (MJPEG, sin audio) y archivos de video, imagen y audio con soporte Range. PC/TV con navegador compatible. Abre la dirección que muestra ZCast.
- Chromecast / Android TV con Google Cast: selector nativo y envío de multimedia local al receptor predeterminado. Compatibilidad real de códecs y equipos pendiente de pruebas físicas.
- Duplicación del sistema: utiliza los ajustes Cast de Android, según compatibilidad del teléfono/TV.
- Web/redes: envío de enlace al navegador receptor (requiere abrirlo en el receptor), o abrir app oficial mientras se duplica pantalla. Conserva URLs de listas de reproducción; no extrae video ni evita restricciones de plataformas. YouTube, Facebook, Instagram, TikTok y redes personalizables.
- Remoto: reutiliza señalización ScreenCast WebRTC (video sin audio) con código y permiso de captura. Servidor HTTPS editable compatible con protocolo join/answer/poll/close; VPS/TURN no desplegados. No es un envío remoto directo de archivos.
- Personaliza categorías y acceso directo YouTube. Compartir desde Android: texto URL, video, audio, imagen.
- HTTP local no cifrado: usa red de confianza. El enlace de sesión es aleatorio. No se almacenan archivos fuera de caché temporal.
- APK de prueba: firma debug; no es producción. Prueba de hardware, sistema de audio de pantalla y redes remotas pendiente.
