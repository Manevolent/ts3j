package com.github.manevolent.ts3j.protocol.socket.client;

import com.github.manevolent.ts3j.protocol.NetworkPacket;
import com.github.manevolent.ts3j.protocol.client.ClientConnectionState;
import com.github.manevolent.ts3j.protocol.packet.PacketBody;
import com.github.manevolent.ts3j.protocol.packet.PacketBody4Ping;
import junit.framework.TestCase;

import java.io.EOFException;
import java.net.SocketTimeoutException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class AbstractTeamspeakClientSocketDeadlinesTest extends TestCase {

    public void testWaitForStateUsesMonotonicClockAcrossSignedWrap() throws Exception {
        ProbeSocket socket = new ProbeSocket();
        socket.waitForState(ClientConnectionState.DISCONNECTED, 0);

        try {
            socket.waitForState(ClientConnectionState.CONNECTED, 1);
            fail("Expected TimeoutException when state never changes");
        } catch (TimeoutException expected) {
            assertEquals("wait did not finish at its injected monotonic deadline", 3, socket.clockReads);
        }
    }

    public void testKeepaliveAndTimeoutUseMonotonicClockAcrossSignedWrap() throws Exception {
        KeepaliveSocket socket = new KeepaliveSocket();
        ExecutorService listeners = Executors.newSingleThreadExecutor();
        socket.setCommandExecutorService(listeners);
        try {
            socket.setState(ClientConnectionState.CONNECTING);
            socket.setState(ClientConnectionState.CONNECTED);
            try {
                socket.readPacket();
                fail("Expected EOFException once idle timeout disconnects the socket");
            } catch (EOFException expected) {
                assertEquals(ClientConnectionState.DISCONNECTED, socket.getState());
                assertEquals(1, socket.pingCount);
            }
        } finally {
            socket.setState(ClientConnectionState.DISCONNECTED);
            listeners.shutdownNow();
        }
    }

    private static final class ProbeSocket extends LocalTeamspeakClientSocket {
        int clockReads;

        @Override
        protected long monotonicNanos() {
            // Cross Long.MAX_VALUE within a single wait.
            return Long.MAX_VALUE - 500_000L + ((clockReads++ - 1L) * 1_000_000L);
        }
    }

    private static final class KeepaliveSocket extends LocalTeamspeakClientSocket {
        long nanos = Long.MAX_VALUE - 100_000L;
        int pingCount;

        @Override
        protected void start() {
            // Drive readPacket() synchronously without spawning background threads.
        }

        @Override
        protected long monotonicNanos() {
            return nanos;
        }

        @Override
        public void writePacket(PacketBody body) {
            if (body instanceof PacketBody4Ping) {
                pingCount++;
            }
        }

        @Override
        protected NetworkPacket readNetworkPacket(int timeoutMs) throws SocketTimeoutException {
            assertTrue("invalid keepalive read budget: " + timeoutMs, timeoutMs >= 1 && timeoutMs <= 1_000);
            nanos += TimeUnit.MILLISECONDS.toNanos(TIMEOUT);
            throw new SocketTimeoutException("fixture peer is idle");
        }
    }
}
