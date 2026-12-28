package org.mwave.seqtik.soundlab;
import java.util.*;
final class Studio {
    int index=-1,step=240,lane,transactions;
    final Plan.Track[] tracks={new Plan.Track(),new Plan.Track()};
    Plan.Track track(){return tracks[lane];}
    void remember(){transactions++;}
}
