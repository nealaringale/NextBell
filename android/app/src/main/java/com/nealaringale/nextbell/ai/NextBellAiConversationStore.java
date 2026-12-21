package com.nealaringale.nextbell.ai;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Persists NextBell AI chat sessions locally in SharedPreferences and bounds context size
 * using a sliding window of recent turns plus a compact summary of older turns.
 */
public final class NextBellAiConversationStore {
    private static final String PREF_KEY = "nextbell_ai_sessions_v1";
    private static final String ACTIVE_SESSION_KEY = "nextbell_ai_active_session_v1";
    private static final int MAX_SESSIONS = 15;
    private static final int MAX_MESSAGES_PER_SESSION = 60;

    public static final class ChatMessage {
        public final String id;
        public final String role; // "user" or "model"
        public final String text;
        public final long timestampMs;
        public final NextBellAiTools.UiCardPayload card;
        public final boolean isError;

        public ChatMessage(String id, String role, String text, long timestampMs,
                           NextBellAiTools.UiCardPayload card, boolean isError) {
            this.id = id == null || id.isEmpty() ? UUID.randomUUID().toString() : id;
            this.role = "user".equals(role) ? "user" : "model";
            this.text = text == null ? "" : text;
            this.timestampMs = timestampMs;
            this.card = card;
            this.isError = isError;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", id);
                obj.put("role", role);
                obj.put("text", text);
                obj.put("timestampMs", timestampMs);
                obj.put("isError", isError);
                if (card != null) obj.put("card", card.toJson());
            } catch (Exception ignored) {}
            return obj;
        }

