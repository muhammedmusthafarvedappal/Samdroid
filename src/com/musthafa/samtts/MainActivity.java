package com.musthafa.samtts;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.musthafa.samtts.sam.Sam;
import com.musthafa.samtts.sam.Text;

/**
 * The screen: a box to type in, a Speak button and a Stop button, the six voices, and the five
 * sliders the add-on has. Everything here is a real control with its own name, one control to a
 * row, and nothing is said twice.
 */
public class MainActivity extends Activity {

    private EditText input;
    private TextView status;
    private Button voiceButton;
    private final Speaker speaker = new Speaker();
    private Thread worker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("SAM (retro)");
        title.setTextSize(26f);
        title.setPadding(0, 0, 0, Ui.dp(this, 4));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Software Automatic Mouth, 1982, in your phone.");
        subtitle.setTextSize(16f);
        subtitle.setPadding(0, 0, 0, Ui.dp(this, 12));
        root.addView(subtitle);

        input = new EditText(this);
        input.setHint("Type something to speak");
        input.setMinHeight(Ui.dp(this, 120));
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        input.setTextSize(18f);
        root.addView(input);

        Button speak = Ui.button(this, "Speak", new View.OnClickListener() {
            public void onClick(View v) {
                speakTyped();
            }
        });
        root.addView(speak);

        Button stop = Ui.button(this, "Stop", new View.OnClickListener() {
            public void onClick(View v) {
                stopSpeaking();
                status.setText("Stopped.");
            }
        });
        root.addView(stop);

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

        Button systemSettings = Ui.button(this, "Android text to speech settings", new View.OnClickListener() {
            public void onClick(View v) {
                openSystemTtsSettings();
            }
        });
        root.addView(systemSettings);

        Button about = Ui.button(this, "About", new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });
        root.addView(about);

        Button close = Ui.button(this, "Close", new View.OnClickListener() {
            public void onClick(View v) {
                stopSpeaking();
                finish();
            }
        });
        root.addView(close);

        status = new TextView(this);
        status.setTextSize(16f);
        status.setPadding(0, Ui.dp(this, 12), 0, 0);
        root.addView(status);

        setContentView(scroll);
        Ui.polish(this, scroll);
    }

    private String voiceLabel() {
        return "Voice: " + Prefs.VOICE_LABELS[Prefs.voiceIndex(this)];
    }

    private void addSlider(LinearLayout root, final String name, final String key) {
        LinearLayout box = Ui.slider(this, name, Prefs.slider(this, key), new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                Prefs.setSlider(MainActivity.this, key, progress);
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
                Prefs.setVoiceIndex(MainActivity.this, which);
                voiceButton.setText(voiceLabel());
                d.dismiss();
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void speakTyped() {
        final String typed = input.getText().toString().trim();
        if (typed.length() == 0) {
            status.setText("Type something first, then press Speak.");
            Toast.makeText(this, "Type something first, then press Speak.", Toast.LENGTH_SHORT).show();
            input.requestFocus();
            return;
        }
        stopSpeaking();
        status.setText("Speaking.");
        final int[] params = Prefs.engineParams(this);
        final int inflection = Prefs.inflection(this);
        worker = new Thread(new Runnable() {
            public void run() {
                java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                String rest = Text.expandNumbers(typed);
                while (rest != null && rest.trim().length() > 0) {
                    String[] piece = Text.take(rest, 190);
                    rest = piece[1];
                    if (piece[0].length() == 0) continue;
                    byte[] pcm = Sam.textToAudio(piece[0], params[0], params[1], params[2], params[3],
                            false, false, inflection);
                    if (pcm != null) {
                        try {
                            all.write(pcm);
                        } catch (java.io.IOException ignored) {
                        }
                    }
                    if (Thread.currentThread().isInterrupted()) return;
                }
                byte[] joined = all.toByteArray();
                if (joined.length > 0) speaker.play(joined);
            }
        }, "sam-speak");
        worker.start();
    }

    private void stopSpeaking() {
        speaker.stop();
        Thread t = worker;
        worker = null;
        if (t != null) t.interrupt();
    }

    private void openSystemTtsSettings() {
        try {
            startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Open Settings, then Accessibility, then Text to speech output.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onStop() {
        stopSpeaking();
        super.onStop();
    }
}
