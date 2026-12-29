// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import android.content.Context;
import android.media.*;
import android.os.*;
import java.nio.ByteBuffer;
import java.util.concurrent.locks.LockSupport;
import org.mwave.seqtik.lab006.LabBridge;

/** A single-use owner. Stop and nonblocking handoff share one fence.
 * No audio object exists on the ART or arm-only paths. */
final class Session extends OutputGate implements Runnable, Touches.Sink {
    static final int CHECK=0, MANUAL=1, RUN=2;
    final int profile,mode;
    final Metrics m;
    final Commands commands=new Commands();
    final Context app;
    final Handler ui=new Handler(Looper.getMainLooper());
    final Runnable complete;
    final AudioManager audio;
    final PowerManager power;
    final AudioManager.OnAudioFocusChangeListener focus=change->{
        if (change!=AudioManager.AUDIOFOCUS_GAIN) stop("Foco de audio");
    };
    final AudioRouting.OnRoutingChangedListener routing=router->{
        AudioDeviceInfo d=router.getRoutedDevice();
        if (d==null || d.getType()!=AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            (mRoute()!=0 && d.getId()!=mRoute())) stop("Cambio de ruta");
    };
    private int mRoute() { return m.route; }
    private AudioTrack output;
    private boolean focused;
    volatile boolean ready;
    volatile int master;
    volatile String reason="Preparando";
    volatile boolean success;
    private float level;
    private long written;
    private long nextPoll;

