package com.nealaringale.nextbell;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional, user-initiated AI study helper.
 *
 * It sends only the topic text deliberately entered on this screen. It never reads
 * the profile, timetable, attendance, planner, SMS or expense stores.
 */
public final class StudyCoachActivity extends Activity {
    private static final int BG = Color.rgb(10, 17, 27);
    private static final int CARD = Color.rgb(22, 32, 48);
    private static final int TEXT = Color.rgb(242, 246, 251);
    private static final int MUTED = Color.rgb(164, 177, 195);
    private static final int ACCENT = Color.rgb(139, 239, 192);
    private static final int BORDER = Color.rgb(52, 68, 88);

    private EditText topicInput;
    private Spinner modeInput;
    private CheckBox consentInput;
    private Button generateButton;
    private TextView statusView;
    private TextView responseView;
    private final AtomicBoolean requestInFlight = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(page);

        TextView back = text("‹  BACK", 14, ACCENT, true);
        back.setFocusable(true);
        back.setContentDescription("Return to Study and plans");
        back.setOnClickListener(v -> finish());
        page.addView(back, params(-1, dp(48)));

        TextView eyebrow = text("NEXTBELL  /  GOOGLE AI", 11, ACCENT, true);
        eyebrow.setPadding(0, dp(12), 0, dp(6));
        page.addView(eyebrow);

        TextView heading = text("AI Study Coach", 30, TEXT, true);
        page.addView(heading);

        TextView intro = text(
                "Get a concept explained, build a short study plan or test your understanding.",
                15, MUTED, false);
        intro.setPadding(0, dp(8), 0, dp(18));
        page.addView(intro);

        LinearLayout inputCard = card();
        TextView topicLabel = text("YOUR ACADEMIC TOPIC", 12, ACCENT, true);
        inputCard.addView(topicLabel);

