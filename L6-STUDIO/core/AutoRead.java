package studio.l6;

/** Two bounded attempts, driven by the existing monotonic UI tick. */
public final class AutoRead {
    private long due;
    private int left;
    public void arm(long now,boolean duplex){
        left=duplex?2:0;
        due=now+180;
    }
    public void cancel(){left=0;}
    public boolean pending(){return left>0;}
    public boolean take(long now,boolean busy){
        if(left==0||busy||now<due)return false;
        left--;
        due=now+2600;
        return true;
    }
}
