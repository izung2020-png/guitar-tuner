package com.izung.guitartuner;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Process;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.graphics.Color;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_MIC = 41;
    private static final int SAMPLE_RATE = 44100;
    private volatile boolean listening = false;
    private Thread audioThread;
    private TextView noteView, frequencyView, centsView, adviceView, statusView;
    private Button toggleButton;

    private static final String[] NOTES = {"C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B"};
    private static final String[] STRINGS = {"E2", "A2", "D3", "G3", "B3", "E4"};
    private static final double[] STRING_HZ = {82.4069, 110.0, 146.832, 195.998, 246.942, 329.628};

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        updateStatus("Tekan MULAI untuk mulai tuning.");
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(28, 36, 28, 28);
        root.setBackgroundColor(Color.rgb(15, 23, 42));

        TextView title = text("GUITAR TUNER", 25, Color.WHITE, true);
        root.addView(title);
        TextView subtitle = text("Stem gitar dengan mikrofon HP", 14, Color.LTGRAY, false);
        root.addView(subtitle);

        noteView = text("--", 76, Color.rgb(74, 222, 128), true);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = 42;
        noteView.setGravity(Gravity.CENTER);
        root.addView(noteView, noteParams);

        frequencyView = text("-- Hz", 22, Color.WHITE, true);
        root.addView(frequencyView);
        centsView = text("0 cents", 18, Color.LTGRAY, false);
        root.addView(centsView);

        adviceView = text("Petik satu senar", 20, Color.WHITE, true);
        LinearLayout.LayoutParams adviceParams = new LinearLayout.LayoutParams(-1, -2);
        adviceParams.topMargin = 26;
        adviceView.setGravity(Gravity.CENTER);
        root.addView(adviceView, adviceParams);

        TextView tuning = text("TUNING STANDAR", 13, Color.rgb(148, 163, 184), true);
        LinearLayout.LayoutParams tuningParams = new LinearLayout.LayoutParams(-1, -2);
        tuningParams.topMargin = 35;
        tuning.setGravity(Gravity.CENTER);
        root.addView(tuning, tuningParams);
        TextView strings = text("E2     A2     D3     G3     B3     E4", 17, Color.WHITE, true);
        strings.setGravity(Gravity.CENTER);
        root.addView(strings);

        toggleButton = new Button(this);
        toggleButton.setText("MULAI");
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, -2);
        buttonParams.topMargin = 35;
        root.addView(toggleButton, buttonParams);
        toggleButton.setOnClickListener(v -> {
            if (listening) stopListening();
            else requestAndStart();
        });

        statusView = text("", 13, Color.LTGRAY, false);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = 18;
        statusView.setGravity(Gravity.CENTER);
        root.addView(statusView, statusParams);
        setContentView(root);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private void requestAndStart() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MIC);
        } else startListening();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_MIC) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startListening();
            else updateStatus("Izin mikrofon diperlukan untuk mendeteksi nada.");
        }
    }

    private void startListening() {
        if (listening) return;
        final int minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBuffer == AudioRecord.ERROR || minBuffer == AudioRecord.ERROR_BAD_VALUE) {
            updateStatus("Mikrofon tidak dapat diinisialisasi pada perangkat ini.");
            return;
        }
        listening = true;
        toggleButton.setText("BERHENTI");
        updateStatus("Mendengarkan... petik satu senar.");
        audioThread = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            AudioRecord recorder = null;
            try {
                recorder = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        Math.max(minBuffer, 4096));
                if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                    runOnUiThread(() -> updateStatus("Gagal mengakses mikrofon."));
                    listening = false;
                    return;
                }
                short[] buffer = new short[4096];
                recorder.startRecording();
                while (listening) {
                    int count = recorder.read(buffer, 0, buffer.length);
                    if (count > 0) {
                        double frequency = detectPitch(buffer, count);
                        if (frequency > 0) {
                            final double detected = frequency;
                            runOnUiThread(() -> showPitch(detected));
                        }
                    }
                }
            } catch (SecurityException e) {
                runOnUiThread(() -> updateStatus("Izin mikrofon tidak tersedia."));
            } catch (Exception e) {
                runOnUiThread(() -> updateStatus("Terjadi masalah saat membaca mikrofon."));
            } finally {
                if (recorder != null) {
                    try { if (recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) recorder.stop(); } catch (Exception ignored) {}
                    recorder.release();
                }
                listening = false;
                runOnUiThread(() -> {
                    toggleButton.setText("MULAI");
                    if (!isFinishing()) updateStatus("Tuning dihentikan.");
                });
            }
        });
        audioThread.start();
    }

    private void stopListening() {
        listening = false;
        toggleButton.setText("MULAI");
    }

    private double detectPitch(short[] data, int length) {
        int size = Math.min(length, 4096);
        double mean = 0;
        for (int i = 0; i < size; i++) mean += data[i];
        mean /= size;
        double[] samples = new double[size];
        double energy = 0;
        for (int i = 0; i < size; i++) {
            samples[i] = data[i] - mean;
            energy += samples[i] * samples[i];
        }
        if (energy / size < 100000) return -1;

        int minLag = SAMPLE_RATE / 380;
        int maxLag = SAMPLE_RATE / 65;
        maxLag = Math.min(maxLag, size / 2);
        double best = 0;
        int bestLag = -1;
        for (int lag = minLag; lag <= maxLag; lag++) {
            double corr = 0;
            for (int i = 0; i < size - lag; i++) corr += samples[i] * samples[i + lag];
            if (corr > best) {
                best = corr;
                bestLag = lag;
            }
        }
        if (bestLag < 0 || best < energy * 0.12) return -1;
        return (double) SAMPLE_RATE / bestLag;
    }

    private void showPitch(double hz) {
        if (!listening || hz < 60 || hz > 400) return;
        double midi = 69 + 12 * (Math.log(hz / 440.0) / Math.log(2));
        int rounded = (int) Math.round(midi);
        int noteIndex = ((rounded % 12) + 12) % 12;
        int octave = Math.floorDiv(rounded, 12) - 1;
        double target = 440.0 * Math.pow(2, (rounded - 69) / 12.0);
        double cents = 1200 * (Math.log(hz / target) / Math.log(2));

        noteView.setText(NOTES[noteIndex] + octave);
        frequencyView.setText(String.format(Locale.US, "%.1f Hz", hz));
        centsView.setText(String.format(Locale.US, "%+.0f cents", cents));

        if (Math.abs(cents) <= 5) {
            adviceView.setText("✓ PAS — sudah tepat");
            adviceView.setTextColor(Color.rgb(74, 222, 128));
        } else if (cents < 0) {
            adviceView.setText("Terlalu rendah — kencangkan");
            adviceView.setTextColor(Color.rgb(251, 191, 36));
        } else {
            adviceView.setText("Terlalu tinggi — kendurkan");
            adviceView.setTextColor(Color.rgb(251, 191, 36));
        }
    }

    private void updateStatus(String value) {
        if (statusView != null) statusView.setText(value);
    }

    @Override
    protected void onDestroy() {
        listening = false;
        super.onDestroy();
    }
}
