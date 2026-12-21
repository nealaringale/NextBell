package com.nealaringale.nextbell.ai;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.FunctionCallPart;
import com.google.firebase.ai.type.FunctionResponsePart;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.Tool;
import com.nealaringale.nextbell.NextBellApplication;

import org.reactivestreams.Publisher;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import kotlinx.serialization.json.JsonElement;

/**
 * Core orchestrator for NextBell AI 2.0:
 * - Network & Firebase readiness checks
 * - Windowed multi-turn conversation context
 * - Streaming responses with real Subscription cancellation
 * - Multi-hop deterministic tool/function execution
 * - Exponential backoff for transient failures only
 * - Duplicate-request protection
 */
public final class NextBellAiEngine {

    public interface Callback {
        void onPartialText(String accumulatedText);
        void onComplete(String finalText, NextBellAiTools.UiCardPayload attachedCard);
        void onError(NextBellAiErrorMapper.MappedError error);
    }

    public interface RequestHandle {
        void cancel();
        boolean isCancelled();
    }

    /** Testable abstraction over the generative AI SDK. */
    public interface AiModelGateway {
        void runTurn(
                String systemInstruction,
                List<NextBellAiConversationStore.ChatMessage> recentHistory,
                String userMessage,
                NextBellAiTools tools,
                StreamSink sink,
                AtomicBoolean cancelledFlag
        ) throws Exception;
    }

    public interface StreamSink {
        void onTextDelta(String delta);
        void onCardAttached(NextBellAiTools.UiCardPayload card);
    }

    public interface NetworkChecker {
        boolean isConnected();
    }

    private final StudentContextProvider contextProvider;
    private final AiModelGateway gateway;
    private final NetworkChecker networkChecker;
    private final ExecutorService executor;
    private final boolean postToMainLooper;
    private final Handler mainHandler;
    private final AtomicBoolean inFlight = new AtomicBoolean(false);

    public NextBellAiEngine(Context androidContext, StudentContextProvider contextProvider) {
        this(
                contextProvider,
                new FirebaseAiModelGateway(androidContext.getApplicationContext()),
                () -> hasNetwork(androidContext.getApplicationContext()),
                Executors.newCachedThreadPool(),
                true
        );
    }

    /** Constructor for deterministic JVM unit tests with fake gateway/network/executor. */
    public NextBellAiEngine(
            StudentContextProvider contextProvider,
            AiModelGateway gateway,
            NetworkChecker networkChecker,
            ExecutorService executor,
            boolean postToMainLooper) {
        this.contextProvider = contextProvider;
        this.gateway = gateway;
        this.networkChecker = networkChecker;
        this.executor = executor;
        this.postToMainLooper = postToMainLooper;
        this.mainHandler = postToMainLooper ? new Handler(Looper.getMainLooper()) : null;
    }

    public boolean isBusy() {
        return inFlight.get();
    }

