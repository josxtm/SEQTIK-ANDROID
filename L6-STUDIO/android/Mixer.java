package studio.l6;

import static studio.l6.Surface.*;

final class Mixer {
    void draw(Surface u){
        String[] channels={"1","2","3 ST","4 ST","5 ST","6 ST"};
        for(int i=0;i<6;i++){
            int x=10+i*158;
            u.panel(x,64,151,616,PANEL);
            u.panel(x+7,70,137,35,i<2?0xff21405a:0xff343458);
            u.text("CH "+channels[i],x+75,88,19,TEXT);
            for(int b=0;b<8;b++){
                int y=134+b*46;
                u.panel(x+6,y-21,139,42,b%2==0?0xff1e2b3c:PANEL);
                u.text(Studio.BANK[b],x+46,y,15,u.color(6*b));
                u.knob(x+112,y,19,6*b+i);
                u.drag(6*b+i,x+5,y-22,141,44,false);
            }
            int v=u.m.get(48+i);
            u.panel(x+38,483,9,129,BG);
            for(int j=0;j<=8;j++)u.panel(x+11,482+16*j,j%2==0?18:10,2,EDGE);
            if(v>=0){
                float top=612-v*129f/127;
                u.panel(x+39,top,7,612-top,GREEN);
                u.panel(x+19,top-9,48,18,TEXT);
                u.panel(x+22,top-1,42,2,BG);
            }
            u.text("LEVEL",x+109,506,15,DIM);
            u.text(u.val(48+i),x+109,534,22,GREEN);
            u.drag(48+i,x+4,483,62,129,true);
            if(i>=2){
                int id=58+i,vv=u.m.get(id);
                u.button("",x+70,552,76,58,vv>=64?GREEN:KEY,()->{
                    if(u.app.ready()){
                        if(u.m.get(id)<0)u.app.choose(id);
                        else u.m.set(id,u.m.get(id)>=64?0:127);
                    }
                });
                u.text(i<4?"MONO":i==4?"USB 1/2":"USB 3/4",x+108,569,14,vv>=64?BG:TEXT);
                u.text(vv<0?u.val(id):vv>=64?"ON":"OFF",x+108,592,15,vv>=64?BG:DIM);
            }
            else u.text("MIC",x+110,584,14,DIM);
            u.toggle(54+i,"MUTE",x+8,626,135,46);
        }
        u.panel(958,64,232,616,PANEL);
        u.button("FX   ·   "+u.val(64)+"   ›",970,76,208,42,KEY,()->u.show(0));
        for(int i=0;i<5;i++)u.fx(i,970,126+46*i,208,41);
        u.toggle(65,"COMP",970,363,208,46);
        u.text("SCENE",1074,435,16,DIM);
        for(int i=0;i<3;i++)u.scene(i,970+i*71,454,65);
        u.button("SOUND PADS   ›",970,515,208,45,KEY,()->u.show(1));
        for(int i=0;i<4;i++){
            final int n=i;
            u.pad(n,970+53*i,569,49,47);
        }
        u.text("MASTER  /  RTN",1074,641,15,DIM);
        u.text("Solo físico",1074,661,14,DIM);
    }
}
