// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.*;
/** F02 interfaces only. No generator, no event dispatch, no automatic edits.
 * A future admitted caller must validate projectRevision and submit a single
 * editor transaction through Score v2/TIK960, never directly to Output/JNI. */
interface CompositionPort {
    int PPQN=960;
    enum ArpMode { UP, DOWN, UP_DOWN, ORDER, RANDOM }
    record Context(String projectRevision,int lane,int startTick,int endTick,int seed){
        public Context{if(projectRevision==null||!projectRevision.matches("[0-9a-f]{64}")||lane<0||lane>=CoreLimits.TRACKS||startTick<0||endTick<=startTick||endTick>CoreLimits.END)throw new IllegalArgumentException("Contexto no admitido");}
    }
    record ChordRequest(Context context,String scale,String first,String last,int intermediate){
        public ChordRequest{Objects.requireNonNull(context);if(scale==null||scale.isBlank()||scale.length()>128||first==null||first.isBlank()||first.length()>128||last==null||last.isBlank()||last.length()>128||intermediate<0||intermediate>8)throw new IllegalArgumentException("Solicitud de acordes inválida");}
    }
    record ArpRequest(Context context,List<Integer> pitches,ArpMode mode,int octaveCount,int rateTicks,int gatePercent){
        public ArpRequest{Objects.requireNonNull(context);Objects.requireNonNull(mode);pitches=List.copyOf(pitches);
            if(pitches.isEmpty()||pitches.size()>16||pitches.stream().anyMatch(p->p<1||p>127)||octaveCount<1||octaveCount>4||rateTicks<1||rateTicks>3840||gatePercent<1||gatePercent>100)throw new IllegalArgumentException("Solicitud ARP inválida");}
    }
    record Proposal(Context context,List<Plan.Note> notes){
        public Proposal{
            Objects.requireNonNull(context);Objects.requireNonNull(notes);if(notes.size()>8192)throw new IllegalArgumentException("Límite de propuesta");
            int count=0;for(Plan.Note n:notes){
                if(n.start()<context.startTick()||n.length()<1||(long)n.start()+n.length()>context.endTick()||n.velocity()<1||n.velocity()>127||n.pitches().isEmpty()||n.pitches().size()>16||n.pitches().stream().anyMatch(p->p<1||p>127)||new HashSet<>(n.pitches()).size()!=n.pitches().size())throw new IllegalArgumentException("Evento propuesto inválido");
                count+=n.pitches().size();if(count>8192)throw new IllegalArgumentException("Límite de notas");
            }
            notes=notes.stream().map(n->new Plan.Note(n.start(),n.length(),n.velocity(),List.copyOf(n.pitches()))).toList();
        }
    }
    interface XChord {Proposal suggest(ChordRequest request)throws Exception;}
    interface Play {Proposal suggest(ArpRequest request)throws Exception;}
}
