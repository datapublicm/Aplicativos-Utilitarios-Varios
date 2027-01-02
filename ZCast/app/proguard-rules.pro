# WebRTC JNI resolves Java classes, methods and fields by name.
-keep class org.webrtc.** { *; }
# Cast framework obtains its provider using the manifest class name and uses dynamic modules.
-keep class com.datapublicm.zcast.ZCastOptions { *; }
-keep class com.google.android.gms.cast.** { *; }
# Keep SSDP discovery, XML parser and Activity routing unchanged by R8.
-keep class com.datapublicm.zcast.Dlna** { *; }
-keep class com.datapublicm.zcast.MainActivity { *; }

# Preserve Cast route provider discovery and callbacks.
-keep class androidx.mediarouter.** { *; }
