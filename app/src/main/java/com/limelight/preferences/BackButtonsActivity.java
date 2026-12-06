package com.limelight.preferences;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.limelight.R;
import com.limelight.binding.input.PaddleMap;
import com.limelight.utils.UiHelper;

/**
 * Lets the user map any controller button (for example a handheld's back buttons)
 * to one of the four Moonlight paddles, by pressing it.
 */
public class BackButtonsActivity extends Activity {
    private static final int[] PADDLE_TITLES = {
            R.string.back_buttons_paddle1,
            R.string.back_buttons_paddle2,
            R.string.back_buttons_paddle3,
            R.string.back_buttons_paddle4,
    };

    private PaddleMap paddleMap;
    private ArrayAdapter<Integer> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        UiHelper.setLocale(this);

        paddleMap = PreferenceConfiguration.readPaddleMap(this);

        ListView list = new ListView(this);
        TextView help = new TextView(this);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        help.setPadding(padding, padding, padding, padding);
        help.setText(R.string.back_buttons_help);
        list.addHeaderView(help, null, false);

        adapter = new ArrayAdapter<Integer>(this, android.R.layout.simple_list_item_2, android.R.id.text1,
                new Integer[] {1, 2, 3, 4}) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                int paddle = getItem(position);
                ((TextView) view.findViewById(android.R.id.text1)).setText(PADDLE_TITLES[paddle - 1]);
                ((TextView) view.findViewById(android.R.id.text2)).setText(describePaddle(paddle));
                return view;
            }
        };
        list.setAdapter(adapter);

        list.setOnItemClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof Integer) {
                learnPaddle((Integer) item);
            }
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            Object item = parent.getItemAtPosition(position);
            if (item instanceof Integer) {
                clearPaddle((Integer) item);
                return true;
            }
            return false;
        });

        setContentView(list);

        UiHelper.notifyNewRootView(this);
        UiHelper.applyStatusBarPadding(list);
    }

    private String describePaddle(int paddle) {
        StringBuilder sb = new StringBuilder();
        for (String controllerKey : paddleMap.controllerKeys()) {
            int[] binding = paddleMap.binding(controllerKey, paddle);
            if (binding != null) {
                String button = binding[0] != KeyEvent.KEYCODE_UNKNOWN ?
                        getString(R.string.back_buttons_key_code, binding[0]) :
                        getString(R.string.back_buttons_scan_code, binding[1]);
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(PaddleMap.controllerName(controllerKey)).append(": ").append(button);
            }
        }
        return sb.length() > 0 ? sb.toString() : getString(R.string.back_buttons_not_set);
    }

    private void clearPaddle(int paddle) {
        for (String controllerKey : paddleMap.controllerKeys().toArray(new String[0])) {
            paddleMap.clear(controllerKey, paddle);
        }
        save();
        Toast.makeText(this, getString(R.string.back_buttons_cleared, getString(PADDLE_TITLES[paddle - 1])),
                Toast.LENGTH_SHORT).show();
    }

    private void learnPaddle(int paddle) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.back_buttons_press_title)
                .setMessage(getString(R.string.back_buttons_press_message, getString(PADDLE_TITLES[paddle - 1])))
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    d.dismiss();
                }
                return true;
            }

            InputDevice device = event.getDevice();
            if (device == null || !PaddleMap.isLearnableEvent(device.getSources(), event.getFlags())) {
                // Ignore touchscreens, keyboards, other non-gamepad input, and
                // DPAD keys that Android synthesizes from stick or hat motion
                return false;
            }

            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                String controllerKey = PaddleMap.controllerKey(
                        device.getVendorId(), device.getProductId(), device.getName());
                paddleMap.set(controllerKey, paddle, event.getKeyCode(), event.getScanCode());
                save();
                d.dismiss();
            }
            return true;
        });

        dialog.show();
    }

    private void save() {
        PreferenceConfiguration.writePaddleMap(this, paddleMap);
        adapter.notifyDataSetChanged();
    }
}
