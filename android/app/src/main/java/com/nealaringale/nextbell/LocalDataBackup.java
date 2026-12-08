package com.nealaringale.nextbell;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Readable, user-directed export and restore of the app's local preferences. */
public final class LocalDataBackup {
    public static final String MIME_TYPE = "application/json";
    private static final String FORMAT = "com.nealaringale.nextbell.backup";
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_FILE_BYTES = 1_048_576;
    private static final int MAX_PREFERENCES = 2_000;

    private LocalDataBackup() {}

    public static void write(SharedPreferences preferences, OutputStream output)
            throws IOException, JSONException {
        JSONObject document = new JSONObject();
        document.put("format", FORMAT);
        document.put("schemaVersion", SCHEMA_VERSION);
        document.put("createdAt", Instant.now().toString());
        document.put("appVersion", BuildConfig.VERSION_NAME);

        JSONObject values = new JSONObject();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!isPortablePreferenceKey(entry.getKey())) continue;
            if (values.length() >= MAX_PREFERENCES) {
                throw new IOException("This backup contains too many settings.");
            }
            values.put(entry.getKey(), encode(entry.getValue()));
        }
        document.put("preferences", values);
        byte[] encoded = document.toString(2).getBytes(StandardCharsets.UTF_8);
        if (encoded.length > MAX_FILE_BYTES) {
            throw new IOException("This backup is too large to export safely.");
        }
        output.write(encoded);
        output.flush();
    }

    public static Map<String, Object> read(InputStream input)
            throws IOException, JSONException {
        if (input == null) throw new IOException("No backup file was provided.");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            total += count;
            if (total > MAX_FILE_BYTES) {
                throw new IOException("This backup file is too large.");
            }
            bytes.write(buffer, 0, count);
        }

        JSONObject document = new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
        if (!FORMAT.equals(document.optString("format"))
                || document.optInt("schemaVersion", -1) != SCHEMA_VERSION) {
            throw new JSONException("This is not a supported NextBell backup.");
        }

        JSONObject values = document.optJSONObject("preferences");
        if (values == null || values.length() > MAX_PREFERENCES) {
            throw new JSONException("The backup data is missing or invalid.");
        }

        Map<String, Object> restored = new HashMap<>();
        JSONArray names = values.names();
        if (names == null) return restored;
        for (int i = 0; i < names.length(); i++) {
            String key = names.getString(i);
            if (!isValidPreferenceKey(key)) {
                throw new JSONException("The backup contains an invalid setting.");
            }
            // Older schema-v1 exports included runtime flags. Ignore them so an
            // otherwise valid historical backup remains importable without
            // restoring access grants or background-tracking consent.
            if (!isPortablePreferenceKey(key)) continue;
            JSONObject encoded = values.optJSONObject(key);
            if (encoded == null) {
                throw new JSONException("The backup contains an invalid setting.");
            }
            restored.put(key, decode(encoded));
        }
        return restored;
    }

    public static void restore(SharedPreferences preferences, Map<String, Object> values)
            throws IOException {
        if (preferences == null || values == null) {
            throw new IOException("NextBell could not read the restored data.");
        }
        // Backups are portable data snapshots, not permission/consent snapshots.
        // Merge validated user data without clearing unrelated runtime preferences.
        SharedPreferences.Editor editor = preferences.edit();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (!isPortablePreferenceKey(key)) {
                throw new IOException("The backup contains a protected or invalid setting.");
            }
            if (value instanceof String) {
                editor.putString(key, (String) value);
            } else if (value instanceof Boolean) {
                editor.putBoolean(key, (Boolean) value);
            } else if (value instanceof Integer) {
                editor.putInt(key, (Integer) value);
            } else if (value instanceof Long) {
                editor.putLong(key, (Long) value);
            } else if (value instanceof Float) {
                editor.putFloat(key, (Float) value);
            } else if (value instanceof Set<?>) {
                Set<String> strings = new TreeSet<>();
                for (Object item : (Set<?>) value) {
                    if (!(item instanceof String)) {
                        throw new IOException("The backup contains an invalid text list.");
                    }
                    strings.add((String) item);
                }
                editor.putStringSet(key, strings);
            } else {
                throw new IOException("The backup contains an unsupported setting.");
            }
        }
        // Require a fresh in-app opt-in after restore, even when the old install
        // had notification access enabled. System-level access itself is not
        // granted or changed by this method.
        editor.remove("sms_transaction_tracking_enabled");
        editor.putBoolean(PaymentAlertService.KEY_ENABLED, false);
        if (!editor.commit()) {
            throw new IOException("NextBell could not save the restored data.");
        }
    }

    /**
     * Returns whether a preference belongs in a portable user-data backup.
     * Permission, consent, telemetry and runtime state must be re-established
     * on the destination install and must never be enabled by importing JSON.
     */
    static boolean isValidPreferenceKey(String key) {
        if (key == null || key.isEmpty() || key.length() > 150) return false;
        for (int i = 0; i < key.length(); i++) {
            if (Character.isISOControl(key.charAt(i))) return false;
        }
        return true;
    }

    static boolean isPortablePreferenceKey(String key) {
        if (!isValidPreferenceKey(key)) return false;
        String normalized = key.toLowerCase(Locale.ROOT);
        if ("sms_transaction_tracking_enabled".equals(normalized)
                || "payment_notification_tracking_enabled".equals(normalized)
                || "pending_payment_alert_setup".equals(normalized)
                || "notification_permission_requested".equals(normalized)) {
            return false;
        }
        return !normalized.startsWith("payment_alert_")
                && !normalized.startsWith("payment_listener_")
                && !normalized.startsWith("payment_notification_callback_")
                && !normalized.startsWith("payment_last_callback_")
                && !normalized.startsWith("payment_last_notification_")
                && !normalized.startsWith("payment_sms_")
                && !normalized.startsWith("study_coach_")
                && !normalized.startsWith("appcheck_")
                && !normalized.startsWith("firebase_");
    }

    private static JSONObject encode(Object value) throws JSONException {
        JSONObject encoded = new JSONObject();
        if (value instanceof String) {
            encoded.put("type", "string");
            encoded.put("value", value);
        } else if (value instanceof Boolean) {
            encoded.put("type", "boolean");
            encoded.put("value", value);
        } else if (value instanceof Integer) {
            encoded.put("type", "integer");
            encoded.put("value", value);
        } else if (value instanceof Long) {
            encoded.put("type", "long");
            encoded.put("value", value);
        } else if (value instanceof Float) {
            encoded.put("type", "float");
            encoded.put("value", value);
        } else if (value instanceof Set<?>) {
            JSONArray items = new JSONArray();
            Set<String> sortedItems = new TreeSet<>();
            for (Object item : (Set<?>) value) {
                if (!(item instanceof String)) {
                    throw new JSONException("Unsupported value in a string setting.");
                }
                sortedItems.add((String) item);
            }
            for (String item : sortedItems) items.put(item);
            encoded.put("type", "string_set");
            encoded.put("value", items);
        } else {
            throw new JSONException("NextBell found a setting it cannot export.");
        }
        return encoded;
    }

    private static Object decode(JSONObject encoded) throws JSONException {
        String type = encoded.optString("type");
        switch (type) {
            case "string":
                return encoded.getString("value");
            case "boolean":
                return encoded.getBoolean("value");
            case "integer":
                return encoded.getInt("value");
            case "long":
                return encoded.getLong("value");
            case "float":
                double number = encoded.getDouble("value");
                if (Double.isNaN(number) || Double.isInfinite(number)
                        || number < -Float.MAX_VALUE || number > Float.MAX_VALUE) {
                    throw new JSONException("The backup contains an invalid number.");
                }
                return (float) number;
            case "string_set":
                JSONArray items = encoded.getJSONArray("value");
                Set<String> strings = new TreeSet<>();
                for (int i = 0; i < items.length(); i++) {
                    strings.add(items.getString(i));
                }
                return strings;
            default:
                throw new JSONException("The backup uses an unsupported setting type.");
        }
    }
}