    public RequestHandle send(
            String rawUserMessage,
            List<NextBellAiConversationStore.ChatMessage> history,
            Callback callback) {
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        final RequestHandle handle = new RequestHandle() {
            @Override public void cancel() {
                cancelled.set(true);
            }
            @Override public boolean isCancelled() {
                return cancelled.get();
            }
        };

        if (callback == null) return handle;

        String cleaned = rawUserMessage == null ? "" : rawUserMessage.trim();
        if (cleaned.isEmpty()) {
            dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                    NextBellAiErrorMapper.ErrorType.BAD_REQUEST,
                    "Type a question for NextBell AI first.",
                    false)));
            return handle;
        }
        if (cleaned.length() > NextBellAiConfig.MAX_USER_MESSAGE_CHARS) {
            cleaned = cleaned.substring(0, NextBellAiConfig.MAX_USER_MESSAGE_CHARS);
        }

        if (!networkChecker.isConnected()) {
            dispatch(() -> callback.onError(NextBellAiErrorMapper.map(null, false)));
            return handle;
        }

        if (!inFlight.compareAndSet(false, true)) {
            dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                    NextBellAiErrorMapper.ErrorType.BAD_REQUEST,
                    "NextBell AI is still finishing the previous reply.",
                    false)));
            return handle;
        }

        final String userMessage = cleaned;
        final NextBellAiConversationStore.WindowedContext windowed =
                NextBellAiConversationStore.buildWindowedContext(history, NextBellAiConfig.MAX_RECENT_TURNS);

        executor.execute(() -> {
            try {
                String contextBlock = contextProvider.buildRuntimeContextBlock();
                if (!windowed.olderTurnsSummary.isEmpty()) {
                    contextBlock += "\n\nEARLIER CONVERSATION DIGEST:\n" + windowed.olderTurnsSummary;
                }
                String systemInstruction = NextBellAiPrompts.systemInstruction(contextBlock);
                NextBellAiTools tools = new NextBellAiTools(contextProvider);

                int attempt = 0;
                while (true) {
                    if (cancelled.get()) {
                        dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                                NextBellAiErrorMapper.ErrorType.CANCELLED,
                                "Generation stopped.",
                                false)));
                        return;
                    }

                    final StringBuilder accumulated = new StringBuilder();
                    final AtomicReference<NextBellAiTools.UiCardPayload> attachedCard = new AtomicReference<>();

                    try {
                        gateway.runTurn(
                                systemInstruction,
                                windowed.recentTurns,
                                userMessage,
                                tools,
                                new StreamSink() {
                                    @Override public void onTextDelta(String delta) {
                                        if (cancelled.get() || delta == null || delta.isEmpty()) return;
                                        accumulated.append(delta);
                                        String snapshot = accumulated.toString();
                                        dispatch(() -> {
                                            if (!cancelled.get()) callback.onPartialText(snapshot);
                                        });
                                    }

                                    @Override public void onCardAttached(NextBellAiTools.UiCardPayload card) {
                                        if (card != null && attachedCard.get() == null) {
                                            attachedCard.set(card);
                                        }
                                    }
                                },
                                cancelled
                        );

                        if (cancelled.get()) {
                            dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                                    NextBellAiErrorMapper.ErrorType.CANCELLED,
                                    "Generation stopped.",
                                    false)));
                            return;
                        }

                        String finalText = accumulated.toString().trim();
                        if (finalText.isEmpty()) {
                            throw new IllegalStateException("Empty response from Gemini");
                        }
                        NextBellAiTools.UiCardPayload finalCard = attachedCard.get();
                        dispatch(() -> callback.onComplete(finalText, finalCard));
                        return;
                    } catch (Throwable err) {
                        if (cancelled.get()) {
                            dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                                    NextBellAiErrorMapper.ErrorType.CANCELLED,
                                    "Generation stopped.",
                                    false)));
                            return;
                        }
                        NextBellAiErrorMapper.MappedError mapped =
                                NextBellAiErrorMapper.map(err, networkChecker.isConnected());
                        boolean canRetry = mapped.retryable
                                && accumulated.length() == 0
                                && attempt < NextBellAiConfig.MAX_TRANSIENT_RETRIES;
                        if (!canRetry) {
                            dispatch(() -> callback.onError(mapped));
                            return;
                        }
                        attempt++;
                        long backoff = NextBellAiConfig.INITIAL_RETRY_BACKOFF_MS * (1L << (attempt - 1));
                        try {
                            Thread.sleep(backoff);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            dispatch(() -> callback.onError(new NextBellAiErrorMapper.MappedError(
                                    NextBellAiErrorMapper.ErrorType.CANCELLED,
                                    "Generation stopped.",
                                    false)));
                            return;
                        }
                    }
                }
            } finally {
                inFlight.set(false);
            }
        });

        return handle;
    }

    private void dispatch(Runnable r) {
        if (postToMainLooper && mainHandler != null) {
            mainHandler.post(r);
        } else {
            r.run();
        }
    }

    public static boolean hasNetwork(Context context) {
        if (context == null) return true;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            Network active = cm.getActiveNetwork();
            if (active == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception ignored) {
            return true;
        }
    }

    /** Production Firebase AI Logic gateway using streaming + multi-hop function calling. */
    public static final class FirebaseAiModelGateway implements AiModelGateway {
        private final Context appContext;

        public FirebaseAiModelGateway(Context appContext) {
            this.appContext = appContext;
        }

        @Override
        public void runTurn(
                String systemInstruction,
                List<NextBellAiConversationStore.ChatMessage> recentHistory,
                String userMessage,
                NextBellAiTools tools,
                StreamSink sink,
                AtomicBoolean cancelledFlag) throws Exception {
            if (!NextBellApplication.ensureFirebaseAndAppCheck(appContext)
                    || FirebaseApp.getApps(appContext).isEmpty()) {
                throw new IllegalStateException("FirebaseApp is not configured in this build.");
            }

            Content sysContent = new Content.Builder().addText(systemInstruction).build();
            Tool toolBundle = NextBellAiTools.buildToolBundle();

            GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                    .generativeModel(
                            NextBellAiConfig.MODEL_ID,
                            NextBellAiConfig.chatGenerationConfig(),
                            NextBellAiConfig.defaultSafetySettings(),
                            Collections.singletonList(toolBundle),
                            null,
                            sysContent,
                            NextBellAiConfig.chatRequestOptions()
                    );

            List<Content> sdkHistory = new ArrayList<>();
            if (recentHistory != null) {
                for (NextBellAiConversationStore.ChatMessage msg : recentHistory) {
                    if (msg == null || msg.isError || msg.text.trim().isEmpty()) continue;
                    sdkHistory.add(new Content.Builder()
                            .setRole("user".equals(msg.role) ? "user" : "model")
                            .addText(msg.text)
                            .build());
                }
            }

            ChatFutures chat = GenerativeModelFutures.from(model).startChat(sdkHistory);
            Content outbound = new Content.Builder()
                    .setRole("user")
                    .addText(userMessage)
                    .build();

            for (int hop = 0; hop <= NextBellAiConfig.MAX_TOOL_HOPS; hop++) {
                if (cancelledFlag.get()) return;
                List<FunctionCallPart> pendingCalls =
                        streamSingleHop(chat, outbound, sink, cancelledFlag);
                if (pendingCalls.isEmpty() || cancelledFlag.get()) {
                    return;
                }

                Content.Builder fnResponseBuilder = new Content.Builder().setRole("function");
                for (FunctionCallPart call : pendingCalls) {
                    Map<String, JsonElement> args = call.getArgs();
                    NextBellAiTools.ToolExecutionResult result = tools.execute(call.getName(), args);
                    if (result.uiCard != null) {
                        sink.onCardAttached(result.uiCard);
                    }
                    FunctionResponsePart responsePart = new FunctionResponsePart(
                            call.getName(),
                            result.toKotlinJsonObject(),
                            call.getId()
                    );
                    fnResponseBuilder.addPart(responsePart);
                }
                outbound = fnResponseBuilder.build();
            }
        }

        private List<FunctionCallPart> streamSingleHop(
                ChatFutures chat,
                Content outbound,
                StreamSink sink,
                AtomicBoolean cancelledFlag) throws Exception {
            final CountDownLatch latch = new CountDownLatch(1);
            final AtomicReference<Throwable> streamError = new AtomicReference<>();
            final AtomicReference<Subscription> subRef = new AtomicReference<>();
            final List<FunctionCallPart> calls = Collections.synchronizedList(new ArrayList<>());

            Publisher<GenerateContentResponse> publisher = chat.sendMessageStream(outbound);
            publisher.subscribe(new Subscriber<GenerateContentResponse>() {
                @Override public void onSubscribe(Subscription s) {
                    subRef.set(s);
                    if (cancelledFlag.get()) {
                        s.cancel();
                        latch.countDown();
                    } else {
                        s.request(Long.MAX_VALUE);
                    }
                }

                @Override public void onNext(GenerateContentResponse response) {
                    if (cancelledFlag.get()) {
                        Subscription s = subRef.get();
                        if (s != null) s.cancel();
                        latch.countDown();
                        return;
                    }
                    if (response == null) return;
                    String delta = response.getText();
                    if (delta != null && !delta.isEmpty()) {
                        sink.onTextDelta(delta);
                    }
                    List<FunctionCallPart> fnCalls = response.getFunctionCalls();
                    if (fnCalls != null && !fnCalls.isEmpty()) {
                        calls.addAll(fnCalls);
                    }
                }

                @Override public void onError(Throwable t) {
                    streamError.set(t);
                    latch.countDown();
                }

                @Override public void onComplete() {
                    latch.countDown();
                }
            });

            long deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(NextBellAiConfig.CHAT_TIMEOUT_MS);
            while (!latch.await(120, TimeUnit.MILLISECONDS)) {
                if (cancelledFlag.get()) {
                    Subscription s = subRef.get();
                    if (s != null) s.cancel();
                    return Collections.emptyList();
                }
                if (System.nanoTime() > deadlineNs) {
                    Subscription s = subRef.get();
                    if (s != null) s.cancel();
                    throw new TimeoutException("Gemini stream timed out");
                }
            }

            Throwable err = streamError.get();
            if (err != null) {
                if (err instanceof Exception) throw (Exception) err;
                throw new RuntimeException(err);
            }
            return calls;
        }
    }
}
