// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Control-only port of the FM1 DOCK F08 harmony.py/progression_r2.py and
 * control.py reference. The beam and profile weights are unchanged. Score
 * events use TIK960; this module has no audio/JNI/MIDI IO. Inversion matches
 * FM1 MUSIC THEORY CORE engine.py (raise lowest voice above highest). */
final class CompositionEngine {
    static final String[] SCALE_NAMES={"Mayor","Menor natural","Dórico","Frigio","Lidio","Mixolidio","Locrio","Menor armónica","Menor melódica","Mayor armónica","Frigio dominante","Húngara menor","Doble armónica"};
    private static final int[][] SCALES={{0,2,4,5,7,9,11},{0,2,3,5,7,8,10},{0,2,3,5,7,9,10},{0,1,3,5,7,8,10},{0,2,4,6,7,9,11},{0,2,4,5,7,9,10},{0,1,3,5,6,8,10},{0,2,3,5,7,8,11},{0,2,3,5,7,9,11},{0,2,4,5,7,8,11},{0,1,4,5,7,8,10},{0,2,3,6,7,8,11},{0,1,4,5,7,8,11}};
    enum Profile{
        SMOOTH(3,14,1,0),BALANCED(2,22,3,1),TENSION(1,24,4,3);
        final int motion,repeat,function,tension;
        Profile(int m,int r,int f,int t){motion=m;repeat=r;function=f;tension=t;}
    }
    private static final int[] FAVOR={bits(1,3,4,5),bits(4,6),bits(3,5),bits(1,4,6),bits(0,5),bits(1,3,4),bits(0,2)};
    private static int bits(int...x){int m=0;for(int v:x)m|=1<<v;return m;}
    static int[] scale(int index){req(index>=0&&index<SCALES.length,"Escala inválida");return SCALES[index].clone();}
    private static void tonality(int root,int scale){req(root>=0&&root<12&&scale>=0&&scale<SCALES.length,"Tonalidad inválida");}
    static int pitchMask(Collection<Integer> notes){int x=0;for(int n:notes)x|=1<<Math.floorMod(n,12);return x;}
    static int degreeMask(int root,int scale,int d,int size){
        tonality(root,scale);req(d>=0&&d<7&&size>=3&&size<=5,"Grado inválido");
        int x=0;for(int i=0;i<size;i++)x|=1<<((root+SCALES[scale][(d+2*i)%7])%12);return x;
    }
    static List<Integer> degreeVoicing(int root,int scale,int d,int size,int base,int inversion){
        tonality(root,scale);req(d>=0&&d<7&&size>=3&&size<=5&&base>=0&&base<=120&&base%12==0&&inversion>=0&&inversion<size,"Disposición inválida");
        ArrayList<Integer> n=new ArrayList<>();
        for(int i=0;i<size;i++){int j=d+2*i;n.add(base+root+SCALES[scale][j%7]+12*(j/7));}
        for(int i=0;i<inversion;i++){int x=n.remove(0)+12;while(x<=n.get(n.size()-1))x+=12;n.add(x);}
        req(n.get(0)>=1&&n.get(n.size()-1)<=127,"Acorde fuera del teclado");
        return List.copyOf(n);
    }
    record HarmonyRequest(Context context,int root,int scale,List<Integer> first,List<Integer> last,
        int between,int size,int lo,int hi,Profile profile,int beam,int chordTicks,int velocity){
        HarmonyRequest{Objects.requireNonNull(context);Objects.requireNonNull(profile);first=List.copyOf(first);last=List.copyOf(last);
            tonality(root,scale);req(between>=-1&&between<=8&&size>=3&&size<=5&&lo>=1&&hi<=127&&lo<=hi&&hi-lo<=36&&beam>=1&&beam<=64&&chordTicks>=30&&chordTicks<=3840&&velocity>=1&&velocity<=127,"Progresión fuera de límites");
            endpoint(first,lo,hi);endpoint(last,lo,hi);}
    }
    record HarmonyResult(Proposal proposal,int between,int score,int distinct,int voiceMotion){}
    private static void endpoint(List<Integer> v,int lo,int hi){
        req(v.size()>=3&&v.size()<=5&&Integer.bitCount(pitchMask(v))==v.size(),"Acorde inicial/final: 3–5 clases distintas");
        int p=lo-1;for(int n:v){req(n>p&&n<=hi,"Voicing fuera del registro o no ascendente");p=n;}
    }
    private record V(int id,int d,List<Integer> notes,int mask){}
    private static V v(int id,int d,List<Integer> n){return new V(id,d,List.copyOf(n),pitchMask(n));}
    private static int degree(HarmonyRequest q,List<Integer> n){int m=pitchMask(n);for(int d=0;d<7;d++)if(degreeMask(q.root,q.scale,d,n.size())==m)return d;return -1;}
    private static void combinations(ArrayList<V> out,int d,int mask,int size,int[] possible,int at,ArrayList<Integer> chosen,int used){
        if(chosen.size()==size){if(used==mask)out.add(v(out.size(),d,chosen));return;}
        for(int i=at;i<possible.length;i++){
            int n=possible[i],bit=1<<(n%12);if((used&bit)!=0)continue;
            if(!chosen.isEmpty()&&n-chosen.get(0)>(size==3?19:26))break;
            chosen.add(n);combinations(out,d,mask,size,possible,i+1,chosen,used|bit);chosen.remove(chosen.size()-1);
        }
    }
    static int motion(List<Integer> a,List<Integer> b){
        int n=a.size(),m=b.size();int[][] dp=new int[n+1][m+1];
        for(int i=n;i>=0;i--)for(int j=m;j>=0;j--){
            if(i==n)dp[i][j]=(m-j)*5;else if(j==m)dp[i][j]=(n-i)*5;
            else dp[i][j]=Math.min(Math.abs(a.get(i)-b.get(j))+dp[i+1][j+1],Math.min(5+dp[i+1][j],5+dp[i][j+1]));
        }return dp[0][0];
    }
    private record State(int cost,List<V> path){}
    private record Ranked(int estimate,int cost,V v){}
    private static int cmpNotes(List<Integer>a,List<Integer>b){for(int i=0;i<Math.min(a.size(),b.size());i++){int c=Integer.compare(a.get(i),b.get(i));if(c!=0)return c;}return Integer.compare(a.size(),b.size());}
    private static int cmpPath(List<V>a,List<V>b){for(int i=0;i<Math.min(a.size(),b.size());i++){int c=cmpNotes(a.get(i).notes,b.get(i).notes);if(c!=0)return c;}return Integer.compare(a.size(),b.size());}
    private static final class Cost{
        final Profile p;final short[][] memo;
        Cost(Profile p,int n){this.p=p;memo=new short[n][n];}
        int move(V a,V b){int x=memo[a.id][b.id];if(x>0)return x-1;x=motion(a.notes,b.notes);memo[a.id][b.id]=memo[b.id][a.id]=(short)(x+1);return x;}
        int transition(V a,V b){return p.motion*move(a,b)+(a.d>=0&&b.d>=0&&(FAVOR[a.d]&(1<<b.d))==0?p.function*3:0);}
    }
    private static void cancelled(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();}
    static HarmonyResult harmony(HarmonyRequest q){
        int between=q.between<0?Math.min(4,Math.max(1,(motion(q.first,q.last)+5)/6)):q.between;
        req((long)(between+2)*q.chordTicks<=q.context.endTick()-q.context.startTick(),"La progresión no cabe; reduce duración o cambia el inicio");
        ArrayList<V> pool=new ArrayList<>();if(between>0)for(int d=0;d<7;d++){
            int mask=degreeMask(q.root,q.scale,d,q.size);
            int[] possible=java.util.stream.IntStream.rangeClosed(q.lo,q.hi).filter(n->(mask&(1<<(n%12)))!=0).toArray();
            combinations(pool,d,mask,q.size,possible,0,new ArrayList<>(),0);
        }
        req(between==0||!pool.isEmpty(),"No hay acordes en el registro");
        req(pool.size()<=2048,"Reserva armónica demasiado grande");
        V first=v(pool.size(),degree(q,q.first),q.first),last=v(pool.size()+1,degree(q,q.last),q.last);
        Cost c=new Cost(q.profile,pool.size()+2);
        List<State> states=List.of(new State(0,List.of(first)));
        for(int step=0;step<between;step++){
            cancelled();final int div=between-step+1;ArrayList<State> next=new ArrayList<>();
            for(State state:states){
                cancelled();List<V> path=state.path;V prev=path.get(path.size()-1);
                int[] seen=new int[4096];for(V x:path)seen[x.mask]++;
                boolean fresh=pool.stream().anyMatch(x->seen[x.mask]==0&&x.mask!=last.mask);
                boolean different=pool.stream().anyMatch(x->x.mask!=prev.mask);
                ArrayList<Ranked> ranked=new ArrayList<>();
                for(V x:pool){
                    if(fresh&&(seen[x.mask]!=0||x.mask==last.mask))continue;
                    if(!fresh&&different&&x.mask==prev.mask)continue;
                    int cost=state.cost+c.transition(prev,x)+q.profile.repeat*seen[x.mask];
                    if(x.mask==last.mask)cost+=q.profile.repeat;
                    if(path.size()>=2&&x.mask==path.get(path.size()-2).mask)cost+=q.profile.repeat;
                    if(step==between-1&&last.d==0&&x.d!=4&&x.d!=6)cost+=q.profile.tension*5;
                    ranked.add(new Ranked(cost+c.transition(x,last)/div,cost,x));
                }
                ranked.sort(Comparator.comparingInt(Ranked::estimate).thenComparingInt(Ranked::cost).thenComparing(x->x.v.notes,CompositionEngine::cmpNotes).thenComparingInt(x->x.v.d));
                for(int i=0;i<Math.min(q.beam,ranked.size());i++){Ranked r=ranked.get(i);ArrayList<V> p=new ArrayList<>(path);p.add(r.v);next.add(new State(r.cost,List.copyOf(p)));}
            }
            final int d2=div;next.sort(Comparator.comparingInt((State s)->s.cost+c.transition(s.path.get(s.path.size()-1),last)/d2).thenComparing(State::path,CompositionEngine::cmpPath));
            states=List.copyOf(next.subList(0,Math.min(q.beam,next.size())));
        }
        State best=states.stream().min(Comparator.comparingInt((State s)->s.cost+c.transition(s.path.get(s.path.size()-1),last)).thenComparing(State::path,CompositionEngine::cmpPath)).orElseThrow();
        ArrayList<V> path=new ArrayList<>(best.path);path.add(last);
        int score=best.cost+c.transition(best.path.get(best.path.size()-1),last),movement=0;
        Set<Integer> distinct=new HashSet<>();ArrayList<Plan.Note> notes=new ArrayList<>();
        for(int i=0;i<path.size();i++){V x=path.get(i);distinct.add(x.mask);if(i>0)movement+=c.move(path.get(i-1),x);notes.add(new Plan.Note(q.context.startTick()+i*q.chordTicks,q.chordTicks,q.velocity,x.notes));}
        return new HarmonyResult(new Proposal(q.context,notes),between,score,distinct.size(),movement);
    }
    /** Stable order per F08 control.py, except RANDOM uses Java seeded shuffle
     * (explicitly not Python MT19937 sequence). No pitch is clamped/duplicated. */
    static List<Integer> arpOrder(List<Integer> notes,ArpMode mode,int octaves,int seed){
        Objects.requireNonNull(mode);req(notes!=null&&!notes.isEmpty()&&notes.size()<=16&&octaves>=1&&octaves<=4&&notes.stream().allMatch(n->n!=null&&n>=1&&n<=127),"Notas ARP inválidas");
        var unique=new LinkedHashSet<Integer>(notes);var expanded=new LinkedHashSet<Integer>();
        for(int o=0;o<octaves;o++)for(int n:unique)if(n+12*o<=127)expanded.add(n+12*o);
        ArrayList<Integer> out=new ArrayList<>(expanded);if(mode==ArpMode.ORDER)return List.copyOf(out);
        Collections.sort(out);switch(mode){
            case DOWN->Collections.reverse(out);
            case UP_DOWN->{for(int i=out.size()-2;i>0;i--)out.add(out.get(i));}
            case RANDOM->Collections.shuffle(out,new Random(seed));
            default->{}
        }return List.copyOf(out);
    }
    static Proposal arp(ArpRequest q,int velocity){
        req(velocity>=1&&velocity<=127,"Velocidad inválida");
        List<Integer> order=arpOrder(q.pitches(),q.mode(),q.octaveCount(),q.context().seed());
        int gate=Math.max(1,q.rateTicks()*q.gatePercent()/100);ArrayList<Plan.Note> ns=new ArrayList<>();
        int count=(q.context().endTick()-q.context().startTick())/q.rateTicks();
        req(count>0&&count<=8192,"Duración ARP inválida");
        for(int i=0;i<count;i++)ns.add(new Plan.Note(q.context().startTick()+q.rateTicks()*i,gate,velocity,List.of(order.get(i%order.size()))));
        return new Proposal(q.context(),ns);
    }
    /** F02B extension boundary only; no Swing, Humanizer or Generative active. */
    interface Transform {Proposal propose(Proposal source,int seed)throws Exception;}
}