        topicInput = new EditText(this);
        topicInput.setId(View.generateViewId());
        topicLabel.setLabelFor(topicInput.getId());
        topicInput.setHint("Example: Eigenvalues and eigenvectors");
        topicInput.setHintTextColor(MUTED);
        topicInput.setTextColor(TEXT);
        topicInput.setTextSize(16);
        topicInput.setGravity(Gravity.TOP | Gravity.START);
        topicInput.setMinHeight(dp(112));
        topicInput.setContentDescription("Academic topic to explain, turn into a study plan, or use for a practice quiz");
        topicInput.setPadding(dp(12), dp(12), dp(12), dp(12));
        topicInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        topicInput.setMaxLines(5);
        topicInput.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(BORDER));
        inputCard.addView(topicInput, params(-1, -2));

        TextView modeLabel = text("WHAT DO YOU NEED?", 12, ACCENT, true);
        modeLabel.setPadding(0, dp(18), 0, dp(8));
        inputCard.addView(modeLabel);

        modeInput = new Spinner(this);
        modeInput.setPrompt("Choose study help");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"Explain concept", "Build a study plan", "Practice quiz"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modeInput.setAdapter(adapter);
        modeInput.setContentDescription("Choose the kind of study help");
        inputCard.addView(modeInput, params(-1, dp(52)));

        page.addView(inputCard, params(-1, -2));

        LinearLayout privacyCard = card();
        TextView privacyTitle = text("PRIVACY BEFORE YOU CONTINUE", 12, ACCENT, true);
        privacyCard.addView(privacyTitle);

        TextView privacyBody = text(
                "When you request an answer, only the topic entered above is sent to "
                        + "Google Gemini through Firebase AI Logic. This uses Google's "
                        + "Gemini Developer API free tier when available; free-tier prompts "
                        + "may be used to improve Google products. Do not enter your name, "
                        + "roll number, phone/email, marks, private assignments, bank alerts "
                        + "or other personal or sensitive information. Your saved NextBell "
                        + "records are not attached to this request, and this screen does "
                        + "not save your prompt or response.",
                13, MUTED, false);
        privacyBody.setPadding(0, dp(8), 0, dp(10));
        privacyCard.addView(privacyBody);

        consentInput = new CheckBox(this);
        consentInput.setText("I understand and agree to send this topic to Google Gemini.");
        consentInput.setTextColor(TEXT);
        consentInput.setTextSize(14);
        consentInput.setContentDescription("Consent to send the entered topic to Google Gemini through Firebase AI Logic");
        consentInput.setMinHeight(dp(52));
        consentInput.setPadding(dp(4), dp(4), dp(4), dp(4));
        consentInput.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        privacyCard.addView(consentInput, params(-1, -2));
        page.addView(privacyCard, sectionParams(14, 12));

        generateButton = new Button(this);
        generateButton.setText("GENERATE STUDY HELP");
        generateButton.setTextColor(Color.rgb(7, 24, 19));
        generateButton.setTextSize(14);
        generateButton.setTypeface(Typeface.DEFAULT_BOLD);
        generateButton.setAllCaps(false);
        generateButton.setMinHeight(dp(52));
        generateButton.setContentDescription("Generate study help using the entered academic topic");
        generateButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(ACCENT));
        generateButton.setOnClickListener(v -> generate());
        page.addView(generateButton, params(-1, dp(56)));

        statusView = text(
                firebaseConfigured()
                        ? "AI is optional. Up to "
                                + StudyCoachInputPolicy.MAX_REQUESTS_PER_DAY
                                + " requests per day on this device."
                        : "Firebase AI is not configured for this build yet.",
                12, MUTED, false);
        statusView.setPadding(0, dp(10), 0, dp(10));
        page.addView(statusView);

        LinearLayout outputCard = card();
        TextView outputHeading = text("YOUR STUDY RESPONSE", 12, ACCENT, true);
        outputCard.addView(outputHeading);

        responseView = text(
                "Your response will appear here. Review it against your lecture notes and prescribed syllabus.",
                15, TEXT, false);
        responseView.setTextIsSelectable(true);
        responseView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        responseView.setPadding(0, dp(10), 0, dp(4));
        outputCard.addView(responseView);
        page.addView(outputCard, params(-1, -2));

        TextView disclaimer = text(
                "AI-generated explanations can contain mistakes. Verify formulas, definitions "
                        + "and syllabus details with your faculty notes or official material.",
                12, MUTED, false);
        disclaimer.setPadding(0, dp(16), 0, 0);
        page.addView(disclaimer);

        setContentView(scroll);
    }

    private void generate() {
        if (!requestInFlight.compareAndSet(false, true)) return;

        String topic = topicInput.getText() == null
                ? "" : topicInput.getText().toString().trim();
        String validation = StudyCoachInputPolicy.validate(topic);
        if (validation != null) {
            requestInFlight.set(false);
            topicInput.setError(validation);
            topicInput.requestFocus();
            return;
        }
        if (!consentInput.isChecked()) {
            requestInFlight.set(false);
            Toast.makeText(this,
                    "Review the privacy notice and confirm before sending.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (!firebaseConfigured()) {
            requestInFlight.set(false);
            statusView.setText("AI is unavailable in this build. Configure Firebase AI Logic "
                    + "and App Check, then rebuild.");
            return;
        }
        if (!StudyCoachUsageStore.tryConsume(this)) {
            requestInFlight.set(false);
            statusView.setText("Daily on-device limit reached. Try again after the India-time "
                    + "date changes.");
            return;
        }

        generateButton.setEnabled(false);
        generateButton.setText("GENERATING…");
        statusView.setText("Sending only the topic you entered. Please wait…");
        responseView.setText("Preparing your study help…");

        String mode = String.valueOf(modeInput.getSelectedItem());
        String promptText = StudyCoachInputPolicy.buildPrompt(mode, topic);

        try {
            GenerativeModel model = FirebaseAI
                    .getInstance(GenerativeBackend.googleAI())
                    .generativeModel("gemini-4-hydrogen");
            GenerativeModelFutures futureModel = GenerativeModelFutures.from(model);
            Content prompt = new Content.Builder().addText(promptText).build();
            ListenableFuture<GenerateContentResponse> request =
                    futureModel.generateContent(prompt);

            Futures.addCallback(request, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse result) {
                    runOnUiThread(() -> finishRequest(
                            result == null || result.getText() == null
                                    ? "The model returned an empty response. Try a more specific topic."
                                    : result.getText().trim(),
                            null));
                }

                @Override
                public void onFailure(Throwable error) {
                    runOnUiThread(() -> finishRequest(
                            null,
                            "The study service could not complete this request. Check your "
                                    + "connection and Firebase AI Logic/App Check setup, then retry."));
                }
            }, MoreExecutors.directExecutor());
        } catch (RuntimeException error) {
            finishRequest(null,
                    "The AI service could not start. Check Firebase configuration and App Check.");
        }
    }

    private void finishRequest(String result, String error) {
        requestInFlight.set(false);
        generateButton.setEnabled(true);
        generateButton.setText("GENERATE STUDY HELP");

        if (isFinishing() || isDestroyed()) return;

        if (error != null) {
            statusView.setText(error);
            responseView.setText("No response was saved. You can retry when the service is available.");
        } else {
            responseView.setText(result);
            statusView.setText("Generated. Remaining requests today: "
                    + StudyCoachUsageStore.remaining(this) + ". This response is not saved.");
        }
    }

    private boolean firebaseConfigured() {
        return !FirebaseApp.getApps(this).isEmpty();
    }

    private LinearLayout card() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        result.setPadding(dp(14), dp(14), dp(14), dp(14));
        result.setBackgroundColor(CARD);
        return result;
    }

    private LinearLayout.LayoutParams sectionParams(int top, int bottom) {
        LinearLayout.LayoutParams result = params(-1, -2);
        result.setMargins(0, dp(top), 0, dp(bottom));
        return result;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView result = new TextView(this);
        result.setText(value);
        result.setTextSize(size);
        result.setTextColor(color);
        if (bold) result.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return result;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
