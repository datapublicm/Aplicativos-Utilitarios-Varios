package com.datapublicm.screencast;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.media.projection.MediaProjection;
import android.os.*;
import android.util.DisplayMetrics;
import org.json.JSONObject;
import java.util.concurrent.atomic.AtomicBoolean;
import org.webrtc.*;
import java.util.Collections;

public class CastService extends Service {
    public static volatile boolean running=false;
    public static volatile String status="Sin conexión",answer="";
    static final String CHANNEL="screencast_projection",STOP="com.datapublicm.screencast.STOP";
    final Handler main=new Handler(Looper.getMainLooper());
    EglBase egl; PeerConnectionFactory factory; PeerConnection peer; ScreenCapturerAndroid capturer; SurfaceTextureHelper helper; VideoSource source; VideoTrack track;
    boolean localSet=false,capturing=false,connected=false; volatile boolean closing=false; String sessionCode,sessionToken; boolean sent=false; int failures=0;
    final Runnable heartbeat=()->pollSession();
    final Runnable timeout=()->{if(!connected)fail("Tiempo de conexión agotado. Inicia una nueva sesión.");};
    final Runnable disconnected=()->fail("Conexión interrumpida. Inicia una nueva sesión.");
    @Override public void onCreate(){super.onCreate();getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Proyección ScreenCast",NotificationManager.IMPORTANCE_LOW));}
    Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CastService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_cast).setContentTitle("ScreenCast · Proyección activa").setContentText("Tu pantalla se puede transmitir al receptor autorizado.").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Detener",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        try{
            Intent permission=intent.getParcelableExtra("permission");String offer=intent.getStringExtra("offer");
            sessionCode=intent.getStringExtra("code");sessionToken=intent.getStringExtra("token");
            if(permission==null||offer==null||sessionCode==null||sessionToken==null)throw new IllegalArgumentException("Falta autorización");
            startForeground(12,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            running=true;answer="";status="Preparando receptor WebRTC";
            setup(permission,offer);main.postDelayed(timeout,180000);main.postDelayed(heartbeat,3000);
        }catch(Exception|LinkageError e){fail("No se pudo iniciar: "+e.getClass().getSimpleName()+": "+e.getMessage());}
        return START_NOT_STICKY;
    }
    void setup(Intent permission,String sdp){
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(this).createInitializationOptions());
        egl=EglBase.create();
        factory=PeerConnectionFactory.builder().setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,true)).setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext())).createPeerConnectionFactory();
        PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(Collections.singletonList(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()));
        config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        peer=factory.createPeerConnection(config,new PeerConnection.Observer(){
            public void onSignalingChange(PeerConnection.SignalingState s){}
            public void onIceConnectionChange(PeerConnection.IceConnectionState s){main.post(()->{
                if(closing)return;
                if(s==PeerConnection.IceConnectionState.CONNECTED||s==PeerConnection.IceConnectionState.COMPLETED){connected=true;main.removeCallbacks(timeout);main.removeCallbacks(disconnected);status="Transmitiendo pantalla";}
                else if(s==PeerConnection.IceConnectionState.FAILED||s==PeerConnection.IceConnectionState.CLOSED)fail("Conexión WebRTC finalizada");
                else if(s==PeerConnection.IceConnectionState.DISCONNECTED){status="Reconectando";main.removeCallbacks(disconnected);main.postDelayed(disconnected,15000);}
                else if(s==PeerConnection.IceConnectionState.CHECKING)status="Conectando";
            });}
            public void onIceConnectionReceivingChange(boolean b){}
            public void onIceGatheringChange(PeerConnection.IceGatheringState s){if(s==PeerConnection.IceGatheringState.COMPLETE)main.post(()->publishAnswer());}
            public void onIceCandidate(IceCandidate c){}
            public void onIceCandidatesRemoved(IceCandidate[] c){}
            public void onAddStream(MediaStream s){}
            public void onRemoveStream(MediaStream s){}
            public void onDataChannel(DataChannel c){}
            public void onRenegotiationNeeded(){}
        });
        if(peer==null)throw new IllegalStateException("No se pudo crear WebRTC");
        capturer=new ScreenCapturerAndroid(permission,new MediaProjection.Callback(){@Override public void onStop(){main.post(()->{if(!closing)fail("Captura detenida por Android");});}});
        helper=SurfaceTextureHelper.create("ScreenCastCapture",egl.getEglBaseContext());
        source=factory.createVideoSource(true);capturer.initialize(helper,this,source.getCapturerObserver());
        int[] size=size();capturer.startCapture(size[0],size[1],20);capturing=true;
        track=factory.createVideoTrack("screen",source);track.setEnabled(true);
        peer.addTrack(track,Collections.singletonList("screenstream"));
        peer.setRemoteDescription(new Sdp(){
            @Override public void onSetSuccess(){main.post(()->{if(!closing&&peer!=null)peer.createAnswer(new Sdp(){
                @Override public void onCreateSuccess(SessionDescription description){main.post(()->{if(!closing&&peer!=null)peer.setLocalDescription(new Sdp(){
                    @Override public void onSetSuccess(){main.post(()->{if(closing)return;localSet=true;status="Preparando respuesta";publishAnswer();main.postDelayed(()->publishAnswer(),10000);});}
                },description);});}
            },new MediaConstraints());});}
        },new SessionDescription(SessionDescription.Type.OFFER,sdp));
    }
    class Sdp implements SdpObserver{
        public void onCreateSuccess(SessionDescription s){}
        public void onSetSuccess(){}
        public void onCreateFailure(String e){main.post(()->fail("Error WebRTC: "+e));}
        public void onSetFailure(String e){main.post(()->fail("Error de señalización: "+e));}
    }
    void publishAnswer(){
        if(closing||peer==null||!localSet||!answer.isEmpty())return;
        SessionDescription s=peer.getLocalDescription();if(s==null)return;
        if(peer.iceGatheringState()!=PeerConnection.IceGatheringState.COMPLETE&&!s.description.contains("a=candidate:"))return;
        answer=s.description;
        Signal.worker.execute(()->{try{Signal.call("answer",sessionCode,sessionToken,answer);main.post(()->{if(!closing){sent=true;if(!connected)status="Conectando con el portal";}});}catch(Exception e){main.post(()->{if(!closing)fail("Error al vincular: "+e.getMessage());});}});
    }
    void pollSession(){
        if(closing)return;
        Signal.worker.execute(()->{try{Signal.call("poll",sessionCode,sessionToken,null);main.post(()->{if(!closing){failures=0;main.postDelayed(heartbeat,5000);}});}
        catch(Signal.Rejected e){main.post(()->{if(!closing)fail(e.getMessage());});}
        catch(Exception e){main.post(()->{if(!closing){if(++failures>=3)fail("Se perdió conexión con el portal");else main.postDelayed(heartbeat,5000);}});}});
    }
    int[] size(){DisplayMetrics dm=new DisplayMetrics();getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(dm);float scale=Math.min(1f,1280f/Math.max(dm.widthPixels,dm.heightPixels));return new int[]{Math.max(2,((int)(dm.widthPixels*scale))/2*2),Math.max(2,((int)(dm.heightPixels*scale))/2*2)};}
    @Override public void onConfigurationChanged(Configuration cfg){super.onConfigurationChanged(cfg);if(capturing&&!closing&&capturer!=null){int[] s=size();try{capturer.changeCaptureFormat(s[0],s[1],20);}catch(RuntimeException e){fail("Cambió la orientación. Inicia una nueva sesión.");}}}
    void fail(String message){if(closing)return;status=message;stopSelf();}
    @Override public void onDestroy(){
        closing=true;main.removeCallbacksAndMessages(null);Signal.close(sessionCode,sessionToken);
        if(capturer!=null){try{if(capturing)capturer.stopCapture();}catch(Exception ignored){}try{capturer.dispose();}catch(Exception ignored){}}
        if(peer!=null){peer.close();peer.dispose();}if(track!=null)track.dispose();if(source!=null)source.dispose();if(helper!=null)helper.dispose();if(factory!=null)factory.dispose();if(egl!=null)egl.release();
        running=false;answer="";if(status.startsWith("Transmitiendo")||status.startsWith("Respuesta")||status.startsWith("Preparando")||status.equals("Conectando")||status.equals("Reconectando"))status="Proyección detenida";
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
