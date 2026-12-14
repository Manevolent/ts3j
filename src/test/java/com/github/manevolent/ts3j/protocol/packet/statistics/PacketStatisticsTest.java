package com.github.manevolent.ts3j.protocol.packet.statistics;

import com.github.manevolent.ts3j.protocol.Packet;
import com.github.manevolent.ts3j.protocol.ProtocolRole;
import com.github.manevolent.ts3j.protocol.header.ClientPacketHeader;
import com.github.manevolent.ts3j.protocol.packet.PacketBody4Ping;
import junit.framework.TestCase;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class PacketStatisticsTest extends TestCase {

    private static Packet createPingPacket() {
        Packet packet = new Packet(ProtocolRole.CLIENT, new ClientPacketHeader());
        packet.setBody(new PacketBody4Ping(ProtocolRole.CLIENT));
        return packet;
    }

    public void testSecondAndMinuteWindowsForIncomingAndOutgoing() {
        Packet packet = createPingPacket();
        int size = packet.getSize();
        AtomicLong now = new AtomicLong(packet.getCreatedNanotime());
        PacketStatistics statistics = new PacketStatistics(now::get);

        statistics.processOutgoing(packet);
        statistics.processIncoming(packet);

        assertEquals(1, statistics.getSentPackets());
        assertEquals(size, statistics.getSentBytes());
        assertEquals(1, statistics.getSentPacketsLastSecond());
        assertEquals(1, statistics.getSentPacketsLastMinute());
        assertEquals(size, statistics.getSentBytesLastSecond());
        assertEquals(size, statistics.getSentBytesLastMinute());

        assertEquals(1, statistics.getReceivedPackets());
        assertEquals(size, statistics.getReceivedBytes());
        assertEquals(1, statistics.getReceivedPacketsLastSecond());
        assertEquals(1, statistics.getReceivedPacketsLastMinute());
        assertEquals(size, statistics.getReceivedBytesLastSecond());
        assertEquals(size, statistics.getReceivedBytesLastMinute());

        // After 1.1s: expired from 1-second window, still inside 1-minute window.
        now.addAndGet(TimeUnit.MILLISECONDS.toNanos(1_100L));
        assertEquals(0, statistics.getSentPacketsLastSecond());
        assertEquals(0, statistics.getSentBytesLastSecond());
        assertEquals(1, statistics.getSentPacketsLastMinute());
        assertEquals(size, statistics.getSentBytesLastMinute());

        assertEquals(0, statistics.getReceivedPacketsLastSecond());
        assertEquals(0, statistics.getReceivedBytesLastSecond());
        assertEquals(1, statistics.getReceivedPacketsLastMinute());
        assertEquals(size, statistics.getReceivedBytesLastMinute());

        // After 60.1s: expired from both windows, while lifetime totals remain intact.
        now.addAndGet(TimeUnit.SECONDS.toNanos(59L));
        assertEquals(0, statistics.getSentPacketsLastMinute());
        assertEquals(0, statistics.getSentBytesLastMinute());
        assertEquals(0, statistics.getReceivedPacketsLastMinute());
        assertEquals(0, statistics.getReceivedBytesLastMinute());
        assertEquals(1, statistics.getSentPackets());
        assertEquals(size, statistics.getSentBytes());
        assertEquals(1, statistics.getReceivedPackets());
        assertEquals(size, statistics.getReceivedBytes());
    }

    public void testOutOfOrderCreationTimesAreRecheckedAtReadTime() {
        Packet older = createPingPacket();
        Packet newer = createPingPacket();
        long base = Math.max(older.getCreatedNanotime(), newer.getCreatedNanotime());
        AtomicLong now = new AtomicLong(base);
        PacketStatistics statistics = new PacketStatistics(now::get);

        // Record newer first, then older.
        statistics.processOutgoing(newer);
        statistics.processOutgoing(older);
        assertEquals(2, statistics.getSentPacketsLastSecond());

        // Advance past 1s relative to older, ensuring read-time filtering stays accurate.
        now.set(older.getCreatedNanotime() + TimeUnit.SECONDS.toNanos(1L) + 1L);
        int expectedInSecond = (now.get() - newer.getCreatedNanotime() <= TimeUnit.SECONDS.toNanos(1L)) ? 1 : 0;
        assertEquals(expectedInSecond, statistics.getSentPacketsLastSecond());
        assertEquals(2, statistics.getSentPacketsLastMinute());
    }
}
