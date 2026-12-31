// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.os.Debug;
import android.os.SystemClock;
import java.util.Locale;

/** Measured resources only. Shared engine/process totals are never attributed
 * to an individual instrument. No audio or file access is performed here. */
final class ResourcePanel {
    static String transportState(Output o){
        if(o==null||o.modelIdle())return "REPOSO";
        if(o.offline!=null)return o.stop?"FINALIZANDO":"EXPORTANDO";
        if(o.stop||!o.accepting)return "FINALIZANDO";
        if(o.pause)return "PAUSA";
        if(!o.readyForKeys)return "PREPARANDO";
        return "PLAY";
    }
    static String idleMeasurement(Output o){
        String state=transportState(o);
        return state.equals("PLAY")||state.equals("FINALIZANDO")?"N/D":state;
    }
    static String headerStatus(Output o){
        String state=transportState(o);
        if(!state.equals("PLAY"))return state;
        Output.ResourceFrame r=o.resourceFrame;
        if(o.meterNow()==null||r==null||!Double.isFinite(r.cpu()))return "PLAY · N/D";
        long age=SystemClock.elapsedRealtime()-r.when();
        return age<0||age>MeterTelemetry.FRESH_MS?"PLAY · N/D":"CPU "+Math.round(r.cpu())+"%";
    }
    static String describe(Studio s){
        Output current=s.output;
        Output observed=current!=null?current:s.last;
        Output.ResourceFrame r=observed==null?null:observed.resourceFrame;
        int nativeConfigured=0,pcmConfigured=0;
        for(var t:s.project.tracks)if(t.pcm())pcmConfigured++;else nativeConfigured++;
        StringBuilder b=new StringBuilder();
        b.append("TRANSPORTE: ").append(transportState(current)).append("\n");
        b.append("PROYECTO: ").append(s.project.tracks.size()).append(" pistas (")
            .append(nativeConfigured).append(" nativas, ").append(pcmConfigured).append(" PCM)\n");
        var selected=s.project.tracks.get(Math.min(s.lane,s.project.tracks.size()-1));
        b.append("Instrumento seleccionado: ").append(selected.name).append(" · ")
            .append(selected.pcm()?"PCM":s.instrumentName(selected.id)).append("\n");
        if(Dsp008Catalog.candidate(selected.id))b.append("DSP-LAB-008: contexto musical experimental por pista · SHA/ELF y permiso por sesión.\n");
        if(current!=null)b.append("Revisiones de partitura aplicadas: ").append(current.liveRevision).append(" · ciclo audible: ").append(current.heardEpoch).append("\n");
        if(current!=null){b.append("Contextos DSP008 reservados: ").append(current.plan.dspCount()).append("/4\n");b.append("Bloques con atenuación DSP por margen: ").append(current.dspLimitedBlocks).append("\n");}
        if(current!=null&&current.meterNow()!=null)
            b.append("Ruta seleccionada: ").append(current.mixAvailable(s.lane)?selected.pcm()?"PCM preparada":current.plan.dspReserved(s.lane)?"Contexto DSP reservado":"Parte Felucca "+(current.plan.parts[s.lane]+1)+" reservada":"no preparada").append("\n");
        b.append("Capacidad lógica: 128 pistas · 2048 compases · 1.000.000 alturas; hasta 100.000 alturas en plan de reproducción admitido. Multiinstancia no admitida.\n");
        b.append("Las pistas configuradas no equivalen a voces. Felucca: cuatro partes / ocho voces compartidas; PCM: 24 voces. DSP008: hasta cuatro contextos aparte, límites por motor 1/6/5/8; no contador de voces físicas DSP008.\n\n");
        if(r==null){
            b.append("MEDICIÓN DE SALIDA: ").append(idleMeasurement(current)).append(" · no hay una ventana real publicada\n")
             .append("Partes nativas reservadas/4: N/D\nVoces nativas activas/8: N/D\nVoces PCM activas/24: N/D\n")
             .append("CPU hilo salida, p99, PCM cargado y cortes: N/D\n")
             .append("Rechazos de despacho: ").append(observed==null?"N/D":Long.toString(observed.rejectedDispatch+observed.live.rejectedCount())).append("\n");
        }else{
            long age=SystemClock.elapsedRealtime()-r.when();
            boolean fresh=current!=null&&current.meterNow()!=null&&age>=0&&age<=MeterTelemetry.FRESH_MS;
            b.append(fresh?"MEDICIÓN ACTUAL":"ÚLTIMA MEDICIÓN (no representa el estado actual)").append("\n");
            b.append(String.format(Locale.ROOT,"Partes nativas reservadas: %d/4 · libres %d\n",r.reservedNative(),4-r.reservedNative()));
            b.append("Partes nativas con señal medida: ").append(r.nativeMeasuredParts()==0&&r.reservedNative()>0?"N/D":r.nativeSignalParts()+" / "+r.nativeMeasuredParts()+" medidas").append(" (no es el número de voces activas)\n");
            b.append("Voces nativas activas: ").append(r.nativeVoices()<0?"N/D":Integer.toString(r.nativeVoices())).append("/8 · contador original compartido\n");
            b.append("Voces PCM activas: ").append(r.pcmVoices()).append("/24 · incluye liberación\n");
            b.append(String.format(Locale.ROOT,"PCM cargado: %.2f / %.0f MiB\n",r.pcmBytes()/1048576.0,Sampler.PCM_LIMIT/1048576.0));
            b.append("CPU hilo salida (media): ").append(Double.isFinite(r.cpu())?String.format(Locale.ROOT,"%.1f %%",r.cpu()):"N/D").append("\n");
            b.append(String.format(Locale.ROOT,"p99 procesamiento de bloque: %.3f ms / %.3f ms disponibles\n",r.p99(),128000.0/44100));
            b.append("Cortes de AudioTrack: ").append(r.underruns()<0?"N/D":Integer.toString(r.underruns())).append("\n");
            b.append("Robos de voces PCM: ").append(r.pcmSteals()).append("\nFrames PCM limitados: ").append(r.pcmLimited()).append("\n");
            b.append("Rechazos de despacho medidos: ").append(r.rejectedDispatch()).append("\n");
            b.append("Ataques SCORE compartidos con otra pulsación: ").append(r.sharedScoreAttacks()).append(" (refcount, no voz adicional)\n");
            b.append("Ataques Felucca con 8 voces ocupadas: ").append(r.nativePressureAttacks()).append(" (presión global, no confirma robo individual)\n");
            MeterTelemetry.Frame f=fresh?current.meterNow():null;
            b.append("Saturación final: ").append(f==null?"N/D":f.clipped?"Sí (antes del límite PCM)":f.channel(MeterTelemetry.LEFT).state()==MeterTelemetry.State.UNAVAILABLE||f.channel(MeterTelemetry.RIGHT).state()==MeterTelemetry.State.UNAVAILABLE?"N/D (lectura estéreo incompleta)":"No observada en esta ventana").append("\n");
        }
        // PSS measures the whole process, only query on the physical admitted
        // tablet; the neutral Android environment is not a hardware profile.
        if(s.tablet()){
            long pss=Debug.getPss();
            b.append(pss>0?String.format(Locale.ROOT,"PSS del proceso: %.1f MiB\n",pss/1024.0):"PSS del proceso: N/D\n");
        }else b.append("PSS del proceso en tablet: N/D\n");
        b.append("\nCPU/RAM por instrumento, voces nativas individuales y saturación del limitador interno nativo: N/D; no son métricas aisladas publicadas por el motor. Los niveles por pista nativa se miden antes de la panorámica y buses compartidos; los PCM antes del maestro. El pico retenido corresponde a una observación durante el último segundo. CLIP indica saturación observada antes del límite final, no el limitador interno de un instrumento. Los ajustes de volumen, PAN, Mute y Solo se guardan en el proyecto; durante PLAY requieren una ruta reservada.\n");
        return b.toString();
    }
    static void show(Studio s){
        SeqDialog d=new SeqDialog(s,"Recursos · SEQTIK STUDIO",true);d.floating("resources");
        d.label("Instantánea · Actualizar para releer");d.paragraph(describe(s));
        d.grid(java.util.List.of(SeqDialog.card("Actualizar","resources",()->show(s))),1);
        android.widget.TextView probe=d.button("Diagnóstico DSP 008 · sin audio",false);
        boolean idle=s.output==null&&s.audition==null&&s.inspection==null&&!s.record;
        probe.setEnabled(idle);
        probe.setAlpha(idle?1f:.55f);
        probe.setOnClickListener(v->{
            if(s.output!=null||s.audition!=null||s.inspection!=null||s.record){s.msg("Detén el transporte y preescucha.");return;}
            d.dismiss();
            SeqDialog confirm=new SeqDialog(s,"DSP 008 · diagnóstico sellado");
            confirm.paragraph("Solo verifica ABI, tamaño de página, SHA/ELF y carga JNI. Comprueba que la apertura sin permiso sigue cerrada. No genera sonido, no cambia proyectos y no admite motores. Ejecutar únicamente en la tablet autorizada.");
            confirm.footer("Verificar",()->{
                if(s.output!=null||s.audition!=null||s.inspection!=null||s.record){s.msg("Detén el transporte.");return;}
                var r=Dsp008QaUi.diagnostic(s);
                s.notice("Resultado DSP 008",r.describe());
            });
            confirm.showWindow();
        });
        d.add(probe);
        d.paragraph(s.qaLast);
        android.widget.TextView qa=d.button("Escucha QA DSP 008 · individual",false);
        boolean available=s.tablet()&&Dsp008QaUi.idle(s);
        qa.setEnabled(available);qa.setAlpha(available?1f:.55f);
        qa.setOnClickListener(v->{d.dismiss();s.safe(()->Dsp008QaUi.start(s));});
        d.add(qa);d.showWindow();
    }
}
