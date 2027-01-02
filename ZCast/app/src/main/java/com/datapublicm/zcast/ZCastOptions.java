package com.datapublicm.zcast;
import android.content.Context;
import com.google.android.gms.cast.CastMediaControlIntent;
import com.google.android.gms.cast.framework.*;
import java.util.List;
public class ZCastOptions implements OptionsProvider {
 public CastOptions getCastOptions(Context c){return new CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).build();}
 public List<SessionProvider> getAdditionalSessionProviders(Context c){return null;}
}