        public static ChatMessage fromJson(JSONObject obj) {
            if (obj == null) return null;
            String text = obj.optString("text", "");
            if (text.isEmpty()) return null;
            return new ChatMessage(
                    obj.optString("id", ""),
                    obj.optString("role", "model"),
                    text,
                    obj.optLong("timestampMs", 0L),
                    NextBellAiTools.UiCardPayload.fromJson(obj.optJSONObject("card")),
                    obj.optBoolean("isError", false)
            );
        }
    }

    public static final class Session {
        public final String id;
        public String title;
        public long updatedAtMs;
        public final List<ChatMessage> messages;

        public Session(String id, String title, long updatedAtMs, List<ChatMessage> messages) {
            this.id = id == null || id.isEmpty() ? UUID.randomUUID().toString() : id;
            this.title = title == null || title.isEmpty() ? "New conversation" : title;
            this.updatedAtMs = updatedAtMs;
            this.messages = messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", id);
                obj.put("title", title);
                obj.put("updatedAtMs", updatedAtMs);
                JSONArray arr = new JSONArray();
                int start = Math.max(0, messages.size() - MAX_MESSAGES_PER_SESSION);
                for (int i = start; i < messages.size(); i++) {
                    arr.put(messages.get(i).toJson());
                }
                obj.put("messages", arr);
            } catch (Exception ignored) {}
            return obj;
        }

        public static Session fromJson(JSONObject obj) {
            if (obj == null) return null;
            String id = obj.optString("id", "");
            if (id.isEmpty()) return null;
            List<ChatMessage> msgs = new ArrayList<>();
            JSONArray arr = obj.optJSONArray("messages");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    ChatMessage m = ChatMessage.fromJson(arr.optJSONObject(i));
                    if (m != null) msgs.add(m);
                }
            }
            return new Session(
                    id,
                    obj.optString("title", "New conversation"),
                    obj.optLong("updatedAtMs", 0L),
                    msgs
            );
        }
    }

    public static final class WindowedContext {
        public final String olderTurnsSummary;
        public final List<ChatMessage> recentTurns;

        public WindowedContext(String olderTurnsSummary, List<ChatMessage> recentTurns) {
            this.olderTurnsSummary = olderTurnsSummary;
            this.recentTurns = Collections.unmodifiableList(recentTurns);
        }
    }

    private NextBellAiConversationStore() {}

    public static List<Session> loadAll(SharedPreferences prefs) {
        List<Session> list = new ArrayList<>();
        if (prefs == null) return list;
        try {
            JSONArray arr = new JSONArray(prefs.getString(PREF_KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                Session s = Session.fromJson(arr.optJSONObject(i));
                if (s != null) list.add(s);
            }
        } catch (Exception ignored) {}
        list.sort((a, b) -> Long.compare(b.updatedAtMs, a.updatedAtMs));
        return list;
    }

    public static Session loadOrCreateActive(SharedPreferences prefs) {
        List<Session> all = loadAll(prefs);
        String activeId = prefs == null ? "" : prefs.getString(ACTIVE_SESSION_KEY, "");
        for (Session s : all) {
            if (s.id.equals(activeId)) return s;
        }
        if (!all.isEmpty()) {
            setActiveSessionId(prefs, all.get(0).id);
            return all.get(0);
        }
        Session fresh = new Session(UUID.randomUUID().toString(), "New conversation",
                System.currentTimeMillis(), new ArrayList<>());
        saveSession(prefs, fresh);
        setActiveSessionId(prefs, fresh.id);
        return fresh;
    }

    public static Session createNewSession(SharedPreferences prefs) {
        Session fresh = new Session(UUID.randomUUID().toString(), "New conversation",
                System.currentTimeMillis(), new ArrayList<>());
        saveSession(prefs, fresh);
        setActiveSessionId(prefs, fresh.id);
        return fresh;
    }

    public static void setActiveSessionId(SharedPreferences prefs, String sessionId) {
        if (prefs == null || sessionId == null) return;
        prefs.edit().putString(ACTIVE_SESSION_KEY, sessionId).apply();
    }

    public static void saveSession(SharedPreferences prefs, Session session) {
        if (prefs == null || session == null) return;
        List<Session> all = loadAll(prefs);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(session.id)) {
                all.set(i, session);
                found = true;
                break;
            }
        }
        if (!found) all.add(0, session);
        all.sort((a, b) -> Long.compare(b.updatedAtMs, a.updatedAtMs));
        if (all.size() > MAX_SESSIONS) {
            all = new ArrayList<>(all.subList(0, MAX_SESSIONS));
        }

        JSONArray arr = new JSONArray();
        for (Session s : all) arr.put(s.toJson());
        prefs.edit().putString(PREF_KEY, arr.toString()).apply();
    }

    public static void deleteSession(SharedPreferences prefs, String sessionId) {
        if (prefs == null || sessionId == null) return;
        List<Session> all = loadAll(prefs);
        all.removeIf(s -> s.id.equals(sessionId));
        JSONArray arr = new JSONArray();
        for (Session s : all) arr.put(s.toJson());
        prefs.edit().putString(PREF_KEY, arr.toString()).apply();
    }

    public static void clearAll(SharedPreferences prefs) {
        if (prefs == null) return;
        prefs.edit().remove(PREF_KEY).remove(ACTIVE_SESSION_KEY).apply();
    }

    /**
     * Bounds conversation history sent to Gemini: preserves up to `maxRecentTurns` valid
     * non-error turns verbatim, and compacts older turns into a concise context digest.
     */
    public static WindowedContext buildWindowedContext(List<ChatMessage> allMessages, int maxRecentTurns) {
        if (allMessages == null || allMessages.isEmpty()) {
            return new WindowedContext("", Collections.emptyList());
        }
        List<ChatMessage> valid = new ArrayList<>();
        for (ChatMessage m : allMessages) {
            if (m != null && !m.isError && !m.text.trim().isEmpty()) {
                valid.add(m);
            }
        }
        if (valid.size() <= maxRecentTurns) {
            return new WindowedContext("", valid);
        }

        int split = valid.size() - maxRecentTurns;
        List<ChatMessage> older = valid.subList(0, split);
        List<ChatMessage> recent = valid.subList(split, valid.size());

        StringBuilder digest = new StringBuilder();
        for (ChatMessage m : older) {
            String snippet = m.text.replace('\n', ' ').trim();
            if (snippet.length() > 120) snippet = snippet.substring(0, 117) + "...";
            String line = ("user".equals(m.role) ? "Student: " : "AI: ") + snippet + "\n";
            if (digest.length() + line.length() > NextBellAiConfig.MAX_SUMMARY_CHARS) break;
            digest.append(line);
        }
        return new WindowedContext(digest.toString().trim(), recent);
    }
}
