package com.nealaringale.nextbell;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import com.nealaringale.nextbell.ai.NextBellAiConversationStore;
import com.nealaringale.nextbell.ai.NextBellAiEngine;
import com.nealaringale.nextbell.ai.NextBellAiErrorMapper;
import com.nealaringale.nextbell.ai.NextBellAiTools;
import com.nealaringale.nextbell.ai.StudentContextProvider;

import java.util.List;
import java.util.UUID;

/**
 * NextBell AI 2.0 — Conversational student companion backed by Firebase AI Logic,
 * deterministic timetable/planner tools, streaming responses, and local session persistence.
 */
public final class NextBellAiActivity extends ComponentActivity {

    private static final String[] SUGGESTED_PROMPTS = {
            "What's my next class?",
            "Summarize today's schedule",
            "Find time to study today",
            "Help me understand my timetable",
            "Explain a topic I'm learning"
    };

    private int BG, SURFACE, SURFACE_2, BORDER, TEXT, MUTED, ACCENT, ACCENT_BG, ACCENT_2, WARNING;
    private int themeIndex;

    private SharedPreferences profilePrefs;
    private SharedPreferences aiPrefs;
    private StudentContextProvider contextProvider;
    private NextBellAiEngine engine;
    private NextBellAiConversationStore.Session activeSession;
    private NextBellAiEngine.RequestHandle activeRequest;

    private ScrollView chatScroll;
    private LinearLayout chatContainer;
    private LinearLayout emptyHomeState;
    private LinearLayout streamingCard;
    private TextView streamingTextView;
    private TextView streamingStatusView;
    private ProgressBar streamingProgress;
    private EditText promptInput;
    private TextView sendOrStopBtn;
    private String lastSubmittedPrompt = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        profilePrefs = getSharedPreferences("nextbell_profile", MODE_PRIVATE);
        aiPrefs = getSharedPreferences("nextbell_ai_chats_v1", MODE_PRIVATE);
        themeIndex = Math.max(0, Math.min(2, profilePrefs.getInt("theme", 0)));
        applyTheme();

        contextProvider = new StudentContextProvider.SharedPrefsProvider(profilePrefs);
        engine = new NextBellAiEngine(this, contextProvider);
        activeSession = NextBellAiConversationStore.loadOrCreateActive(aiPrefs);

