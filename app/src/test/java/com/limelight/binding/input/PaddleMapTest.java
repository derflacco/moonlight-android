package com.limelight.binding.input;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.limelight.nvstream.input.ControllerPacket;

import org.junit.Test;

public class PaddleMapTest {
    private static final int KEYCODE_UNKNOWN = 0;
    private static final int KEYCODE_BUTTON_THUMBL = 106;

    private static final String POCKET_MAX = PaddleMap.controllerKey(0x046d, 0x0af9, "AIR X Controller");
    private static final String XBOX = PaddleMap.controllerKey(0x045e, 0x0b13, "Xbox");

    @Test
    public void scanCodeMapsToPaddle() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 2, KEYCODE_UNKNOWN, 620);
        assertEquals(2, m.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 620));
        assertEquals(0, m.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 621));
    }

    @Test
    public void keyCodeMatchesWhenKnown() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_BUTTON_THUMBL, 317);
        assertEquals(1, m.paddleFor(POCKET_MAX, KEYCODE_BUTTON_THUMBL, 999));
    }

    @Test
    public void paddleFlagsReportsMappedOnly() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 621);
        m.set(POCKET_MAX, 2, KEYCODE_UNKNOWN, 620);
        assertEquals(ControllerPacket.PADDLE1_FLAG | ControllerPacket.PADDLE2_FLAG, m.paddleFlags(POCKET_MAX));
    }

    @Test
    public void otherControllerUnaffected() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 620);
        assertEquals(0, m.paddleFor(XBOX, KEYCODE_UNKNOWN, 620));
        assertEquals(0, m.paddleFlags(XBOX));
    }

    @Test
    public void unmappedControllerKeepsKnownPaddles() {
        PaddleMap m = PaddleMap.parse("");
        // 0x2c4 (BTN_TRIGGER_HAPPY5) must stay with ControllerHandler's existing paddle path
        assertEquals(0, m.paddleFor(XBOX, KEYCODE_UNKNOWN, 0x2c4));
        assertEquals(0, m.paddleFlags(XBOX));
    }

    @Test
    public void reassigningButtonMovesIt() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 620);
        m.set(POCKET_MAX, 3, KEYCODE_UNKNOWN, 620);
        assertEquals(3, m.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 620));
        assertEquals(0, m.paddleFlags(POCKET_MAX) & ControllerPacket.PADDLE1_FLAG);
        assertEquals(ControllerPacket.PADDLE3_FLAG, m.paddleFlags(POCKET_MAX));
    }

    @Test
    public void clearRemovesPaddle() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 620);
        m.clear(POCKET_MAX, 1);
        assertEquals(0, m.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 620));
        assertEquals(0, m.paddleFlags(POCKET_MAX));
    }

    @Test
    public void roundTrip() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 2, KEYCODE_UNKNOWN, 620);
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 621);
        m.set(XBOX, 4, KEYCODE_BUTTON_THUMBL, 317);
        PaddleMap r = PaddleMap.parse(m.serialize());
        assertEquals(2, r.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 620));
        assertEquals(1, r.paddleFor(POCKET_MAX, KEYCODE_UNKNOWN, 621));
        assertEquals(4, r.paddleFor(XBOX, KEYCODE_BUTTON_THUMBL, 0));
        assertEquals(m.paddleFlags(POCKET_MAX), r.paddleFlags(POCKET_MAX));
        assertEquals(m.paddleFlags(XBOX), r.paddleFlags(XBOX));
    }

    @Test
    public void roundTripWithAwkwardControllerName() {
        String odd = PaddleMap.controllerKey(0x1234, 0xabcd, "Pad\t|;=,\nName é");
        PaddleMap m = PaddleMap.parse("");
        m.set(odd, 4, KEYCODE_UNKNOWN, 0x2c7);
        assertEquals(4, PaddleMap.parse(m.serialize()).paddleFor(odd, KEYCODE_UNKNOWN, 0x2c7));
    }

    @Test
    public void parseGarbageGivesEmptyMap() {
        assertEquals(0, PaddleMap.parse("%%%\n1:x").paddleFlags(POCKET_MAX));
        assertEquals(0, PaddleMap.parse(null).paddleFlags(POCKET_MAX));
        assertEquals(0, PaddleMap.parse("").paddleFlags(POCKET_MAX));
    }

    @Test
    public void flagForPaddleMapsOneToFour() {
        assertEquals(ControllerPacket.PADDLE1_FLAG, PaddleMap.flagForPaddle(1));
        assertEquals(ControllerPacket.PADDLE2_FLAG, PaddleMap.flagForPaddle(2));
        assertEquals(ControllerPacket.PADDLE3_FLAG, PaddleMap.flagForPaddle(3));
        assertEquals(ControllerPacket.PADDLE4_FLAG, PaddleMap.flagForPaddle(4));
        assertEquals(0, PaddleMap.flagForPaddle(0));
        assertEquals(0, PaddleMap.flagForPaddle(5));
    }

    @Test
    public void bindingReturnsKeyAndScanCode() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 2, KEYCODE_UNKNOWN, 620);
        org.junit.Assert.assertArrayEquals(new int[] {KEYCODE_UNKNOWN, 620}, m.binding(POCKET_MAX, 2));
        org.junit.Assert.assertNull(m.binding(POCKET_MAX, 1));
        org.junit.Assert.assertNull(m.binding(XBOX, 2));
        org.junit.Assert.assertNull(m.binding(POCKET_MAX, 5));
    }

    @Test
    public void controllerKeysListsOnlyMappedControllers() {
        PaddleMap m = PaddleMap.parse("");
        m.set(POCKET_MAX, 1, KEYCODE_UNKNOWN, 620);
        m.set(XBOX, 2, KEYCODE_BUTTON_THUMBL, 317);
        m.clear(XBOX, 2);
        assertEquals(java.util.Collections.singletonList(POCKET_MAX), new java.util.ArrayList<>(m.controllerKeys()));
    }

    @Test
    public void controllerNameStripsIds() {
        assertEquals("AIR X Controller", PaddleMap.controllerName(POCKET_MAX));
        assertEquals("", PaddleMap.controllerName(PaddleMap.controllerKey(1, 2, null)));
    }

    @Test
    public void learnRejectsFallbackKeysFromSticks() {
        // Android synthesizes DPAD keys with FLAG_FALLBACK (0x400) from unhandled stick/hat motion
        assertFalse(PaddleMap.isLearnableEvent(0x401 /* SOURCE_GAMEPAD */, 0x400 /* FLAG_FALLBACK */));
        assertTrue(PaddleMap.isLearnableEvent(0x401 /* SOURCE_GAMEPAD */, 0x8 /* FLAG_FROM_SYSTEM */));
        assertFalse(PaddleMap.isLearnableEvent(0x1002 /* SOURCE_TOUCHSCREEN */, 0));
    }

    @Test
    public void learnRejectsNonGamepadSource() {
        assertFalse(PaddleMap.isLearnableSource(0x1002 /* SOURCE_TOUCHSCREEN */));
        assertFalse(PaddleMap.isLearnableSource(0x101 /* SOURCE_KEYBOARD */));
        assertTrue(PaddleMap.isLearnableSource(0x401 /* SOURCE_GAMEPAD */));
        assertTrue(PaddleMap.isLearnableSource(0x1000010 /* SOURCE_JOYSTICK */));
    }
}
