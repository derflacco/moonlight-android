package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;

import com.limelight.TestLogSuppressor;
import com.limelight.binding.input.PaddleMap;
import com.limelight.nvstream.input.ControllerPacket;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@Config(sdk = 33, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class BackButtonMappingPreferenceTest {
    private static final String TOGGLE = "checkbox_enable_back_button_mapping";
    private static final String CONTROLLER = PaddleMap.controllerKey(0x046d, 0x0af9, "AIR X Controller");
    private static final int KEYCODE_UNKNOWN = 0;

    private Context context;
    private SharedPreferences prefs;
    private String savedMapping;

    @BeforeClass
    public static void suppressInvalidIdLogs() {
        TestLogSuppressor.install();
    }

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().commit();

        PaddleMap map = PaddleMap.parse("");
        map.set(CONTROLLER, 1, KEYCODE_UNKNOWN, 621);
        PreferenceConfiguration.writePaddleMap(context, map);
        savedMapping = map.serialize();
        assertEquals(savedMapping, prefs.getString("paddle_map", null));
    }

    @Test
    public void mappingIsOffByDefaultEvenWithSavedMappings() {
        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);

        assertFalse(config.enableBackButtonMapping);
        assertEquals(0, config.paddleMap.paddleFlags(CONTROLLER));
    }

    @Test
    public void savedMappingsAreUsedWhenEnabled() {
        prefs.edit().putBoolean(TOGGLE, true).commit();

        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);

        assertTrue(config.enableBackButtonMapping);
        assertEquals(ControllerPacket.PADDLE1_FLAG, config.paddleMap.paddleFlags(CONTROLLER));
    }

    @Test
    public void turningMappingOffKeepsSavedMappings() {
        prefs.edit().putBoolean(TOGGLE, true).commit();
        PreferenceConfiguration.readPreferences(context);

        prefs.edit().putBoolean(TOGGLE, false).commit();
        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);

        assertEquals(0, config.paddleMap.paddleFlags(CONTROLLER));
        assertEquals(savedMapping, prefs.getString("paddle_map", null));
        assertEquals(ControllerPacket.PADDLE1_FLAG,
                PreferenceConfiguration.readPaddleMap(context).paddleFlags(CONTROLLER));
    }
}
