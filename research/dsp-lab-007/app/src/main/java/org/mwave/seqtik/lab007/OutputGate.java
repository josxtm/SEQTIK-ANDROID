// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.nio.ByteBuffer;

/** A stop and a nonblocking submission are ordered on the same monitor.
 * Once revoked, even a completed native block or partial retry is discarded. */
abstract class OutputGate {
    volatile boolean cancelled;
    final synchronized int write(ByteBuffer data) {
        return cancelled ? -1 : submit(data);
    }
    final synchronized void stop(String why) {
        if (cancelled) return;
        cancelled=true;
        cut(why);
    }
    abstract int submit(ByteBuffer data);
    abstract void cut(String why);
}
