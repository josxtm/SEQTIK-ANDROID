package org.mwave.seqtik.soundlab;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;

// Public-to-the-screen surface. Never display arbitrary text from a job or provider.
public final class Diagnostics extends Activity {
    static String label(int code){
        return switch(code){
            case 1 -> "Importación verificada";
            case 2 -> "Motor iniciado · LCD y DMA presentes";
            case 3 -> "WAV verificado y publicado localmente";
            case 4 -> "AudioTrack completó la salida";
            case 5 -> "Biblioteca revisada";
            case 6 -> "Salida terminada con interrupciones";
            case 10 -> "Fallo de importación";
            case 11 -> "Fallo de arranque o JNI";
            case 12 -> "Fallo de extracción o verificación";
            case 13 -> "Fallo de almacenamiento o lectura";
            case 14 -> "Fallo de reproducción";
            case 15 -> "Cancelación o servicio interrumpido";
            case 16 -> "Silencio o nivel insuficiente";
            case 17 -> "Revisa los requisitos en la pantalla privada";
            default -> "Sin operación terminada";
        };
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);l.setPadding(64,64,64,64);
        TextView t=new TextView(this);t.setTextSize(20);
        t.setText("SOUND LAB R3 · Diagnóstico técnico\nAndroid API "+android.os.Build.VERSION.SDK_INT+
            " · "+(android.os.Process.is64Bit()?"64":"32")+" bits\n"+label(getIntent().getIntExtra("code",0))+
            "\n\nLa pantalla principal está protegida y puede aparecer negra en grabaciones. El audio es privado.");
        l.addView(t);
        Button b=new Button(this);b.setText("Volver al laboratorio");b.setOnClickListener(v->finish());
        l.addView(b);setContentView(l);
    }
}
