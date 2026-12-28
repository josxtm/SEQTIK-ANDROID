package studio.l6;

import static studio.l6.Surface.*;

final class Hardware {
    private void jack(Surface u,int x,int y,int r){
        u.dot(x,y,r,EDGE);u.dot(x,y,r-3,BG);u.dot(x,y,r-7,KEY);u.dot(x,y,r-11,0xff04070a);
    }
    void draw(Surface u){
        u.panel(10,66,1180,614,PANEL);
        u.panel(18,484,653,155,0xff31345e);
        u.panel(678,74,108,595,0xff323467);
        u.dot(48,108,19,EDGE);u.power(48,108);
        u.text("MIC / LINE",145,93,15,DIM);
        jack(u,77,151,27);jack(u,183,151,27);
        for(int i=0;i<6;i++){
            int x=74+i*108;
            if(i>0)u.panel(x-54,190,1,285,EDGE);
            if(i>=2){
                u.text("LINE  "+(i+1),x,99,15,DIM);
                jack(u,x-22,149,20);jack(u,x+22,149,20);
                u.toggle(58+i,i<4?"MONO":i==4?"USB 1/2":"USB 3/4",x-50,351,100,47);
            }
            // Compact readouts are control positions, never audio meters.
            final int strip=i;
            for(int j=0;j<2;j++){
                final int b=8-j,id=b*6+strip;
                int y=201+70*j;
                u.button("",x-50,y,100,62,b==u.bank?0xff304655:BG,()->u.select(b));
                u.text(Studio.BANK[b],x,y+16,13,u.color(id));
                u.text(u.val(id),x,y+41,20,u.m.get(id)<0?DIM:TEXT);
            }
            u.toggle(54+i,"MUTE",x-50,414,100,54);
            u.knob(x,551,44,u.bank*6+i);
            u.text(Studio.BANK[u.bank],x,618,15,u.color(u.bank*6+i));
            u.text("CH "+(i+1)+(i>1?" ST":""),x,658,17,TEXT);
        }
        u.button("48 V   ·   FÍSICO",28,351,202,47,BG,null);
        for(int b=0;b<9;b++){
            final int n=b;
            u.button(Studio.BANK[b],684,84+65*b,96,57,b==u.bank?GREEN:KEY,()->u.select(n));
        }
        String[] ports={"MIDI","AUX SEND","MASTER","MONITOR"};
        String[] bottom={"PAD","FX RTN","MASTER","MONITOR"};
        for(int j=0;j<4;j++){
            int x=837+j*99;
            u.text(ports[j],x,98,14,DIM);
            if(j==0){u.text("IN",x,144,15,DIM);u.text("OUT",x,198,15,DIM);}
            else{jack(u,x,146,23);if(j<3)jack(u,x,201,23);}
            u.dot(x,581,36,BG);u.dot(x,581,30,KEY);
            u.text("FÍSICO",x,581,12,DIM);u.text(bottom[j],x,649,14,DIM);
        }
        for(int i=0;i<4;i++)u.pad(i,796,253+70*i,83,60);
        u.button("TAP",890,253,90,42,BG,null);
        for(int i=0;i<5;i++)u.fx(i,890,302+i*46,90,42);
        u.text("FX",1036,280,14,DIM);
        int fx=Studio.effect(u.m.get(64));
        u.text(fx<0?"—":Studio.FX[fx],1036,310,18,fx<0?DIM:GREEN);
        u.text("CC "+(u.m.cc(64)<0?"×":u.m.cc(64)),1036,344,14,DIM);
        u.text(u.val(64),1036,374,19,TEXT);
        u.toggle(65,"COMP",990,457,92,54);
        u.text("SCENE",1134,217,15,DIM);
        for(int i=0;i<3;i++)u.scene(i,1090,245+57*i,87);
        u.button("REC",1090,430,87,38,BG,null);
        u.button("▶  /  ■",1090,475,87,38,BG,null);
    }
}
