package com.limelight.binding.input;

import com.limelight.nvstream.input.ControllerPacket;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * User-defined mapping of extra controller buttons (for example the back buttons
 * on Android handhelds) to the four Moonlight paddles.
 *
 * Mappings are kept per controller, identified by vendor ID, product ID and name.
 * A button is identified by its Android key code, or by its evdev scan code when
 * Android reports it as KEYCODE_UNKNOWN.
 *
 * This class deliberately uses no Android APIs so it can be unit tested on the JVM.
 */
public class PaddleMap {
    // Mirrors android.view.KeyEvent.KEYCODE_UNKNOWN
    private static final int KEYCODE_UNKNOWN = 0;
    // Mirror android.view.InputDevice.SOURCE_GAMEPAD and SOURCE_JOYSTICK
    private static final int SOURCE_GAMEPAD = 0x00000401;
    private static final int SOURCE_JOYSTICK = 0x01000010;
    // Mirrors android.view.KeyEvent.FLAG_FALLBACK
    private static final int FLAG_FALLBACK = 0x400;

    private static final int PADDLE_COUNT = 4;

    private static class Button {
        final int keyCode;
        final int scanCode;

        Button(int keyCode, int scanCode) {
            this.keyCode = keyCode;
            this.scanCode = scanCode;
        }

        boolean matches(int keyCode, int scanCode) {
            if (this.keyCode != KEYCODE_UNKNOWN) {
                return this.keyCode == keyCode;
            }
            return keyCode == KEYCODE_UNKNOWN && this.scanCode == scanCode;
        }
    }

    // Controller key -> buttons for paddles 1-4 (index 0 unused)
    private final Map<String, Button[]> controllers = new TreeMap<>();

    private PaddleMap() {}

    public static String controllerKey(int vendorId, int productId, String name) {
        return String.format(Locale.ROOT, "%04x:%04x:", vendorId & 0xFFFF, productId & 0xFFFF) +
                (name != null ? name : "");
    }

    /**
     * @return the controller name part of a key made by {@link #controllerKey(int, int, String)}
     */
    public static String controllerName(String controllerKey) {
        // "vvvv:pppp:" prefix is always 10 characters
        return controllerKey.length() >= 10 ? controllerKey.substring(10) : "";
    }

    /**
     * @return the keys of all controllers that have at least one mapped paddle, in a stable order
     */
    public Set<String> controllerKeys() {
        return Collections.unmodifiableSet(controllers.keySet());
    }

    public static int flagForPaddle(int paddle) {
        switch (paddle) {
            case 1:
                return ControllerPacket.PADDLE1_FLAG;
            case 2:
                return ControllerPacket.PADDLE2_FLAG;
            case 3:
                return ControllerPacket.PADDLE3_FLAG;
            case 4:
                return ControllerPacket.PADDLE4_FLAG;
            default:
                return 0;
        }
    }

    /**
     * @return true if a key event with these device sources and event flags is a real gamepad
     * button press that can be mapped. Fallback keys that Android synthesizes from unhandled
     * stick or hat motion (DPAD keys with FLAG_FALLBACK) are rejected.
     */
    public static boolean isLearnableEvent(int inputDeviceSources, int keyEventFlags) {
        return (keyEventFlags & FLAG_FALLBACK) == 0 && isLearnableSource(inputDeviceSources);
    }

    public static boolean isLearnableSource(int inputDeviceSources) {
        return (inputDeviceSources & SOURCE_GAMEPAD) == SOURCE_GAMEPAD ||
                (inputDeviceSources & SOURCE_JOYSTICK) == SOURCE_JOYSTICK;
    }