    Session(Context c,int p,int frames,int kind,Runnable done) {
        app=c.getApplicationContext();
        audio=app.getSystemService(AudioManager.class);
        power=app.getSystemService(PowerManager.class);
        profile=p;
        mode=kind;
        m=new Metrics(frames,kind==RUN);
        complete=done;
    }
    public void send(int op,int k,int a,int b) {
        if (ready && mode==MANUAL && !commands.offer(op,k,a,b)) {
            m.dropped++;
            stop("Cola llena");
        }
    }
    @Override void cut(String why) {
        ready=false;
        master=0;
        reason=why;
        try { LabBridge.stop(); }
        finally {
            if (output!=null) {
                try { Rack.expect(output.setVolume(0),AudioTrack.SUCCESS); }
                catch (RuntimeException e) { stopFailed(); }
                try { output.pause(); } catch (RuntimeException e) { stopFailed(); }
                try { output.flush(); } catch (RuntimeException e) { stopFailed(); }
            }
        }
    }
    private void stopFailed() {
        reason="Fallo de parada";
        success=false;
    }
    @SuppressWarnings("deprecation")
    private synchronized void startTrack() {
        if (cancelled) return;
        pollTemperature();
        focused=audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        if (!focused) throw new IllegalStateException("Sin foco de audio");
        int mask=AudioFormat.CHANNEL_OUT_STEREO;
        int fmt=AudioFormat.ENCODING_PCM_FLOAT;
        int min=AudioTrack.getMinBufferSize(44100,mask,fmt);
        if (min<=0) throw new IllegalStateException("Formato");
        output=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(44100)
                .setChannelMask(mask).setEncoding(fmt).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(Math.max(min,4*m.frames*8)).build();
        if (output.getState()!=AudioTrack.STATE_INITIALIZED || output.getSampleRate()!=44100 ||
            output.getChannelCount()!=2 || output.getAudioFormat()!=fmt)
            throw new IllegalStateException("AudioTrack");
        m.capacity=output.getBufferSizeInFrames();
        if (m.capacity<m.frames) throw new IllegalStateException("Búfer");
        output.addOnRoutingChangedListener(routing,ui);
        Rack.expect(output.setVolume(0),AudioTrack.SUCCESS);
        output.play();
    }
    private void pollTemperature() {
        if (Build.VERSION.SDK_INT>=29) {
            int v=power.getCurrentThermalStatus();
            m.thermal=Math.max(m.thermal,v);
            if (v>=PowerManager.THERMAL_STATUS_SEVERE) throw new IllegalStateException("Temperatura");
        }
    }
    private synchronized boolean checkRoute(boolean first) {
        if (cancelled) return false;
        AudioDeviceInfo d=output.getRoutedDevice();
        if (d==null && first) return false;
        if (d==null || d.getType()!=AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            (!first && d.getId()!=m.route)) throw new IllegalStateException("Ruta no admitida");
        if (first) {
            m.route=d.getId();
            Rack.expect(output.setVolume(0.125f),AudioTrack.SUCCESS);
            ready=true;
            reason=mode==RUN?"Medición automática":"Teclado activo";
        }
        return true;
    }
    private boolean awaitSpace() {
        long start=System.nanoTime();
        while (!cancelled) {
            long queued=written-(output.getPlaybackHeadPosition()&0xffffffffL);
            if (queued<0) throw new IllegalStateException("Reloj de salida");
            if (queued<=m.capacity-m.frames) return true;
            if (System.nanoTime()-start>250000000L) throw new IllegalStateException("Salida bloqueada");
            LockSupport.parkNanos(300000);
        }
        return false;
    }
    @Override int submit(ByteBuffer data) {
        int n=output.write(data,data.remaining(),AudioTrack.WRITE_NON_BLOCKING);
        if (n<0 || n%8!=0) throw new IllegalStateException("Escritura "+n);
        written+=n/8;
        return n;
    }
    private boolean deliver(ByteBuffer data) {
        long start=System.nanoTime();
        while (data.hasRemaining()) {
            int n=write(data);
            if (n<0) return false;
            if (data.hasRemaining()) {
                m.partial++;
                if (System.nanoTime()-start>250000000L) throw new IllegalStateException("Escritura bloqueada");
                if (n==0) LockSupport.parkNanos(200000);
            }
        }
        return true;
    }
    private void stream(Rack rack,ByteBuffer data,Sequence plan) {
        startTrack();
        long wait=System.nanoTime();
        while (!cancelled && !checkRoute(true)) {
            if (System.nanoTime()-wait>500000000L) throw new IllegalStateException("Sin ruta");
            LockSupport.parkNanos(5000000);
        }
        while (awaitSpace()) {
            long start=System.nanoTime();
            try {
                if (plan!=null) m.events+=plan.apply(m.blocks*m.frames,profile,rack);
                else m.events+=commands.drain(rack);
            } catch (RuntimeException e) {
                m.rejected++;
                throw e;
            }
            if (cancelled) return;
            ((java.nio.Buffer)data).clear();
            long before=System.nanoTime();
            int rc=LabBridge.render(rack.handles,data,m.frames);
            long dsp=System.nanoTime()-before;
            if (cancelled) return;
            if (rc!=0) {
                m.rejected++;
                throw new IllegalStateException("Render "+rc);
            }
            float target=mode==RUN ? 0 : master/100f;
            double sum=0,squares=0;
            for (int i=0;i<data.capacity();i+=8) {
                float v=data.getFloat(i);
                if (!Float.isFinite(v) || Math.abs(v)>0.5f || v!=data.getFloat(i+4)) {
                    m.invalid++;
                    throw new IllegalStateException("Señal inválida");
                }
                sum+=v;
                squares+=(double)v*v;
                level+=Math.max(-1f/512,Math.min(1f/512,target-level));
                float out=v*level;
                data.putFloat(i,out);
                data.putFloat(i+4,out);
            }
            if (!deliver(data)) return;
            m.sum+=sum;
            m.squares+=squares;
            boolean finished=m.record(start,dsp,System.nanoTime());
            if (start>=nextPoll || finished) {
                if (!checkRoute(false)) return;
                pollTemperature();
                m.readMeters();
                m.underruns=output.getUnderrunCount();
                m.expiredOff=rack.expiredOff;
                nextPoll=start+200000000L;
            }
            if (finished) { finishOk("Serie completa · revisar métricas"); return; }
        }
    }
    private synchronized void finishOk(String label) {
        if (cancelled) return;
        success=true;
        stop(label);
    }
    @SuppressWarnings("deprecation")
    private synchronized void dispose() {
        try {
            if (output!=null) {
                try { output.removeOnRoutingChangedListener(routing); }
                finally { output.release(); output=null; }
            }
        } finally {
            if (focused) audio.abandonAudioFocus(focus);
        }
    }
    public void run() {
        try {
            m.pss0=Debug.getPss();
            Sequence plan=mode==RUN ? new Sequence(app.getAssets().open("events.csv")) : null;
            ByteBuffer block=Rack.buffer(m.frames);
            try (Rack rack=new Rack(profile)) {
                if (cancelled) return;
                rack.open();
                rack.probe(block,m.frames);
                if (cancelled) return;
                Rack.expect(LabBridge.arm(rack.handles),0);
                try {
                    if (mode==CHECK) finishOk("A2 · permiso verificado sin salida");
                    else stream(rack,block,plan);
                } finally {
                    stop("Sesión interrumpida");
                    if (mode!=CHECK && output!=null) m.underruns=Math.max(m.underruns,output.getUnderrunCount());
                    m.readMeters();
                    m.expiredOff=rack.expiredOff;
                }
            }
        } catch (Exception | LinkageError e) {
            success=false;
            String error=e.getClass().getSimpleName()+" · "+e.getMessage();
            if (!cancelled) stop(error);
            else if ("Sesión interrumpida".equals(reason) || reason.startsWith("A2") ||
                reason.startsWith("Serie completa")) reason=error;
        } finally {
            try {
                stop("Fin");
                dispose();
                m.pss1=Debug.getPss();
                m.finish();
            } catch (RuntimeException e) {
                success=false;
                reason="Fallo de cierre · reiniciar proceso";
            } finally { ui.post(complete); }
        }
    }
}