        buildUi();
        renderConversation();
    }

    @Override
    protected void onDestroy() {
        if (activeRequest != null) activeRequest.cancel();
        super.onDestroy();
    }

    private void applyTheme() {
        int[][] palettes = {
                // 0 · Slate
                {0xFF0E1116, 0xFF151A22, 0xFF1D2430, 0xFF2A3342, 0xFFEEF2F6, 0xFF9AA6B8, 0xFF7CC4B8, 0xFF19302E, 0xFFA7B8D8},
                // 1 · Porcelain
                {0xFFF5F4F0, 0xFFFCFBF9, 0xFFEBE9E2, 0xFFDAD6CC, 0xFF1C2026, 0xFF5B626E, 0xFF2E5E7A, 0xFFE3ECF1, 0xFF4A786C},
                // 2 · Dusk
                {0xFF161311, 0xFF201B18, 0xFF2B2520, 0xFF3E352E, 0xFFF4EEE7, 0xFFB4A698, 0xFFDFB889, 0xFF362A1E, 0xFF9AB8A8}
        };
        int[] p = palettes[themeIndex];
        BG = p[0]; SURFACE = p[1]; SURFACE_2 = p[2]; BORDER = p[3];
        TEXT = p[4]; MUTED = p[5]; ACCENT = p[6]; ACCENT_BG = p[7]; ACCENT_2 = p[8];
        WARNING = themeIndex == 1 ? 0xFF8A4B08 : 0xFFFFC47A;

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getWindow().getDecorView().setSystemUiVisibility(themeIndex == 1
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    : 0);
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        setContentView(root);

        // Top Bar
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(12));
        header.setBackgroundColor(BG);

        TextView back = label("‹", 26, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setBackground(round(SURFACE, BORDER, 999));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(dp(12), 0, dp(8), 0);
        TextView title = label("NextBell AI", 17, TEXT, true);
        TextView subtitle = label("Your smarter college companion", 11, MUTED, false);
        titleCol.addView(title);
        titleCol.addView(subtitle);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView historyBtn = chipButton("CHATS");
        historyBtn.setOnClickListener(v -> showHistoryDialog());
        header.addView(historyBtn);

        TextView newBtn = chipButton("+ NEW");
        LinearLayout.LayoutParams newParams = new LinearLayout.LayoutParams(-2, -2);
        newParams.setMargins(dp(8), 0, 0, 0);
        newBtn.setOnClickListener(v -> startNewChat());
        header.addView(newBtn, newParams);

        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(-1, 1));

        // Scrollable chat area
        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        chatScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.setPadding(dp(16), dp(16), dp(16), dp(18));
        chatScroll.addView(chatContainer);

        root.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Bottom Composer
        LinearLayout composerWrap = new LinearLayout(this);
        composerWrap.setOrientation(LinearLayout.VERTICAL);
        composerWrap.setBackgroundColor(SURFACE);
        composerWrap.setPadding(dp(14), dp(10), dp(14), dp(14));

        // Quick Prompt Strip
        HorizontalScrollView quickScroll = new HorizontalScrollView(this);
        quickScroll.setHorizontalScrollBarEnabled(false);
        quickScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            String p = SUGGESTED_PROMPTS[i];
            TextView pill = label(p, 11, TEXT, false);
            pill.setPadding(dp(12), dp(7), dp(12), dp(7));
            pill.setBackground(round(SURFACE_2, BORDER, 999));
            pill.setOnClickListener(v -> sendPrompt(p));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.setMargins(dp(8), 0, 0, 0);
            quickRow.addView(pill, lp);
        }
        quickScroll.addView(quickRow);
        LinearLayout.LayoutParams qsParams = new LinearLayout.LayoutParams(-1, -2);
        qsParams.setMargins(0, 0, 0, dp(10));
        composerWrap.addView(quickScroll, qsParams);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        promptInput = new EditText(this);
        promptInput.setHint("Ask about your schedule, study plan, or concepts…");
        promptInput.setHintTextColor(MUTED);
        promptInput.setTextColor(TEXT);
        promptInput.setTextSize(14);
        promptInput.setMaxLines(4);
        promptInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        promptInput.setPadding(dp(14), dp(11), dp(14), dp(11));
        promptInput.setBackground(round(BG, BORDER, 16));
        promptInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND && !engine.isBusy()) {
                sendPrompt(promptInput.getText().toString());
                return true;
            }
            return false;
        });
        inputRow.addView(promptInput, new LinearLayout.LayoutParams(0, -2, 1f));

        sendOrStopBtn = label("Send", 13, themeIndex == 1 ? 0xFFFCFBF9 : 0xFF0E1116, true);
        sendOrStopBtn.setGravity(Gravity.CENTER);
        sendOrStopBtn.setPadding(dp(16), dp(11), dp(16), dp(11));
        sendOrStopBtn.setBackground(round(ACCENT, Color.TRANSPARENT, 14));
        sendOrStopBtn.setOnClickListener(v -> {
            if (engine.isBusy() && activeRequest != null) {
                activeRequest.cancel();
            } else {
                sendPrompt(promptInput.getText().toString());
            }
        });
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(-2, -2);
        btnParams.setMargins(dp(8), 0, 0, 0);
        inputRow.addView(sendOrStopBtn, btnParams);

        composerWrap.addView(inputRow);
        root.addView(composerWrap);
    }

    private void renderConversation() {
        chatContainer.removeAllViews();
        streamingCard = null;
        streamingTextView = null;

        if (activeSession.messages.isEmpty()) {
            chatContainer.addView(buildEmptyHomeState());
            return;
        }

        for (int i = 0; i < activeSession.messages.size(); i++) {
            NextBellAiConversationStore.ChatMessage msg = activeSession.messages.get(i);
            boolean isLast = (i == activeSession.messages.size() - 1);
            chatContainer.addView(buildMessageView(msg, isLast));
        }
        scrollToBottom();
    }

    private LinearLayout buildEmptyHomeState() {
        emptyHomeState = new LinearLayout(this);
        emptyHomeState.setOrientation(LinearLayout.VERTICAL);
        emptyHomeState.setPadding(dp(4), dp(10), dp(4), dp(10));

        StudentContextProvider.ProfileSnapshot p = contextProvider.getProfile();
        String greeting = p.firstName.isEmpty()
                ? "Ready when you are."
                : "Hi " + p.firstName + ", ready when you are.";

        TextView heroTitle = label(greeting, 24, TEXT, true);
        heroTitle.setPadding(0, dp(6), 0, dp(8));
        emptyHomeState.addView(heroTitle);

        String sub = "Connected to your " + CollegeCatalog.shortName(p.collegeId)
                + " Division " + p.division
                + (p.practicalGroup.isEmpty() ? "" : " (" + p.practicalGroup + ")")
                + " timetable and Study desk. Ask about upcoming lectures, free time, or engineering topics.";
        TextView heroSub = label(sub, 13, MUTED, false);
        heroSub.setLineSpacing(dp(3), 1f);
        heroSub.setPadding(0, 0, 0, dp(20));
        emptyHomeState.addView(heroSub);

        TextView section = label("TRY ASKING", 10, ACCENT, true);
        section.setLetterSpacing(0.10f);
        section.setPadding(0, 0, 0, dp(10));
        emptyHomeState.addView(section);

        for (String prompt : SUGGESTED_PROMPTS) {
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(15), dp(14), dp(15), dp(14));
            card.setBackground(round(SURFACE, BORDER, 16));
            TextView tv = label(prompt, 13, TEXT, false);
            card.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView arrow = label("→", 15, ACCENT, true);
            card.addView(arrow);
            card.setOnClickListener(v -> sendPrompt(prompt));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(9));
            emptyHomeState.addView(card, lp);
        }

        TextView privacyNote = label(
                "Privacy: NextBell AI accesses only your local schedule, academic group, and Study tasks—never your SMS, call logs, or money records.",
                11, MUTED, false);
        privacyNote.setPadding(dp(2), dp(12), dp(2), 0);
        privacyNote.setLineSpacing(dp(3), 1f);
        emptyHomeState.addView(privacyNote);

        return emptyHomeState;
    }

    private LinearLayout buildMessageView(NextBellAiConversationStore.ChatMessage msg, boolean isLast) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wrapParams = new LinearLayout.LayoutParams(-1, -2);
        wrapParams.setMargins(0, 0, 0, dp(14));
        wrap.setLayoutParams(wrapParams);

        if ("user".equals(msg.role)) {
            wrap.setGravity(Gravity.END);
            TextView bubble = label(msg.text, 14, TEXT, false);
            bubble.setPadding(dp(15), dp(11), dp(15), dp(11));
            bubble.setBackground(round(ACCENT_BG, BORDER, 18));
            bubble.setTextIsSelectable(true);
            bubble.setMaxWidth(dp(290));
            wrap.addView(bubble);
            return wrap;
        }

        // Model / Error bubble
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(12));
        card.setBackground(round(SURFACE, msg.isError ? WARNING : BORDER, 18));

        TextView roleLabel = label(msg.isError ? "NEXTBELL AI · NOTICE" : "NEXTBELL AI", 10,
                msg.isError ? WARNING : ACCENT, true);
        roleLabel.setLetterSpacing(0.08f);
        roleLabel.setPadding(0, 0, 0, dp(6));
        card.addView(roleLabel);

        if (msg.card != null) {
            card.addView(buildInlineContextCard(msg.card));
        }

        TextView body = new TextView(this);
        body.setText(formatMarkdownLite(msg.text));
        body.setTextSize(14);
        body.setTextColor(TEXT);
        body.setLineSpacing(dp(4), 1f);
        body.setTextIsSelectable(true);
        card.addView(body);

        // Action row
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, dp(10), 0, 0);

        TextView copyBtn = miniAction("Copy");
        copyBtn.setOnClickListener(v -> copyText(msg.text));
        actions.addView(copyBtn);

        if (isLast && !msg.isError && !lastSubmittedPrompt.isEmpty()) {
            TextView regenBtn = miniAction("Regenerate");
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, -2);
            rp.setMargins(dp(10), 0, 0, 0);
            regenBtn.setOnClickListener(v -> regenerateLast());
            actions.addView(regenBtn, rp);
        }

        if (msg.isError && !lastSubmittedPrompt.isEmpty()) {
            TextView retryBtn = miniAction("Retry");
            retryBtn.setTextColor(ACCENT);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, -2);
            rp.setMargins(dp(10), 0, 0, 0);
            retryBtn.setOnClickListener(v -> retryLastError());
            actions.addView(retryBtn, rp);
        }

        card.addView(actions);
        wrap.addView(card);
        return wrap;
    }

    private LinearLayout buildInlineContextCard(NextBellAiTools.UiCardPayload payload) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(11), dp(12), dp(11));
        box.setBackground(round(SURFACE_2, BORDER, 14));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView subtitle = label(payload.subtitle, 10, MUTED, false);
        top.addView(subtitle, new LinearLayout.LayoutParams(0, -2, 1f));
        if (!payload.badge.isEmpty()) {
            TextView badge = label(payload.badge, 10, ACCENT, true);
            badge.setPadding(dp(8), dp(3), dp(8), dp(3));
            badge.setBackground(round(ACCENT_BG, Color.TRANSPARENT, 999));
            top.addView(badge);
        }
        box.addView(top);

        TextView title = label(payload.title, 15, TEXT, true);
        title.setPadding(0, dp(4), 0, dp(4));
        box.addView(title);

        for (String line : payload.lines) {
            TextView l = label(line, 11, MUTED, false);
            l.setPadding(0, dp(2), 0, 0);
            box.addView(l);
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(2), 0, dp(10));
        box.setLayoutParams(lp);
        return box;
    }

    private void sendPrompt(String raw) {
        if (engine.isBusy()) return;
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return;

        lastSubmittedPrompt = text;
        promptInput.setText("");

        if (activeSession.messages.isEmpty()) {
            activeSession.title = text.length() > 36 ? text.substring(0, 33) + "..." : text;
        }
        NextBellAiConversationStore.ChatMessage userMsg = new NextBellAiConversationStore.ChatMessage(
                UUID.randomUUID().toString(), "user", text, System.currentTimeMillis(), null, false);
        activeSession.messages.add(userMsg);
        activeSession.updatedAtMs = System.currentTimeMillis();
        NextBellAiConversationStore.saveSession(aiPrefs, activeSession);

        renderConversation();
        showStreamingPlaceholder();
        setComposerBusy(true);

        List<NextBellAiConversationStore.ChatMessage> priorHistory =
                activeSession.messages.subList(0, Math.max(0, activeSession.messages.size() - 1));

        activeRequest = engine.send(text, priorHistory, new NextBellAiEngine.Callback() {
            @Override public void onPartialText(String accumulatedText) {
                if (streamingTextView != null) {
                    streamingStatusView.setText("NEXTBELL AI · STREAMING");
                    streamingTextView.setText(formatMarkdownLite(accumulatedText));
                    scrollToBottom();
                }
            }

            @Override public void onComplete(String finalText, NextBellAiTools.UiCardPayload attachedCard) {
                setComposerBusy(false);
                NextBellAiConversationStore.ChatMessage aiMsg =
                        new NextBellAiConversationStore.ChatMessage(
                                UUID.randomUUID().toString(), "model", finalText,
                                System.currentTimeMillis(), attachedCard, false);
                activeSession.messages.add(aiMsg);
                activeSession.updatedAtMs = System.currentTimeMillis();
                NextBellAiConversationStore.saveSession(aiPrefs, activeSession);
                renderConversation();
            }

            @Override public void onError(NextBellAiErrorMapper.MappedError error) {
                setComposerBusy(false);
                NextBellAiConversationStore.ChatMessage errMsg =
                        new NextBellAiConversationStore.ChatMessage(
                                UUID.randomUUID().toString(), "model", error.userMessage,
                                System.currentTimeMillis(), null, true);
                activeSession.messages.add(errMsg);
                activeSession.updatedAtMs = System.currentTimeMillis();
                NextBellAiConversationStore.saveSession(aiPrefs, activeSession);
                renderConversation();
            }
        });
    }

    private void regenerateLast() {
        if (engine.isBusy() || activeSession.messages.isEmpty()) return;
        NextBellAiConversationStore.ChatMessage last =
                activeSession.messages.get(activeSession.messages.size() - 1);
        if ("model".equals(last.role)) {
            activeSession.messages.remove(activeSession.messages.size() - 1);
        }
        if (!activeSession.messages.isEmpty()) {
            NextBellAiConversationStore.ChatMessage lastUser =
                    activeSession.messages.get(activeSession.messages.size() - 1);
            if ("user".equals(lastUser.role)) {
                String prompt = lastUser.text;
                activeSession.messages.remove(activeSession.messages.size() - 1);
                sendPrompt(prompt);
            }
        }
    }

    private void retryLastError() {
        regenerateLast();
    }

    private void showStreamingPlaceholder() {
        streamingCard = new LinearLayout(this);
        streamingCard.setOrientation(LinearLayout.VERTICAL);
        streamingCard.setPadding(dp(15), dp(14), dp(15), dp(14));
        streamingCard.setBackground(round(SURFACE, BORDER, 18));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        streamingStatusView = label("NEXTBELL AI · THINKING", 10, ACCENT, true);
        streamingStatusView.setLetterSpacing(0.08f);
        top.addView(streamingStatusView, new LinearLayout.LayoutParams(0, -2, 1f));

        streamingProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        top.addView(streamingProgress, new LinearLayout.LayoutParams(dp(16), dp(16)));
        streamingCard.addView(top);

        streamingTextView = label("Checking your NextBell context…", 14, MUTED, false);
        streamingTextView.setPadding(0, dp(8), 0, 0);
        streamingTextView.setLineSpacing(dp(4), 1f);
        streamingCard.addView(streamingTextView);

        chatContainer.addView(streamingCard);
        scrollToBottom();
    }

    private void setComposerBusy(boolean busy) {
        sendOrStopBtn.setText(busy ? "Stop" : "Send");
        sendOrStopBtn.setBackground(round(busy ? SURFACE_2 : ACCENT, busy ? BORDER : Color.TRANSPARENT, 14));
        sendOrStopBtn.setTextColor(busy ? TEXT : (themeIndex == 1 ? 0xFFFCFBF9 : 0xFF0E1116));
    }

    private void startNewChat() {
        if (engine.isBusy() && activeRequest != null) activeRequest.cancel();
        activeSession = NextBellAiConversationStore.createNewSession(aiPrefs);
        lastSubmittedPrompt = "";
        renderConversation();
    }

    private void showHistoryDialog() {
        List<NextBellAiConversationStore.Session> all = NextBellAiConversationStore.loadAll(aiPrefs);
        if (all.isEmpty()) {
            Toast.makeText(this, "No saved conversations yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            titles[i] = all.get(i).title + " (" + all.get(i).messages.size() + " msgs)";
        }
        new AlertDialog.Builder(this)
                .setTitle("Conversations")
                .setItems(titles, (d, which) -> {
                    activeSession = all.get(which);
                    NextBellAiConversationStore.setActiveSessionId(aiPrefs, activeSession.id);
                    renderConversation();
                })
                .setNeutralButton("Clear all", (d, w) -> {
                    NextBellAiConversationStore.clearAll(aiPrefs);
                    activeSession = NextBellAiConversationStore.createNewSession(aiPrefs);
                    renderConversation();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void copyText(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("NextBell AI", text));
            Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
        }
    }

    private void scrollToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    /** Formats **bold** and `inline code` spans cleanly without raw markdown clutter. */
    private static CharSequence formatMarkdownLite(String raw) {
        if (raw == null) return "";
        String normalized = raw.replace("```", "").trim();
        SpannableStringBuilder out = new SpannableStringBuilder();
        int i = 0;
        while (i < normalized.length()) {
            if (normalized.startsWith("**", i)) {
                int end = normalized.indexOf("**", i + 2);
                if (end > i + 2) {
                    int startIdx = out.length();
                    out.append(normalized, i + 2, end);
                    out.setSpan(new StyleSpan(Typeface.BOLD), startIdx, out.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 2;
                    continue;
                }
            }
            if (normalized.charAt(i) == '`') {
                int end = normalized.indexOf('`', i + 1);
                if (end > i + 1) {
                    int startIdx = out.length();
                    out.append(normalized, i + 1, end);
                    out.setSpan(new TypefaceSpan("monospace"), startIdx, out.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    i = end + 1;
                    continue;
                }
            }
            out.append(normalized.charAt(i));
            i++;
        }
        return out;
    }

    private TextView chipButton(String text) {
        TextView tv = label(text, 10, TEXT, true);
        tv.setLetterSpacing(0.06f);
        tv.setPadding(dp(11), dp(7), dp(11), dp(7));
        tv.setBackground(round(SURFACE, BORDER, 999));
        return tv;
    }

    private TextView miniAction(String text) {
        TextView tv = label(text, 11, MUTED, true);
        tv.setPadding(dp(8), dp(4), dp(8), dp(4));
        tv.setBackground(round(SURFACE_2, BORDER, 8));
        return tv;
    }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    private GradientDrawable round(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
