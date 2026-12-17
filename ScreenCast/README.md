# ScreenCast V01.01.03
Android 10+, ARM64/ARM32. Portal https://utilitarios-two.vercel.app/proyectar/.
Iniciar receptor, ingresar código de seis dígitos en el APK, pulsar Proyectar y autorizar pantalla. Código de un solo uso, caduca a los cinco minutos, sesión de hasta dos horas. Señalización mediante Supabase Edge Function; video WebRTC sin audio ni grabación. TURN y prueba física pendientes. Versiones anteriores conservadas.

V01.01.04: Wi-Fi local o zona Wi-Fi con receptor HTTP/MJPEG integrado, dirección privada de sesión, un receptor, hasta 1280 px y 8 fps objetivo. No requiere Internet, Vercel, Supabase ni VPS para el modo local. HTTP no cifrado: usar red de confianza. Modo Internet previo intacto; TURN y Bluetooth pendientes. Captura con consentimiento Android y notificación de parada. Prueba física pendiente.

V01.01.05: Bluetooth clásico RFCOMM/SPP, PC emparejada, puerto COM entrante Windows, código de sesión de seis dígitos, JPEG hasta 480 px y 3 fps objetivo, receptor Windows independiente. Conserva modos Internet y Wi-Fi local. Prueba física pendiente.

V01.01.06: receptor Windows con Bluetooth RFCOMM nativo (Winsock AF_BTH + SDP), sin COM, UUID propio y conexión autenticada/cifrada. Requiere APK y EXE V01.01.06. Internet y Wi-Fi local conservados. Prueba física pendiente.
