package studio.l6;

import static studio.l6.Surface.*;

/** L6 front panel. Connectors and unsupported physical controls are intentionally inert. */
final class Hardware {
    static final int BODY=0xff34383d,LINE=0xff83949c,INK=0xffe6e9e9,
        PLATE=0xff4c7294,PALE=0xffd0d5d5,ACTIVE=0xffd78b83,
        ORANGE=0xffefa45f,UNLIT=0xff5b5956,DARK=0xff303336;
    static final int FIRST_X=74,CHANNEL_STEP=108,KNOB_Y=582;
    static final int BANK_X=682,BANK_Y=95,BANK_W=100,BANK_H=48,BANK_STEP=65;
    static final int PAD_X=796,PAD_Y=335,PAD_W=83,PAD_H=42,PAD_STEP=48;
    static final int FOLLOW_X=434,FOLLOW_Y=319,FOLLOW_W=220,FOLLOW_H=32;

    private void jack(Surface u,int x,int y,int r){
        u.dot(x,y,r,0xffa4a8a9);u.dot(x,y,r-3,0xff565c60);
        u.dot(x,y,r-6,0xffc2c7c7);u.dot(x,y,r-10,0xff373b3d);
        u.dot(x,y,r-13,0xff13171a);
    }
    private void combo(Surface u,int x,int y){
        jack(u,x,y,53);u.dot(x,y,31,0xff7d8284);u.dot(x,y,23,0xff2e3336);
        for(int i=0;i<3;i++){double a=Math.PI*(.166666+i*2./3.);
            u.dot(x+(float)(13*Math.cos(a)),y+(float)(13*Math.sin(a)),8,0xff181c1e);}
    }
    private void physical(Surface u,int x,int y,int color,String label){
        u.dot(x,y,36,0xff202427);u.dot(x,y,32,color);u.dot(x,y,26,color);
        u.text("FÍSICO",x,y,11,INK);u.text(label,x,643,13,INK);
    }
    private void legend(Surface u,String label,int x,int y){u.text(label,x,y,13,INK);}
    // Panel data readouts are touch shortcuts, not hardware LEDs or meters.
    private void readout(Surface u,int i,int bank,int x,int y){
        int id=bank*6+i;
        u.button("",x-48,y,96,26,bank==u.bank?ACTIVE:DARK,()->u.select(bank));
        u.text(Studio.BANK[bank]+" "+u.val(id)+" "+u.m.origin(id),x,y+13,11,bank==u.bank?DARK:INK);
    }
    void draw(Surface u){
        u.panel(10,66,1180,614,0xff262a2e);
        u.panel(18,74,1164,598,BODY);
        u.panel(21,521,650,114,0xff49475c);
        u.panel(678,77,108,592,PLATE);
        // Original staggered XLR/TRS sockets and four stereo pairs.
        u.dot(41,104,15,0xffaeb3b3);u.power(41,104);
        legend(u,"POWER",78,101);legend(u,"XLR / MIC",75,134);legend(u,"TRS / LINE",75,151);
        combo(u,178,163);combo(u,83,253);
        for(int i=2;i<6;i++){
            int x=FIRST_X+i*CHANNEL_STEP;
            if(i==2)u.text("LINE  (-10 dBu UNBAL)",x+162,88,13,INK);
            u.panel(x-54,96,1,190,LINE);
            jack(u,x,150,31);jack(u,x,237,31);
            u.text(i>=4?"L (MONO)":"L",x-40,195,11,INK);
            u.text("R",x-40,281,11,INK);
        }
        u.text("ZOOM",190,318,33,INK);u.text("LiveTrak L6",190,347,22,INK);
        u.hardwareStatus(FOLLOW_X,FOLLOW_Y,FOLLOW_W,FOLLOW_H);
        u.text("CONTROL MIDI · no mide audio",544,374,11,INK);
        // Six channel strips. No signal LED is lit without a measurement route.
        for(int i=0;i<6;i++){
            int x=FIRST_X+i*CHANNEL_STEP;
            if(i>0)u.panel(x-54,378,1,273,LINE);
            u.dot(x,389,5,0xff50575a);u.text("SIGNAL N/D",x,402,10,INK);
            readout(u,i,8,x,411);readout(u,i,7,x,441);
            if(i>=2)u.toggle(58+i,i<4?"MONO ×2":i==4?"USB 1/2":"USB 3/4",x-47,473,94,34);
            u.toggle(54+i,"MUTE",x-47,511,94,34);
            u.hardwareKnob(x,KNOB_Y,36,u.encoder(i));
            int cc=u.m.cc(u.encoder(i));
            u.text(Studio.BANK[u.bank]+" · "+(cc<0?"SIN CC":"CC "+cc),x,632,12,INK);
            u.text(""+(i+1)+(i>1?" (ST)":""),x,654,18,INK);
        }
        u.panel(102,474,52,30,PALE);u.text("48V",128,484,12,DARK);
        u.text("FÍSICO",128,497,8,DARK);
        // The nine native Android BankButton views are laid out on this blue plate.
        u.text("EQ",732,85,11,INK);
        u.text("CHANNEL STRIP / SEND",732,346,8,INK);
        // Global hardware columns.
        String[] ports={"MIDI","AUX SEND","MASTER","MONITOR"};
        for(int j=0;j<4;j++){
            int x=837+j*99;
            u.panel(x-49,82,1,570,LINE);
            u.text(ports[j],x,89,13,INK);
            if(j==0){
                jack(u,x,135,17);legend(u,"IN",x,160);
                jack(u,x,194,17);legend(u,"OUT",x,219);
                u.panel(x-18,252,36,13,0xffa2a9ab);u.panel(x-15,255,30,7,DARK);
                legend(u,"USB",x,278);
            }else{
                jack(u,x,150,32);
                if(j<3)jack(u,x,237,32);
                legend(u,j==1?"1":j==2?"L":"PHONES",x,192);
                if(j<3)legend(u,j==1?"2":"R",x,281);
            }
        }
        u.text("SOUND PAD",837,320,12,INK);
        for(int i=0;i<4;i++)u.pad(i,PAD_X,PAD_Y+PAD_STEP*i,PAD_W,PAD_H);
        physical(u,837,KNOB_Y,0xff797f83,"SOUND PAD");
        u.localTap(890,320,90,42);
        for(int i=0;i<5;i++)u.fx(i,890,366+i*32,90,29);
        u.text("SEL · CC "+(u.m.cc(64)<0?"×":u.m.cc(64)),935,541,11,INK);
        physical(u,936,KNOB_Y,0xff426f9b,"EFX RTN");
        // Dark segments and N/D, never synthetic levels.
        for(int i=0;i<2;i++)for(int k=0;k<6;k++)
            u.panel(1021+i*14,328+k*21,10,17,0xff4b5053);
        u.text("0",1011,336,9,INK);u.text("-6",1008,361,9,INK);u.text("-48",1005,448,9,INK);
        u.text("L  R",1032,467,11,INK);u.text("N/D",1032,483,12,INK);
        u.toggle(65,"COMP",990,499,92,42);
        physical(u,1035,KNOB_Y,0xffae5f5e,"MASTER");
        u.dot(1134,297,5,UNLIT);u.text("POWER N/D",1134,310,10,INK);
        u.text("SCENE",1134,326,12,INK);
        for(int i=0;i<3;i++)u.scene(i,1090,337+47*i,87);
        u.panel(1090,486,87,56,DARK);
        u.text("RECORDER",1134,493,9,INK);u.text("●   ▶ / ■",1134,511,16,INK);
        u.text("FÍSICO",1134,529,10,INK);
        physical(u,1134,KNOB_Y,0xff44494d,"MONITOR");
    }
}
