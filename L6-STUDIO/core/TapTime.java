package studio.l6;

/** Local interval, in milliseconds. Nothing is transmitted by tapping. */
public final class TapTime {
    private long previous=-1;
    private int count,total;
    public int ms(){return count==0?-1:Math.round((float)total/count);}
    public void tap(long now){
        long dt=now-previous;
        if(previous<0||dt>2000||dt<0){count=total=0;}
        else if(dt<100)return;
        else{
            if(count==4){total=3*ms();count=3;}
            count++;total+=(int)dt;
        }
        previous=now;
    }
}
