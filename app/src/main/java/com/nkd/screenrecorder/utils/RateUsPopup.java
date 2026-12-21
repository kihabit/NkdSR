package com.nkd.screenrecorder.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nkd.screenrecorder.R;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Locale;

public class RateUsPopup {

    private static final String PLAY_URL =
            "https://play.google.com/store/apps/details?id=com.nkd.screenrecorder&hl=en_IN";

    public static View.OnClickListener showRateDialog(Context context) {
        showRateDialog(context, false);
        return null;
    }

    // secondTime = true: gift popup ke baad dobara khula popup
    private static void showRateDialog(Context context, boolean secondTime) {
        View rateView = LayoutInflater.from(context).inflate(R.layout.dialog_rate_us, null);

        RatingBar ratingBar = rateView.findViewById(R.id.ratingBar);
        TextView rateTitle = rateView.findViewById(R.id.rateTitle);
        Button submitButton = rateView.findViewById(R.id.submit_button);

        ratingBar.setOnRatingBarChangeListener((bar, rating, fromUser) -> {
            if (rating == 5) {
                submitButton.setText(R.string.rate_on_play_store);
                rateTitle.setText(R.string.rate_title_5_star);
            } else {
                submitButton.setText(R.string.submit_feedback);
                rateTitle.setText(R.string.rate_title_low);
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(rateView)
                .create();

        submitButton.setOnClickListener(v -> {
            int rating = (int) ratingBar.getRating();
            if (rating == 0) {
                Toast.makeText(context, R.string.rate_select_rating, Toast.LENGTH_SHORT).show();
                return;
            }

            DBHelper dbHelper = new DBHelper(context.getApplicationContext());
            if (!dbHelper.isRatingExists()) {
                dbHelper.insertRating(rating);
            } else if (dbHelper.getRating() < 5) {
                dbHelper.updateRating(rating);
            }

            dialog.dismiss();

            if (rating == 5) {
                openPlayStore(context);
            } else if (!secondTime && rating == 4) {
                showGiftDialog(context);              // gift popup sirf pehli baar
            } else {
                showFeedbackDialog(context, rating);  // baaki sab par feedback
            }
        });

        dialog.setOnCancelListener(d -> onIgnored(context));
        dialog.show();
    }

    private static void onIgnored(Context context) {
        DBHelper db = new DBHelper(context.getApplicationContext());
        if (!db.isRatingExists()) {
            db.insertRating(0); // 0 = ignored
        }
        if (context instanceof Activity) {
            try {
                context.getClass().getField("rateDialogIgnored").set(context, true);
                context.getClass().getField("globalClickCount").set(context, 0);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static void openPlayStore(Context context) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_URL)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.play_store_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private static void showGiftDialog(Context context) {
        new AlertDialog.Builder(context)
                .setTitle(R.string.rate_gift_title)
                .setMessage(R.string.rate_gift_message)
                .setCancelable(false)
                .setPositiveButton(R.string.rate_gift_ok, (d, w) -> {
                    d.dismiss();
                    showRateDialog(context, true);    // star popup dobara
                })
                .show();
    }

    private static boolean isInternetAvailable(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo network = cm.getActiveNetworkInfo();
        return network != null && network.isConnected();
    }

    private static void showFeedbackDialog(Context context, int rating) {
        final int MAX_CHAR = 200;

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 20);

        LinearLayout inputLayout = new LinearLayout(context);
        inputLayout.setOrientation(LinearLayout.HORIZONTAL);
        inputLayout.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final EditText input = new EditText(context);
        input.setHint(R.string.feedback_hint);
        input.setMinLines(3);
        input.setMaxLines(5);
        input.setSingleLine(false);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_CHAR)});

        final ImageView micButton = new ImageView(context);
        micButton.setImageResource(R.drawable.ic_mic_idle);
        micButton.setPadding(16, 16, 16, 16);
        micButton.setClickable(true);

        inputLayout.addView(input);
        inputLayout.addView(micButton);

        final TextView counter = new TextView(context);
        counter.setText(context.getString(R.string.feedback_counter, 0, MAX_CHAR));
        counter.setPadding(0, 10, 0, 0);

        final TextView micStatus = new TextView(context);
        micStatus.setTextColor(Color.GRAY);
        micStatus.setTextSize(14);
        micStatus.setPadding(0, 10, 0, 0);

        layout.addView(inputLayout);
        layout.addView(counter);
        layout.addView(micStatus);

        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                counter.setText(context.getString(R.string.feedback_counter, s.length(), MAX_CHAR));
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.feedback_title)
                .setView(layout)
                .setPositiveButton(R.string.submit, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button submitButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            submitButton.setOnClickListener(v -> {
                String feedback = input.getText().toString().trim();
                if (feedback.isEmpty()) {
                    input.setError(context.getString(R.string.feedback_empty));
                    return;
                }
                if (!isInternetAvailable(context)) {
                    Toast.makeText(context, R.string.rate_no_internet, Toast.LENGTH_LONG).show();
                    return;   // dialog khula rahega, text safe
                }
                submitButton.setEnabled(false);
                sendFeedback(context, feedback, rating, success -> {
                    if (success) {
                        Toast.makeText(context, R.string.feedback_thanks, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    } else {
                        Toast.makeText(context, R.string.feedback_failed, Toast.LENGTH_SHORT).show();
                        submitButton.setEnabled(true);
                    }
                });
            });
        });

        final SpeechRecognizer recognizer = SpeechRecognizer.isRecognitionAvailable(context)
                ? SpeechRecognizer.createSpeechRecognizer(context) : null;

        if (recognizer == null) {
            micButton.setVisibility(View.GONE);
        } else {
            Intent speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());

            micButton.setOnClickListener(v -> {
                micButton.setImageResource(R.drawable.ic_mic_active);
                micStatus.setText(R.string.mic_listening);

                recognizer.setRecognitionListener(new RecognitionListener() {
                    @Override public void onReadyForSpeech(Bundle params) {}
                    @Override public void onBeginningOfSpeech() {}
                    @Override public void onRmsChanged(float rmsdB) {}
                    @Override public void onBufferReceived(byte[] buffer) {}

                    @Override public void onEndOfSpeech() {
                        micButton.setImageResource(R.drawable.ic_mic_idle);
                        micStatus.setText(R.string.mic_processing);
                    }

                    @Override public void onError(int error) {
                        micButton.setImageResource(R.drawable.ic_mic_idle);
                        micStatus.setText(R.string.mic_error);
                    }

                    @Override public void onResults(Bundle results) {
                        ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                        if (matches != null && !matches.isEmpty()) {
                            input.setText(matches.get(0));
                            input.setSelection(input.getText().length());
                            micStatus.setText(R.string.mic_recognized);
                        }
                        micButton.setImageResource(R.drawable.ic_mic_idle);
                    }

                    @Override public void onPartialResults(Bundle partialResults) {}
                    @Override public void onEvent(int eventType, Bundle params) {}
                });

                recognizer.startListening(speechIntent);
            });
        }

        dialog.setOnDismissListener(d -> {
            if (recognizer != null) recognizer.destroy();
        });
        dialog.show();
    }

    private interface Callback {
        void onDone(boolean success);
    }

    private static void sendFeedback(Context context, String feedback, int rating, Callback callback) {
        new Thread(() -> {
            boolean ok = false;
            HttpURLConnection conn = null;
            try {
                String urlString = "https://xappforge.com/appapi/bvr_api.php?name="
                        + URLEncoder.encode("Screen recorder", "UTF-8")
                        + "&feedback=" + URLEncoder.encode(feedback, "UTF-8")
                        + "&rating=" + rating;
                conn = (HttpURLConnection) new URL(urlString).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                ok = conn.getResponseCode() == HttpURLConnection.HTTP_OK;
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (conn != null) conn.disconnect();
            }

            final boolean success = ok;
            if (context instanceof Activity) {
                Activity activity = (Activity) context;
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        callback.onDone(success);
                    }
                });
            }
        }).start();
    }
}