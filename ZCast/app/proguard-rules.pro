# WebRTC JNI resolves Java classes, methods and fields by name.
-keep class org.webrtc.** { *; }
# Cast framework obtains its provider using the manifest class name and uses dynamic modules.
-keep class com.datapublicm.zcast.ZCastOptions { *; }
-keep class com.google.android.gms.cast.** { *; }
