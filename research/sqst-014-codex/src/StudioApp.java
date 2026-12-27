package org.mwave.seqtik.soundlab;

public final class StudioApp extends android.app.Application {
    @Override public void onCreate(){
        super.onCreate();
        try{Profiles.install(FirmwareDiscovery.open(this,SoundContract.FIRMWARE_SHA));}
        catch(Exception e){throw new IllegalStateException("Catálogo R8 no válido",e);}
    }
}