    public static PaddleMap parse(String stored) {
        PaddleMap map = new PaddleMap();
        if (stored == null || stored.isEmpty()) {
            return map;
        }

        // One mapping per line: <encoded controller key> TAB <paddle> TAB <key code> TAB <scan code>
        for (String line : stored.split("\n")) {
            String[] fields = line.split("\t");
            if (fields.length != 4) {
                continue;
            }
            try {
                String controllerKey = URLDecoder.decode(fields[0], "UTF-8");
                int paddle = Integer.parseInt(fields[1]);
                int keyCode = Integer.parseInt(fields[2]);
                int scanCode = Integer.parseInt(fields[3]);
                if (paddle >= 1 && paddle <= PADDLE_COUNT) {
                    map.set(controllerKey, paddle, keyCode, scanCode);
                }
            } catch (IllegalArgumentException | UnsupportedEncodingException ignored) {
                // Skip malformed entries rather than losing the whole mapping
            }
        }
        return map;
    }

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Button[]> entry : controllers.entrySet()) {
            String encodedKey;
            try {
                encodedKey = URLEncoder.encode(entry.getKey(), "UTF-8");
            } catch (UnsupportedEncodingException e) {
                throw new IllegalStateException(e);
            }
            Button[] buttons = entry.getValue();
            for (int paddle = 1; paddle <= PADDLE_COUNT; paddle++) {
                if (buttons[paddle] != null) {
                    sb.append(encodedKey).append('\t')
                            .append(paddle).append('\t')
                            .append(buttons[paddle].keyCode).append('\t')
                            .append(buttons[paddle].scanCode).append('\n');
                }
            }
        }
        return sb.toString();
    }

    public void set(String controllerKey, int paddle, int keyCode, int scanCode) {
        if (paddle < 1 || paddle > PADDLE_COUNT) {
            throw new IllegalArgumentException("Paddle must be 1-4: " + paddle);
        }

        Button[] buttons = controllers.get(controllerKey);
        if (buttons == null) {
            buttons = new Button[PADDLE_COUNT + 1];
            controllers.put(controllerKey, buttons);
        }

        // A button can only drive one paddle, so remove it from any other paddle first
        for (int i = 1; i <= PADDLE_COUNT; i++) {
            if (buttons[i] != null && buttons[i].matches(keyCode, scanCode)) {
                buttons[i] = null;
            }
        }
        buttons[paddle] = new Button(keyCode, scanCode);
    }

    public void clear(String controllerKey, int paddle) {
        Button[] buttons = controllers.get(controllerKey);
        if (buttons == null || paddle < 1 || paddle > PADDLE_COUNT) {
            return;
        }
        buttons[paddle] = null;
        for (int i = 1; i <= PADDLE_COUNT; i++) {
            if (buttons[i] != null) {
                return;
            }
        }
        controllers.remove(controllerKey);
    }

    /**
     * @return the paddle (1-4) mapped to this button on this controller, or 0 if none
     */
    public int paddleFor(String controllerKey, int keyCode, int scanCode) {
        Button[] buttons = controllers.get(controllerKey);
        if (buttons == null) {
            return 0;
        }
        for (int paddle = 1; paddle <= PADDLE_COUNT; paddle++) {
            if (buttons[paddle] != null && buttons[paddle].matches(keyCode, scanCode)) {
                return paddle;
            }
        }
        return 0;
    }

    /**
     * @return the ControllerPacket PADDLEn_FLAG bits for the paddles mapped on this controller
     */
    public int paddleFlags(String controllerKey) {
        Button[] buttons = controllers.get(controllerKey);
        if (buttons == null) {
            return 0;
        }
        int flags = 0;
        for (int paddle = 1; paddle <= PADDLE_COUNT; paddle++) {
            if (buttons[paddle] != null) {
                flags |= flagForPaddle(paddle);
            }
        }
        return flags;
    }

    /**
     * @return {key code, scan code} of the button mapped to this paddle, or null if none.
     * The key code is KEYCODE_UNKNOWN (0) when the button is matched by its scan code.
     */
    public int[] binding(String controllerKey, int paddle) {
        Button[] buttons = controllers.get(controllerKey);
        if (buttons == null || paddle < 1 || paddle > PADDLE_COUNT || buttons[paddle] == null) {
            return null;
        }
        return new int[] {buttons[paddle].keyCode, buttons[paddle].scanCode};
    }
}
