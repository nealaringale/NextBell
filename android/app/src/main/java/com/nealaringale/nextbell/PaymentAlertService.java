package com.nealaringale.nextbell;

import android.content.SharedPreferences;

import java.time.LocalDate;

/** Locally parses transaction alerts and saves derived ledger fields, never alert text. */
public final class PaymentAlertService {
    public static final String PREFS_NAME = "nextbell_profile";
    public static final String KEY_ENABLED = "sms_transaction_tracking_enabled";
    public static final String KEY_LAST_NOTIFICATION_AT = "payment_alert_last_seen_at";
    public static final String KEY_LAST_NOTIFICATION_PACKAGE = "payment_alert_last_package";
    public static final String KEY_LAST_NOTIFICATION_RESULT = "payment_alert_last_result";
    public static final String KEY_NOTIFICATION_IMPORTED_COUNT = "payment_alert_imported_count";
    public static final String KEY_NOTIFICATION_SEEN_COUNT = "payment_alert_seen_count";
    public static final String KEY_LISTENER_CONNECTED = "payment_listener_connected";
    public static final String KEY_LISTENER_CONNECTED_AT = "payment_listener_connected_at";
    public static final String KEY_NOTIFICATION_CALLBACK_COUNT = "payment_notification_callback_count";
    public static final String KEY_LAST_CALLBACK_PACKAGE = "payment_last_callback_package";
    public static final String KEY_LAST_CALLBACK_AT = "payment_last_callback_at";
    public static final String KEY_LAST_CALLBACK_RESULT = "payment_last_callback_result";
    public static final String KEY_LAST_NOTIFICATION_AMOUNT = "payment_alert_last_amount_paise";
    public static final String KEY_LAST_NOTIFICATION_DIRECTION = "payment_alert_last_direction";
    public static final String KEY_LAST_NOTIFICATION_MERCHANT = "payment_alert_last_merchant";
    public static final String KEY_LAST_NOTIFICATION_CATEGORY = "payment_alert_last_category";
    public static final String ACTION_NOTIFICATION_PROCESSED =
            "com.nealaringale.nextbell.ACTION_PAYMENT_ALERT_PROCESSED";

    private PaymentAlertService() {}

