package studio.l6;

import static studio.l6.Surface.*;

final class Hardware {
    private void jack(Surface u,int x,int y,int r){
        u.dot(x,y,r,EDGE);u.dot(x,y,r-3,BG);u.dot(x,y,r-8,KEY);u.dot(x,y,r-13,0xff04070a);
    }
    void draw(Surface u){
        u.panel(10,66,1180,614,PANEL);
        u.panel(21,521,643,121,0xff31345e);
        u.panel(670,74,95,596,0xff323467);
        u.text("POWER",66,99,15,DIM);u.dot(66,137,19,EDGE);u.text("⏻",66,137,20,TEXT);
        u.text("MIC / LINE",129,310,16,DIM);
        jack(u,172,166,45);jack(u,83,242,45);
        u.text("LINE   ·   L / R",450,100,16,DIM);
        for(int i=0;i<6;i++){
            int x=74+i*107;
            if(i>0)u.panel(x-54,335,1,183,EDGE);
            if(i>=2){
                jack(u,x,164,33);jack(u,x,251,33);
                u.toggle(58+i,i<4?"MONO ×2":i==4?"USB 1/2":"USB 3/4",x-49,392,98,48);
            }
            u.text("SIGNAL",x,363,13,DIM);
            u.toggle(54+i,"MUTE",x-49,457,98,50);
            u.knob(x,580,40,u.bank*6+i);
            u.text("CH "+(i+1)+(i>1?" ST":""),x,660,16,TEXT);
        }
        u.button("48 V",76,392,101,48,BG,null);
        for(int b=0;b<9;b++){
            final int n=b;
            u.button(Studio.BANK[b],676,89+64*b,83,52,b==u.bank?GREEN:KEY,()->u.bank=n);
        }
        String[] ports={"MIDI","AUX SEND","MASTER","MONITOR"};
        String[] bottom={"PAD","FX RTN","MASTER","MONITOR"};
        for(int j=0;j<4;j++){
            int x=821+j*104;
            u.text(ports[j],x,101,15,DIM);
            if(j==0){u.text("IN",x,156,15,DIM);u.text("OUT",x,218,15,DIM);}
            else{jack(u,x,154,29);if(j<3)jack(u,x,229,29);}
            u.dot(x,581,36,BG);u.dot(x,581,31,KEY);
            u.text("—",x,581,23,DIM);u.text(bottom[j],x,650,15,DIM);
        }
        for(int i=0;i<4;i++){
            final int n=i;
            u.button("PAD "+(i+1),781,277+60*i,80,49,KEY,()->u.app.pad(n));
        }
        u.button("TAP",881,275,87,42,BG,null);
        for(int i=0;i<5;i++)u.fx(i,881,324+i*41,87,38);
        u.toggle(65,"COMP",982,457,95,50);
        u.text("SCENE",1132,239,15,DIM);
        for(int i=0;i<3;i++)u.scene(i,1090,264+53*i,84);
        u.button("REC",1090,430,84,38,BG,null);
        u.button("▶  /  ■",1090,475,84,38,BG,null);
    }
}
