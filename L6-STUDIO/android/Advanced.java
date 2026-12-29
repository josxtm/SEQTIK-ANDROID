package studio.l6;

import android.view.ViewGroup;
import static studio.l6.Surface.*;

final class Advanced {
    private final String[] tabs={"EFECTOS","PADS","AUX","MIDI CC","LFO","SISTEMA"};
    private final String[] params={"Decay","Tone","Decay","Tone","Dwell","Tone","Time · ms","Feedback","Time · ms","Repeat"};
    private void field(Surface u,String label,int i,int x,int y,int w,String... options){
        Snapshot s=u.m.snapshot;
        int v=s==null?-1:s.at(i);
        String value=v<0?"—":v<options.length?options[v]:""+v;
        if(i>=87&&i<=90&&s!=null)value=s.at(i+4)!=0?"Sin nota":Studio.note(v)+" ("+v+")";
        if(i>=10&&i<=13&&s!=null)value=Studio.padLevel(v)+" ("+v+")";
        u.button(label+"    "+value,x,y,w,61,KEY,()->u.app.edit((i>=95&&i<115?Studio.FX[(i-95)/4]+" · ":i>=115?"CH"+(1+(i-115)%6)+" · ":i>=6&&i<=13||i>=87&&i<=90?"Pad "+(1+(i>=87?i-87:i>=10?i-10:i-6))+" · ":"")+label,i,options));
    }
    void draw(Surface u){
        for(int i=0;i<tabs.length;i++){
            final int n=i;
            u.button(tabs[i],12+151*i,72,144,50,u.section==i?BLUE:KEY,()->u.show(n));
        }
        u.button(u.app.link.busy()?"USB 2  ·  Leyendo…":u.app.stale?"↻  Datos anteriores · Leer":"↻   LEER L6   /   USB 2",925,72,260,50,u.app.stale?GOLD:KEY,u.app::read);
        u.panel(12,134,1174,543,PANEL);
        switch(u.section){
        case 0:
            for(int i=0;i<5;i++){
                int y=162+i*89;
                u.fx(i,39,y,230,61);
                for(int j=0;j<2;j++)field(u,params[i*2+j],95+4*i+2*j,295+438*j,y,416);
            }
            u.localTap(39,601,230,57);
            boolean can=u.app.tapTime.ms()>=10&&u.m.snapshot!=null&&u.app.writable&&!u.app.stale&&!u.app.awaiting();
            for(int j=0;j<2;j++){
                final int index=j==0?107:111;
                u.button("Aplicar intervalo a "+(j==0?"Delay":"Echo"),295+j*438,601,416,57,
                    can?BLUE:BG,can?()->u.app.applyTap(index):null);
            }
            break;
        case 1:
            for(int i=0;i<4;i++){
                int x=32+289*i;
                u.pad(i,x,165,268,75);
                field(u,"Nota",87+i,x,262,268);
                field(u,"Nivel",10+i,x,343,268);
                field(u,"Modo",6+i,x,424,268,"One-shot","Loop","Hold");
                String name=u.app.link.files[i];
                if(name==null||name.equals("?"))name="WAV sin verificar";
                else if(name.equals("—"))name="Sin WAV";
                u.text(name.substring(0,Math.min(23,name.length())),x+134,531,16,TEXT);
                String last=u.app.pads.last(i);
                u.text(last.isEmpty()?"Sin eventos":last+" · CH "+u.m.channel,x+134,564,16,last.startsWith("RX")?GREEN:last.isEmpty()?DIM:GOLD);
            }
            u.text("One Shot · una vez      Loop · pulsa de nuevo      Hold · mantén pulsado",600,607,17,TEXT);
            u.text("TX / RX indica notas MIDI. Para oír el pad asigna un WAV en la mesa y comprueba su nivel.",600,644,16,DIM);
            break;
        case 2:
            for(int i=0;i<6;i++){
                u.text("CH "+(i+1),150,201+i*75,19,TEXT);
                for(int j=0;j<2;j++)field(u,"AUX "+(j+1),115+6*j+i,272+j*450,170+75*i,418,"Pre","Post");
            }
            u.text("0   PRE     /     1   POST",600,642,16,DIM);
            break;
        case 3: grid(u,false);break;
        case 4: grid(u,true);break;
        case 5:
            field(u,"Grabación",5,40,170,526,"Multi Track","Master Only");
            String[] labels={"Pila","Auto off","Control MIDI · SysEx","MIDI OUT"};
            String[][] opts={{"Alcalina","Ni-MH","Litio"},{"10 h","Nunca"},{"Off","On"},{"Out","Thru"}};
            for(int j=0;j<4;j++){
                int i=j==3?19:j+2;
                int v=u.m.snapshot==null?-1:u.m.snapshot.at(i);
                String value=j==2&&u.m.snapshot!=null?u.m.snapshot.midiLabel():
                    v<0||v>=opts[j].length?"—":opts[j][v];
                u.button(labels[j]+"     "+value,40,252+86*j,526,64,BG,null);
            }
            for(int j=0;j<4;j++)u.button(new String[]{"microSD","Transferencia USB","Transporte REC","Clock de pads"}[j]+"   ·   Inactivo",614,170+86*j,530,64,BG,null);
            u.text("USB 1   ·   RX CC "+u.app.ccEvents+"   /   "+(u.app.writable?"TX abierto":u.app.connected?"Solo RX":"Sin enlace"),
                877,534,18,u.app.ccEvents>0?GREEN:DIM);
            u.text(u.app.discrepancy()?"Off con CC recibidos · Releer USB 2":"CC desde conexión o escena",
                877,571,17,u.app.discrepancy()?GOLD:DIM);
            u.text(u.m.snapshot==null?"Sin configuración":u.app.stale?"Última lectura · Releer USB 2":
                "USB 2   ·   FW "+u.app.link.firmware+"   /   Control MIDI [4] = "+u.m.snapshot.at(4),
                306,619,16,u.app.stale?GOLD:DIM);
            u.text("USB 0   DIN     •     1   MIX     •     2   SYSEX",875,618,17,BLUE);
        }
    }
    private void grid(Surface u,boolean lfo){
        int w=lfo?101:139;
        for(int i=0;i<6;i++)u.text("CH "+(i+1),162+i*w+w/2,156,16,TEXT);
        for(int b=0;b<(lfo?9:10);b++){
            u.text(Studio.BANK[b],86,197+42*b,15,b==9?RED:u.color(6*b));
            for(int i=0;i<6;i++){
                final int id=b*6+i;
                int cc=u.m.cc(id);
                u.button(lfo?u.val(id):(cc<0?"×":cc+"  /  "+u.val(id)),162+i*w,178+b*42,w-5,38,
                   lfo&&id==u.slot?BLUE:lfo&&u.m.mods[id].active?GREEN:KEY,()->{
                       if(lfo)u.slot=id;else assignValue(u,id);
                   });
            }
        }
        if(!lfo){
            for(int j=0;j<6;j++){
                int id=60+j;
                u.button(Studio.name(id)+"   "+(u.m.cc(id)<0?"×":u.m.cc(id)+" / "+u.val(id)),30+j*191,609,182,50,KEY,()->u.app.choose(id));
            }
            u.text("CC / valor",1092,320,16,BLUE);u.text("Toca para",1092,355,15,DIM);u.text("enviar CC",1092,378,15,DIM);
            return;
        }
        int id=u.slot;
        Studio.Mod mod=u.m.mods[id];
        u.text(Studio.name(id),969,189,22,TEXT);
        u.button(new String[]{"∿   Seno","△   Triangular","⊓   Cuadrada"}[mod.shape],800,226,340,56,KEY,()->{
            mod.shape=(mod.shape+1)%3;save(u,id);
        });
        for(int j=0;j<2;j++){
            int y=309+j*84;
            final boolean rate=j==0;
            u.text(rate?(mod.rate/10f)+" Hz":"± "+mod.depth+" CC",970,y+28,21,TEXT);
            for(int d:new int[]{-1,1})u.button(d<0?"−":"+",d<0?800:1077,y,63,56,KEY,()->{
                if(rate)mod.rate=Math.min(40,Math.max(1,mod.rate+d));
                else mod.depth=Math.min(63,Math.max(1,mod.depth+d));
                save(u,id);
            });
        }
        u.button(mod.active?"■   Detener":"▶   Iniciar",800,489,340,61,mod.active?GOLD:KEY,()->{
            if(u.app.ready()){
                if(u.m.get(id)<0)u.app.notice("Primero recibe o fija un valor CC");
                else u.m.toggle(id,MainActivity.now());
            }
        });
        u.button("■   PARAR TODOS",800,569,340,60,RED,u.m::stop);
        u.text("Centro = valor al iniciar     ·     Límite compartido 40 CC/s",458,611,17,DIM);
    }
    private void save(Surface u,int id){
        Studio.Mod m=u.m.mods[id];
        u.app.prefs.edit().putInt("mod"+id,m.shape*65536+m.rate*256+m.depth).apply();
    }
    void assignValue(Surface u,int id){
        if(!u.app.ready()||u.m.cc(id)<1)return;
        if(id>=54){u.app.choose(id);return;}
        u.closePad();
        u.pad=new ValuePad(u,id);
        u.app.addContentView(u.pad,new ViewGroup.LayoutParams(-1,-1));
    }
}
