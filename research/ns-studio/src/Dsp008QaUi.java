// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.widget.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** No project operations. Each menu trial is a fresh, disposable 1-note
 * preview on Output's existing owner. No persistence or sound export. */
final class Dsp008QaUi {
    static boolean idle(Studio s){return s.output==null&&s.audition==null&&s.inspection==null&&!s.record&&!s.isFinishing()&&!s.isDestroyed();}
    static Dsp008Admission.Report diagnostic(Studio s){
        String[] abis=android.os.Build.SUPPORTED_ABIS;
        long page=android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE);
        String dir=s.getApplicationInfo().nativeLibraryDir;
        return Dsp008Admission.inspectInstalled(dir==null?null:java.nio.file.Paths.get(dir),android.os.Process.is64Bit(),abis.length==0?"":abis[0],page,Dsp008Bus::probeSealed);
    }
    static void start(Studio s){
        req(s.tablet()&&idle(s),"Solo tablet autorizada en reposo.");
        SeqDialog c=new SeqDialog(s,"DSP 008 · escucha individual QA");
        c.paragraph("Verifica primero ABI, SHA, ELF y carga ART. La apertura nativa sin permiso permanece cerrada; la ruta musical usa un permiso verificado independiente. Baja el volumen físico de la tablet. La prueba posterior escucha una sola nota con ganancia limitada, sin escribir ni modificar tu proyecto.");
        c.footer("Verificar",()->{
            req(s.tablet()&&idle(s),"QA no disponible");
            var r=diagnostic(s);
            if(!"SEALED_LOAD_VERIFIED".equals(r.status())){s.notice("DSP QA bloqueado",r.describe());return;}
            var receipt=new Dsp008Qa.Receipt(r,System::nanoTime);
            SeqDialog menu=new SeqDialog(s,"DSP 008 · seleccionar un motor");
            menu.paragraph(r.describe());
            ArrayList<SeqDialog.Card> cards=new ArrayList<>();
            for(var e:Dsp008Catalog.ENGINES)cards.add(SeqDialog.caption(e.name(),e.params().size()+" controles · INIT · QA","params",false,()->controls(s,receipt,e)));
            menu.grid(cards,2);menu.showWindow();
        });c.showWindow();
    }
    private static void controls(Studio s,Dsp008Qa.Receipt receipt,Dsp008Catalog.Engine engine){
        req(s.tablet()&&idle(s),"QA no disponible");
        SeqDialog d=new SeqDialog(s,engine.name()+" · QA");
        d.paragraph("Prueba desechable y de una sola nota. Selecciona parámetros antes de escuchar. Sin guardar, exportar, modificar proyectos ni habilitar producción. STOP/Panic cancela. Para repetir, vuelve a Recursos y verifica de nuevo.");
        int[] values=new int[16];Arrays.fill(values,Plan.Track.DEFAULT);
        for(int i=0;i<engine.params().size();i++){
            int index=i;var p=engine.params().get(i);
            TextView label=d.text(p.name()+": INIT ("+p.def()+")",15,d.fg,true);
            SeekBar slider=new SeekBar(d.getContext());slider.setMax(p.max()-p.min());slider.setProgress(p.def()-p.min());
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar s){}
                public void onStopTrackingTouch(SeekBar s){}
                public void onProgressChanged(SeekBar s,int progress,boolean user){if(user){values[index]=p.min()+progress;label.setText(p.name()+": "+values[index]);}}
            });
            d.add(label);d.add(slider);
        }
        if(engine.params().isEmpty())d.paragraph("INIT sin parámetros acreditados; no se inventan controles.");
        d.footer("Escuchar",()->{
            var permit=receipt.confirm(engine.id(),values,s.tablet(),true,idle(s));
            try{s.startDspQa(permit);}catch(RuntimeException e){permit.cancel();throw e;}
        });d.showWindow();
    }
}
