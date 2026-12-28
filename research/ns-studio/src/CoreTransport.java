// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

/** Single Output.owner transport clock; no USB, MIDI ports, threads or audio.
 * Internal time follows the existing playback-head mapping. External mode is
 * an explicit logical adapter for future FM1 Connect admission, not PCM sync. */
final class CoreTransport {
    static final int CLOCK=0xf8,START=0xfa,CONTINUE=0xfb,STOP=0xfc;
    static final long TICKS_PER_PULSE=960/24, TIMEOUT_NS=500_000_000L;
    enum Mode { INTERNAL, EXTERNAL_LOGICAL }
    enum State { STOPPED, RUNNING, PAUSED, LOST }
    enum Result { APPLIED, IGNORED, LOST }
    record Snapshot(Mode mode,State state,long tick,long pulses){}
    private final Mode mode;
    private State state=State.STOPPED;
    private long tick,pulses,last=-1,observed=-1;
    private final Live live;
    CoreTransport(Mode mode,Live live){this.mode=mode;this.live=live;}
    Mode mode(){return mode;}
    Snapshot snapshot(){return new Snapshot(mode,state,tick,pulses);}
    void internalStart(){if(mode==Mode.INTERNAL){state=State.RUNNING;tick=pulses=0;}}
    void internalPosition(long ticks){if(mode==Mode.INTERNAL&&state==State.RUNNING&&ticks>=0){tick=ticks;pulses=tick/TICKS_PER_PULSE;}}
    void internalPause(Live.Sink sink){if(mode==Mode.INTERNAL&&state==State.RUNNING){live.flush(sink);state=State.PAUSED;}}
    void internalContinue(){if(mode==Mode.INTERNAL&&state==State.PAUSED)state=State.RUNNING;}
    void internalStop(Live.Sink sink){if(mode==Mode.INTERNAL){try{live.finish(sink);}finally{state=State.STOPPED;}}}
    void internalRestart(Live.Sink sink){live.releaseAll(sink);if(mode==Mode.INTERNAL){tick=pulses=0;}}
    private void monotonic(long now){if(now<0||now<observed)throw new IllegalArgumentException("Reloj no monótono");observed=now;}
    /** A single timestamp (owner monotonic nanos); late F8 cannot mask loss.
     * FA is required to recover after timeout. STOP always releases gates.
     * No dispatching of a score by external time is enabled in R11. */
    Result midi(int status,long now,Live.Sink sink){
        if(mode!=Mode.EXTERNAL_LOGICAL)return Result.IGNORED;
        monotonic(now);
        if(status!=START&&state==State.RUNNING&&last>=0&&now-last>=TIMEOUT_NS){lose(sink);return Result.LOST;}
        switch(status){
            case START -> {live.releaseAll(sink);if(live.faulted())return Result.LOST;tick=pulses=0;last=now;state=State.RUNNING;return Result.APPLIED;}
            case STOP -> {live.releaseAll(sink);last=-1;if(state!=State.LOST)state=State.STOPPED;return Result.APPLIED;}
            case CONTINUE -> {if(state==State.LOST||live.faulted())return Result.IGNORED;state=State.RUNNING;last=now;return Result.APPLIED;}
            case CLOCK -> {
                if(state!=State.RUNNING)return Result.IGNORED;
                if(tick>Long.MAX_VALUE-TICKS_PER_PULSE){lose(sink);return Result.LOST;}
                tick+=TICKS_PER_PULSE;pulses++;last=now;return Result.APPLIED;
            }
            default -> {return Result.IGNORED;}
        }
    }
    /** All commands in one logical owner boundary. STOP dominates START,
     * CONTINUE and note ons at that boundary, irrespective of arrival order. */
    boolean externalBlock(java.util.List<Integer> commands,java.util.List<Sampler.Event> notes,long now,Live.Sink sink){
        if(mode!=Mode.EXTERNAL_LOGICAL)return false;
        if(commands==null||notes==null||commands.size()>512||notes.size()>512)throw new IllegalArgumentException("Bloque lógico fuera de límites");
        if(commands.contains(STOP)){midi(STOP,now,sink);return false;}
        if(!commands.contains(START)&&checkTimeout(now,sink)==Result.LOST)return false;
        for(int status:commands)midi(status,now,sink);
        if(state!=State.RUNNING)return false;
        try{live.scoreBlock(notes,sink);return true;}catch(RuntimeException e){state=State.LOST;throw e;}
    }
    Result checkTimeout(long now,Live.Sink sink){
        if(mode!=Mode.EXTERNAL_LOGICAL)return Result.IGNORED;
        monotonic(now);
        if(state==State.RUNNING&&last>=0&&now-last>=TIMEOUT_NS){lose(sink);return Result.LOST;}
        return Result.IGNORED;
    }
    private void lose(Live.Sink sink){state=State.LOST;last=-1;live.releaseAll(sink);}
}
