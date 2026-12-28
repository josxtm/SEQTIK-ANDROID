// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.Objects;
/** F01C preparation ONLY. No scheduler, no background writes, no audio.
 * A later authorized implementation must use R10 private storage lock and
 * the existing verified project backup contract. */
interface AutosavePort {
    record Snapshot(String projectName,String location,String sha256,byte[] project) {
        public Snapshot {
            Objects.requireNonNull(projectName);Objects.requireNonNull(location);Objects.requireNonNull(sha256);
            project=project.clone();
        }
        @Override public byte[] project(){return project.clone();}
    }
    interface Writer { void write(Snapshot frozen)throws Exception; }
}
