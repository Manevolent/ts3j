package com.github.manevolent.ts3j.protocol.packet.statistics;

import com.github.manevolent.ts3j.protocol.Packet;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public class PacketStatistics {
    private static final long SECOND = TimeUnit.SECONDS.toNanos(1);
    private static final long MINUTE = TimeUnit.MINUTES.toNanos(1);

    private final LongSupplier clock;
    private final Direction sent = new Direction();
    private final Direction received = new Direction();

    public PacketStatistics() {
        this(System::nanoTime);
    }

    PacketStatistics(LongSupplier clock) {
        this.clock = clock;
    }

    public void processIncoming(Packet packet) {
        received.record(packet);
    }

    public void processOutgoing(Packet packet) {
        sent.record(packet);
    }

    public int getSentPackets() {
        return sent.total(false);
    }

    public int getSentBytes() {
        return sent.total(true);
    }

    public int getSentPacketsLastSecond() {
        return sent.within(SECOND, false);
    }

    public int getSentPacketsLastMinute() {
        return sent.within(MINUTE, false);
    }

    public int getReceivedPackets() {
        return received.total(false);
    }

    public int getReceivedPacketsLastSecond() {
        return received.within(SECOND, false);
    }

    public int getReceivedPacketsLastMinute() {
        return received.within(MINUTE, false);
    }

    public int getReceivedBytes() {
        return received.total(true);
    }

    public int getSentBytesLastMinute() {
        return sent.within(MINUTE, true);
    }

    public int getSentBytesLastSecond() {
        return sent.within(SECOND, true);
    }

    public int getReceivedBytesLastMinute() {
        return received.within(MINUTE, true);
    }

    public int getReceivedBytesLastSecond() {
        return received.within(SECOND, true);
    }

    private final class Direction {
        private final Deque<DataPoint> history = new ArrayDeque<>();
        private int bytes;
        private int packets;

        synchronized void record(Packet packet) {
            long now = clock.getAsLong();
            int size = packet.getSize();
            bytes += size;
            packets++;
            prune(now);
            long created = packet.getCreatedNanotime();
            if (now - created <= MINUTE) {
                history.addLast(new DataPoint(created, size));
            }
        }

        synchronized int total(boolean includeBytes) {
            return includeBytes ? bytes : packets;
        }

        synchronized int within(long window, boolean includeBytes) {
            long now = clock.getAsLong();
            prune(now);
            int result = 0;
            for (DataPoint sample : history) {
                // Producers may finish out of creation order. Recheck age at read time.
                if (now - sample.created <= window) {
                    result += includeBytes ? sample.size : 1;
                }
            }
            return result;
        }

        private void prune(long now) {
            while (!history.isEmpty() && now - history.peekFirst().created > MINUTE) {
                history.removeFirst();
            }
        }
    }

    private static final class DataPoint {
        final long created;
        final int size;

        DataPoint(long created, int size) {
            this.created = created;
            this.size = size;
        }
    }
}
