package com.github.manevolent.ts3j.protocol.packet.handler.client;

import junit.framework.TestCase;
import org.junit.Assert;

import java.math.BigInteger;

public class LocalClientHandlerConnectingTest extends TestCase {

    public void testEncodeUnsignedZeroAndShortValues() {
        // Reproduces issue #42 (e.g. x = 1, n = 1 -> modPow = 0, 1-byte array)
        BigInteger zeroSolution = BigInteger.ONE.modPow(BigInteger.valueOf(2L).pow(1000), BigInteger.ONE);
        Assert.assertArrayEquals(new byte[64], LocalClientHandlerConnecting.encodeUnsigned(zeroSolution, 64));

        Assert.assertArrayEquals(
                new byte[] {0, 0, 0, 1},
                LocalClientHandlerConnecting.encodeUnsigned(BigInteger.ONE, 4)
        );
    }

    public void testEncodeUnsignedSignBitBoundary() {
        Assert.assertArrayEquals(
                new byte[] {(byte) 0x80, 0},
                LocalClientHandlerConnecting.encodeUnsigned(BigInteger.valueOf(0x8000L), 2)
        );
        Assert.assertArrayEquals(
                new byte[] {0, (byte) 0x80},
                LocalClientHandlerConnecting.encodeUnsigned(BigInteger.valueOf(0x80L), 2)
        );
        Assert.assertArrayEquals(
                new byte[] {(byte) 0xff, (byte) 0xff},
                LocalClientHandlerConnecting.encodeUnsigned(BigInteger.valueOf(0xffffL), 2)
        );

        // 64-byte unsigned value with MSB set (BigInteger.toByteArray() has 65 bytes with leading 0x00)
        byte[] full64 = new byte[64];
        full64[0] = (byte) 0x80;
        full64[63] = 0x01;
        Assert.assertArrayEquals(
                full64,
                LocalClientHandlerConnecting.encodeUnsigned(new BigInteger(1, full64), 64)
        );
    }

    public void testEncodeUnsignedRejectsOutOfRange() {
        expectIllegalArgument(BigInteger.valueOf(0x10000L), 2);
        expectIllegalArgument(BigInteger.valueOf(-1), 2);
        expectIllegalArgument(BigInteger.ZERO, 0);
    }

    private static void expectIllegalArgument(BigInteger value, int width) {
        try {
            LocalClientHandlerConnecting.encodeUnsigned(value, width);
            fail("Expected IllegalArgumentException for value=" + value + ", width=" + width);
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
