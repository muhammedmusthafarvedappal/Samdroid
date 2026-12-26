package com.musthafa.samtts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The engine's own settings, the screen Android opens when someone presses the settings button
 * beside SAM in the phone's text to speech list. The voice and the five sliders, nothing else.
 */
public class SettingsActivity extends Activity {

    private Button voiceButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("SAM (retro) settings");
        title.setTextSize(24f);
        title.setPadding(0, 0, 0, Ui.dp(this, 12));
        root.addView(title);

        voiceButton = Ui.button(this, voiceLabel(), new View.OnClickListener() {
            public void onClick(View v) {
                chooseVoice();
            }
        });
        root.addView(voiceButton);

        addSlider(root, "Rate", Prefs.RATE);
        addSlider(root, "Pitch", Prefs.PITCH);
        addSlider(root, "Inflection", Prefs.INFLECTION);
        addSlider(root, "Mouth", Prefs.MOUTH);
        addSlider(root, "Throat", Prefs.THROAT);

        Button close = Ui.button(this, "Close", new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(close);

        setContentView(scroll);
        Ui.polish(this, scroll);
    }

    private String voiceLabel() {
        return "Voice: " + Prefs.VOICE_LABELS[Prefs.voiceIndex(this)];
    }

    private void addSlider(LinearLayout root, final String name, final String key) {
        LinearLayout box = Ui.slider(this, name, Prefs.slider(this, key), new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                Prefs.setSlider(SettingsActivity.this, key, progress);
            }

            public void onStartTrackingTouch(SeekBar bar) { }

            public void onStopTrackingTouch(SeekBar bar) { }
        });
        root.addView(box);
    }

    private void chooseVoice() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Voice");
        b.setSingleChoiceItems(Prefs.VOICE_LABELS, Prefs.voiceIndex(this), new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                Prefs.setVoiceIndex(SettingsActivity.this, which);
                voiceButton.setText(voiceLabel());
                d.dismiss();
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }
}