    public static boolean isEnabled(SharedPreferences preferences) {
        return preferences.getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(SharedPreferences preferences, boolean enabled) {
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static void recordListenerConnected(SharedPreferences preferences) {
        preferences.edit()
                .putBoolean(KEY_LISTENER_CONNECTED, true)
                .putLong(KEY_LISTENER_CONNECTED_AT, System.currentTimeMillis())
                .putString(KEY_LAST_CALLBACK_RESULT, "Notification listener connected")
                .apply();
    }

    public static void recordListenerDisconnected(SharedPreferences preferences) {
        preferences.edit()
                .putBoolean(KEY_LISTENER_CONNECTED, false)
                .putString(KEY_LAST_CALLBACK_RESULT, "Notification listener disconnected")
                .apply();
    }

    public static void recordNotificationCallback(
            SharedPreferences preferences, String packageName
    ) {
        preferences.edit()
                .putLong(KEY_NOTIFICATION_CALLBACK_COUNT,
                        preferences.getLong(KEY_NOTIFICATION_CALLBACK_COUNT, 0L) + 1L)
                .putString(KEY_LAST_CALLBACK_PACKAGE, packageName == null ? "" : packageName)
                .putLong(KEY_LAST_CALLBACK_AT, System.currentTimeMillis())
                .putString(KEY_LAST_CALLBACK_RESULT, "Notification callback received")
                .apply();
    }

    public static void recordNotificationCallbackIgnored(
            SharedPreferences preferences, String reason
    ) {
        preferences.edit().putString(KEY_LAST_CALLBACK_RESULT, reason).apply();
    }

    /** Records one supported notification and adds a matching transaction only once. */
    public static synchronized boolean processNotification(
            SharedPreferences preferences, String packageName, String title,
            String body, LocalDate receivedDate
    ) {
        return processNotification(preferences, packageName, title, body, receivedDate, 0L);
    }

    public static synchronized boolean processNotification(
            SharedPreferences preferences, String packageName, String title,
            String body, LocalDate receivedDate, long eventTimestampMillis
    ) {
        SmsTransactionParser.ParsedTransaction parsed =
                SmsTransactionParser.parseNotification(
                        packageName, title, body, receivedDate, eventTimestampMillis
                );
        if (parsed == null) {
            String reason = SmsTransactionParser.notificationFailureReason(
                    packageName, title, body, receivedDate
            );
            preferences.edit()
                    .putString(KEY_LAST_NOTIFICATION_RESULT, reason)
                    .putLong(KEY_LAST_NOTIFICATION_AMOUNT, 0L)
                    .putString(KEY_LAST_NOTIFICATION_DIRECTION, "")
                    .putString(KEY_LAST_NOTIFICATION_MERCHANT, "")
                    .putString(KEY_LAST_NOTIFICATION_CATEGORY, "")
                    .apply();
            return false;
        }

        ExpenseStore.Expense expense = toExpense(
                preferences, parsed, ExpenseStore.nextId(preferences), "NOTIFICATION"
        );
        if (!ExpenseStore.insertIfAbsent(preferences, expense)) {
            preferences.edit()
                    .putString(KEY_LAST_NOTIFICATION_RESULT, "Duplicate ignored")
                    .putLong(KEY_LAST_NOTIFICATION_AMOUNT, parsed.amountPaise)
                    .putString(KEY_LAST_NOTIFICATION_DIRECTION, parsed.direction)
                    .putString(KEY_LAST_NOTIFICATION_MERCHANT, parsed.merchant)
                    .putString(KEY_LAST_NOTIFICATION_CATEGORY, parsed.category)
                    .apply();
            return false;
        }

        long importedCount = preferences.getLong(KEY_NOTIFICATION_IMPORTED_COUNT, 0L) + 1L;
        String amountText = java.math.BigDecimal.valueOf(parsed.amountPaise, 2)
                .stripTrailingZeros().toPlainString();
        String directionText = SmsTransactionParser.CREDIT.equals(parsed.direction)
                ? "credit" : "debit";
        preferences.edit()
                .putString(KEY_LAST_NOTIFICATION_RESULT,
                        "Added ₹" + amountText + " " + directionText + " · " + parsed.merchant)
                .putLong(KEY_NOTIFICATION_IMPORTED_COUNT, importedCount)
                .putLong(KEY_LAST_NOTIFICATION_AMOUNT, parsed.amountPaise)
                .putString(KEY_LAST_NOTIFICATION_DIRECTION, parsed.direction)
                .putString(KEY_LAST_NOTIFICATION_MERCHANT, parsed.merchant)
                .putString(KEY_LAST_NOTIFICATION_CATEGORY, parsed.category)
                .apply();
        return true;
    }

    public static void recordNotificationSeen(SharedPreferences preferences, String packageName) {
        preferences.edit()
                .putLong(KEY_LAST_NOTIFICATION_AT, System.currentTimeMillis())
                .putString(KEY_LAST_NOTIFICATION_PACKAGE, packageName == null ? "" : packageName)
                .putLong(KEY_NOTIFICATION_SEEN_COUNT,
                        preferences.getLong(KEY_NOTIFICATION_SEEN_COUNT, 0L) + 1L)
                .putString(KEY_LAST_NOTIFICATION_RESULT, "Reading notification preview")
                .putLong(KEY_LAST_NOTIFICATION_AMOUNT, 0L)
                .putString(KEY_LAST_NOTIFICATION_DIRECTION, "")
                .putString(KEY_LAST_NOTIFICATION_MERCHANT, "")
                .putString(KEY_LAST_NOTIFICATION_CATEGORY, "")
                .apply();
    }

    public static void recordNotificationProcessingError(
            SharedPreferences preferences, RuntimeException error
    ) {
        String kind = error == null ? "Unknown error" : error.getClass().getSimpleName();
        preferences.edit()
                .putString(KEY_LAST_NOTIFICATION_RESULT, "Processing error: " + kind)
                .apply();
    }

    private static ExpenseStore.Expense toExpense(
            SharedPreferences preferences,
            SmsTransactionParser.ParsedTransaction parsed,
            long id,
            String source
    ) {
        String category = parsed.category;
        if (SmsTransactionParser.DEBIT.equals(parsed.direction)) {
            String learned = ExpenseStore.learnedMerchantCategory(preferences, parsed.merchant);
            if (!learned.isEmpty()) category = learned;
        }
        return new ExpenseStore.Expense(
                id, parsed.amountPaise, parsed.date, category, "", parsed.paymentMode,
                parsed.merchant, source, parsed.confidence, parsed.fingerprint,
                parsed.direction, parsed.availableBalancePaise,
                parsed.referenceId, parsed.accountSuffix, parsed.eventTimestampMillis
        );
    }

}
        } catch (SecurityException | IllegalArgumentException ignored) {
        }
        if (imported > 0) ExpenseStore.save(preferences, expenses);
        preferences.edit().putString(KEY_LAST_SMS_RESULT, imported > 0
                ? "Imported " + imported + " recent bank transactions"
                : "No supported bank transactions found in recent inbox").apply();
        return imported;
    }
}
