package com.nealaringale.nextbell;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ExpenseStore {
    private static final String KEY_EXPENSES = "expenses_v1";
    private static final String KEY_BUDGET_PREFIX = "expense_budget_";
    private static final String KEY_DAILY_LIMIT = "expense_daily_limit";
    private static final String KEY_WEEKLY_ALLOWANCE = "expense_weekly_allowance";
    private static final String KEY_ALERT_THRESHOLD = "expense_alert_threshold";
    private static final String KEY_ALERT_ENABLED = "expense_alert_enabled";
    private static final String KEY_ALERT_LAST_NOTIFIED = "expense_alert_last_notified";

    public static final String[] CATEGORIES = {
            "Food & Drinks",
            "Tea & Coffee",
            "Travel",
            "Transport & Fuel",
            "College",
            "Rent & Accommodation",
            "Groceries",
            "Home & Bills",
            "Bills & Recharge",
            "Mobile",
            "Subscriptions",
            "Personal",
            "Fun & Social",
            "Shopping",
            "Health",
            "Transfers & ATM",
            "Income & Refunds",
            "Other"
    };

    public static final String[] PAYMENT_MODES = {
            "UPI", "ATM", "Card", "NEFT", "IMPS", "RTGS", "Bank Transfer", "Cash", "Other"
    };

    public static final class Expense {
        public long id;
        public long amountPaise;
        public LocalDate date;
        public String category;
        public String note;
        public String paymentMode;
        public String merchant;
        public String source;
        public float confidence;
        public String fingerprint;
        public String direction;
        public long availableBalancePaise;
        public String referenceId;
        public String accountSuffix;
        public long eventTimestampMillis;

        public Expense(long id, long amountPaise, LocalDate date,
                       String category, String note, String paymentMode) {
            this(id, amountPaise, date, category, note, paymentMode,
                    "", "MANUAL", 1.0f, "", PaymentTransactionParser.DEBIT, -1L,
                    "", "", 0L);
        }

        public Expense(long id, long amountPaise, LocalDate date,
                       String category, String note, String paymentMode,
                       String merchant, String source,
                       float confidence, String fingerprint) {
            this(id, amountPaise, date, category, note, paymentMode, merchant, source,
                    confidence, fingerprint, PaymentTransactionParser.DEBIT, -1L,
                    "", "", 0L);
        }

        public Expense(long id, long amountPaise, LocalDate date,
                       String category, String note, String paymentMode,
                       String merchant, String source, float confidence,
                       String fingerprint, String direction, long availableBalancePaise) {
            this(id, amountPaise, date, category, note, paymentMode, merchant, source,
                    confidence, fingerprint, direction, availableBalancePaise, "", "", 0L);
        }

        public Expense(long id, long amountPaise, LocalDate date,
                       String category, String note, String paymentMode,
                       String merchant, String source, float confidence,
                       String fingerprint, String direction, long availableBalancePaise,
                       String referenceId, String accountSuffix, long eventTimestampMillis) {
            this.id = id;
            this.amountPaise = amountPaise;
            this.date = date;
            this.category = category;
            this.note = note;
            this.paymentMode = paymentMode;
            this.merchant = merchant == null ? "" : merchant;
            this.source = source == null ? "MANUAL" : source;
            this.confidence = confidence;
            this.fingerprint = fingerprint == null ? "" : fingerprint;
            this.direction = PaymentTransactionParser.CREDIT.equals(direction)
                    ? PaymentTransactionParser.CREDIT : PaymentTransactionParser.DEBIT;
            this.availableBalancePaise = availableBalancePaise >= 0L
                    ? availableBalancePaise : -1L;
            this.referenceId = referenceId == null ? "" : referenceId;
            this.accountSuffix = accountSuffix == null ? "" : accountSuffix;
            this.eventTimestampMillis = Math.max(0L, eventTimestampMillis);
        }
    }

    private ExpenseStore() {}

    public static List<Expense> load(SharedPreferences prefs) {
        List<Expense> result = new ArrayList<>();
        String raw = prefs.getString(KEY_EXPENSES, "[]");

        JSONArray array;
        try {
            array = new JSONArray(raw);
        } catch (Exception ignored) {
            // A malformed store is shown as empty but remains untouched on disk.
            return result;
        }

        for (int i = 0; i < array.length(); i++) {
            try {
                JSONObject item = array.getJSONObject(i);
                long amountPaise = item.optLong("amountPaise", -1L);
                if (amountPaise < 0L) continue;
                result.add(new Expense(
                        item.optLong("id"),
                        amountPaise,
                        LocalDate.parse(item.optString("date")),
                        normalizeCategory(item.optString("category", "Other")),
                        item.optString("note", ""),
                        item.optString("paymentMode", "UPI"),
                        item.optString("merchant", ""),
                        item.optString("source", "MANUAL"),
                        (float) item.optDouble("confidence", 1.0),
                        item.optString("fingerprint", ""),
                        item.optString("direction", PaymentTransactionParser.DEBIT),
                        item.optLong("availableBalancePaise", -1L),
                        item.optString("referenceId", ""),
                        item.optString("accountSuffix", ""),
                        item.optLong("eventTimestampMillis", 0L)
                ));
            } catch (Exception ignored) {
                // Skip one damaged row without hiding the rest of the ledger.
            }
        }

        sortNewestFirst(result);
        return result;
    }

    static void sortNewestFirst(List<Expense> expenses) {
        expenses.sort(Comparator.comparing((Expense e) -> e.date).reversed()
                .thenComparing(Comparator.comparingLong((Expense e) -> e.id).reversed()));
    }

    public static void save(SharedPreferences prefs, List<Expense> expenses) {
        JSONArray array = new JSONArray();

        for (Expense expense : expenses) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", expense.id);
                item.put("amountPaise", expense.amountPaise);
                item.put("date", expense.date.toString());
                item.put("category", expense.category);
                item.put("note", expense.note);
                item.put("paymentMode", expense.paymentMode);
                item.put("merchant", expense.merchant);
                item.put("source", expense.source);
                item.put("confidence", expense.confidence);
                item.put("fingerprint", expense.fingerprint);
                item.put("direction", expense.direction);
                item.put("availableBalancePaise", expense.availableBalancePaise);
                item.put("referenceId", expense.referenceId);
                item.put("accountSuffix", expense.accountSuffix);
                item.put("eventTimestampMillis", expense.eventTimestampMillis);
                array.put(item);
            } catch (Exception ignored) {
                // Skip only an invalid object; other expenses remain persisted.
            }
        }

        prefs.edit().putString(KEY_EXPENSES, array.toString()).apply();
    }

    public static void upsert(SharedPreferences prefs, Expense updated) {
        List<Expense> expenses = load(prefs);
        boolean replaced = false;

        for (int i = 0; i < expenses.size(); i++) {
            if (expenses.get(i).id == updated.id) {
                expenses.set(i, updated);
                replaced = true;
                break;
            }
        }

        if (!replaced) expenses.add(updated);
        save(prefs, expenses);
    }

    public static void delete(SharedPreferences prefs, long id) {
        List<Expense> expenses = load(prefs);
        expenses.removeIf(expense -> expense.id == id);
        save(prefs, expenses);
    }
    /**
     * Atomically inserts an auto-imported transaction only if the same event
     * has not already arrived through SMS, inbox scan or notification preview.
     */
    public static synchronized boolean insertIfAbsent(
            SharedPreferences prefs, Expense candidate
    ) {
        if (candidate == null) return false;
        List<Expense> expenses = load(prefs);
        if (isDuplicate(expenses, candidate)) return false;
        expenses.add(candidate);
        save(prefs, expenses);
        return true;
    }

    /** Pure ledger comparison so duplicate rules can be regression-tested. */
    public static boolean isDuplicate(List<Expense> existing, Expense candidate) {
        if (existing == null || candidate == null) return false;
        for (Expense stored : existing) {
            if (stored == null) continue;
            if (!candidate.fingerprint.isEmpty()
                    && candidate.fingerprint.equals(stored.fingerprint)) return true;

            if (!candidate.referenceId.isEmpty()
                    && candidate.referenceId.equalsIgnoreCase(stored.referenceId)) return true;

            boolean sameRail = candidate.paymentMode.equalsIgnoreCase(stored.paymentMode)
                    || "Other".equalsIgnoreCase(candidate.paymentMode)
                    || "Other".equalsIgnoreCase(stored.paymentMode);
            if (candidate.amountPaise != stored.amountPaise
                    || !candidate.date.equals(stored.date)
                    || !candidate.direction.equals(stored.direction)
                    || !sameRail) {
                continue;
            }

            long candidateAt = candidate.eventTimestampMillis;
            long storedAt = stored.eventTimestampMillis;
            if (candidateAt <= 0L || storedAt <= 0L) continue;
            long delta = candidateAt >= storedAt
                    ? candidateAt - storedAt : storedAt - candidateAt;

            String candidateAccount = digits(candidate.accountSuffix);
            String storedAccount = digits(stored.accountSuffix);
            boolean sameAccount = !candidateAccount.isEmpty()
                    && candidateAccount.equals(storedAccount);
            String candidateMerchant = normalizedMerchant(candidate.merchant);
            String storedMerchant = normalizedMerchant(stored.merchant);
            boolean sameMerchant = !candidateMerchant.isEmpty()
                    && !storedMerchant.isEmpty()
                    && !candidateMerchant.equals("unidentified merchant")
                    && candidateMerchant.equals(storedMerchant);

            // Semantic matching is primarily for SMS <-> notification reconciliation.
            // Same-source duplicate deliveries should already share the normalized
            // fingerprint/reference; do not collapse a second genuine same-merchant spend.
            boolean crossSource = !candidate.source.equalsIgnoreCase(stored.source);
            if (!crossSource) continue;

            // Account suffix + amount + direction + rail + close event time is a
            // strong cross-source match. Without account data, require an exact
            // merchant and a tighter window to avoid collapsing separate purchases.
            if (sameAccount && delta <= 120_000L) return true;
            if (sameMerchant && delta <= 45_000L) return true;
        }
        return false;
    }

    private static String digits(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    private static String normalizedMerchant(String value) {
        return value == null ? "" : value.toLowerCase(java.util.Locale.ENGLISH)
                .replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
    }

    public static boolean hasFingerprint(SharedPreferences prefs, String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) return false;
        for (Expense expense : load(prefs)) {
            if (fingerprint.equals(expense.fingerprint)) return true;
        }
        return false;
    }

    public static long nextId(SharedPreferences prefs) {
        long next = System.currentTimeMillis();
        for (Expense expense : load(prefs)) {
            if (expense.id >= next && expense.id < Long.MAX_VALUE) next = expense.id + 1L;
        }
        return next;
    }

    public static int deleteByFingerprint(SharedPreferences prefs, String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) return 0;
        List<Expense> expenses = load(prefs);
        int before = expenses.size();
        expenses.removeIf(expense -> fingerprint.equals(expense.fingerprint));
        if (expenses.size() != before) save(prefs, expenses);
        return before - expenses.size();
    }

    public static void learnMerchantCategory(SharedPreferences prefs,
                                              String merchant, String category) {
        if (merchant == null || merchant.trim().isEmpty() || !isKnownCategory(category)) return;

        String key = merchantKey(merchant);
        try {
            org.json.JSONObject aliases = new org.json.JSONObject(
                    prefs.getString("expense_merchant_categories", "{}")
            );
            aliases.put(key, category);
            prefs.edit().putString("expense_merchant_categories", aliases.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static String learnedMerchantCategory(SharedPreferences prefs, String merchant) {
        if (merchant == null || merchant.trim().isEmpty()) return "";
        try {
            org.json.JSONObject aliases = new org.json.JSONObject(
                    prefs.getString("expense_merchant_categories", "{}")
            );
            return aliases.optString(merchantKey(merchant), "");
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String merchantKey(String merchant) {
        return merchant.trim().toLowerCase(java.util.Locale.ENGLISH)
                .replaceAll("\\s+", " ")
                .replaceAll("[^a-z0-9 ]", "");
    }


    public static List<Expense> forMonth(SharedPreferences prefs, LocalDate monthAnchor) {
        List<Expense> result = new ArrayList<>();
        LocalDate first = monthAnchor.withDayOfMonth(1);
        LocalDate last = first.plusMonths(1);

        for (Expense expense : load(prefs)) {
            if (!expense.date.isBefore(first) && expense.date.isBefore(last)) {
                result.add(expense);
            }
        }

        sortNewestFirst(result);
        return result;
    }

    public static long totalPaise(List<Expense> expenses) {
        long total = 0L;
        for (Expense expense : expenses) {
            if (PaymentTransactionParser.CREDIT.equals(expense.direction)) continue;
            long amountPaise = Math.max(0L, expense.amountPaise);
            if (Long.MAX_VALUE - total < amountPaise) return Long.MAX_VALUE;
            total += amountPaise;
        }
        return total;
    }

    public static Map<String, Long> categoryTotals(List<Expense> expenses) {
        Map<String, Long> totals = new HashMap<>();
        for (String category : CATEGORIES) totals.put(category, 0L);

        for (Expense expense : expenses) {
            if (PaymentTransactionParser.CREDIT.equals(expense.direction)) continue;
            long old = totals.containsKey(expense.category) ? totals.get(expense.category) : 0L;
            long amountPaise = Math.max(0L, expense.amountPaise);
            long next = Long.MAX_VALUE - old < amountPaise
                    ? Long.MAX_VALUE
                    : old + amountPaise;
            totals.put(expense.category, next);
        }
        return totals;
    }

    public static long budgetPaise(SharedPreferences prefs, LocalDate monthAnchor) {
        return prefs.getLong(KEY_BUDGET_PREFIX + monthKey(monthAnchor), 0L);
    }

    public static void setBudgetPaise(SharedPreferences prefs, LocalDate monthAnchor, long paise) {
        prefs.edit()
                .putLong(KEY_BUDGET_PREFIX + monthKey(monthAnchor), Math.max(0L, paise))
                .apply();
    }

    private static String monthKey(LocalDate monthAnchor) {
        return monthAnchor.withDayOfMonth(1).toString().substring(0, 7);
    }

    private static String normalizeCategory(String value) {
        if (value == null) return "Other";
        switch (value) {
            case "Food": return "Food & Drinks";
            case "College & Study": return "College";
            case "Bills": return "Home & Bills";
            case "Mobile & Data": return "Mobile";
            case "Personal Care": return "Personal";
            case "Entertainment": return "Fun & Social";
            case "Transport": return "Travel";
            case "Fuel": return "Transport & Fuel";
            case "Rent": return "Rent & Accommodation";
            case "Recharge": return "Bills & Recharge";
            default: return isKnownCategory(value) ? value : "Other";
        }
    }

    private static boolean isKnownCategory(String value) {
        for (String category : CATEGORIES) {
            if (category.equals(value)) return true;
        }
        return false;
    }

    public static long totalForDate(SharedPreferences prefs, LocalDate date) {
        long total = 0L;
        for (Expense expense : load(prefs)) {
            if (date.equals(expense.date)
                    && !PaymentTransactionParser.CREDIT.equals(expense.direction)) {
                if (Long.MAX_VALUE - total < expense.amountPaise) return Long.MAX_VALUE;
                total += expense.amountPaise;
            }
        }
        return total;
    }

    public static long totalBetween(SharedPreferences prefs, LocalDate startInclusive, LocalDate endExclusive) {
        long total = 0L;
        for (Expense expense : load(prefs)) {
            if (!PaymentTransactionParser.CREDIT.equals(expense.direction)
                    && !expense.date.isBefore(startInclusive) && expense.date.isBefore(endExclusive)) {
                if (Long.MAX_VALUE - total < expense.amountPaise) return Long.MAX_VALUE;
                total += expense.amountPaise;
            }
        }
        return total;
    }

    public static long totalReceivedPaise(List<Expense> transactions) {
        long total = 0L;
        for (Expense transaction : transactions) {
            if (!PaymentTransactionParser.CREDIT.equals(transaction.direction)) continue;
            long amount = Math.max(0L, transaction.amountPaise);
            if (Long.MAX_VALUE - total < amount) return Long.MAX_VALUE;
            total += amount;
        }
        return total;
    }

    public static long dailyLimitPaise(SharedPreferences prefs) {
        return prefs.getLong(KEY_DAILY_LIMIT, 0L);
    }

    public static void setDailyLimitPaise(SharedPreferences prefs, long paise) {
        prefs.edit().putLong(KEY_DAILY_LIMIT, Math.max(0L, paise)).apply();
    }

    public static long weeklyAllowancePaise(SharedPreferences prefs) {
        return Math.max(0L, prefs.getLong(KEY_WEEKLY_ALLOWANCE, 0L));
    }

    public static void setWeeklyAllowancePaise(SharedPreferences prefs, long paise) {
        prefs.edit().putLong(KEY_WEEKLY_ALLOWANCE, Math.max(0L, paise)).apply();
    }

    public static long dailyAlertThresholdPaise(SharedPreferences prefs) {
        return prefs.getLong(KEY_ALERT_THRESHOLD, 5000L);
    }

    public static void setDailyAlertThresholdPaise(SharedPreferences prefs, long paise) {
        prefs.edit().putLong(KEY_ALERT_THRESHOLD, Math.max(0L, paise)).apply();
    }

    public static boolean dailyAlertsEnabled(SharedPreferences prefs) {
        return prefs.getBoolean(KEY_ALERT_ENABLED, true);
    }

    public static void setDailyAlertsEnabled(SharedPreferences prefs, boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_ENABLED, enabled).apply();
    }

    public static String lastAlertNotifiedDate(SharedPreferences prefs) {
        return prefs.getString(KEY_ALERT_LAST_NOTIFIED, "");
    }

    public static void setLastAlertNotifiedDate(SharedPreferences prefs, String date) {
        prefs.edit().putString(KEY_ALERT_LAST_NOTIFIED, date == null ? "" : date).apply();
    }

    public static int spendingStreakDays(SharedPreferences prefs, LocalDate endDate) {
        long limit = dailyLimitPaise(prefs);
        if (limit <= 0L || endDate == null) return 0;

        // Do not award a streak for dates before the user's first recorded expense.
        // After tracking has begun, a zero-spend day is a valid under-budget day.
        LocalDate firstRecordedDate = null;
        for (Expense expense : load(prefs)) {
            if (expense.date != null
                    && (firstRecordedDate == null || expense.date.isBefore(firstRecordedDate))) {
                firstRecordedDate = expense.date;
            }
        }
        if (firstRecordedDate == null || endDate.isBefore(firstRecordedDate)) return 0;

        int streak = 0;
        LocalDate cursor = endDate;
        for (int i = 0; i < 366 && !cursor.isBefore(firstRecordedDate); i++) {
            if (totalForDate(prefs, cursor) <= limit) {
                streak++;
                cursor = cursor.minusDays(1);
            } else {
                break;
            }
        }
        return streak;
    }

    public static Map<String, Long> categoryTotalsForMonth(SharedPreferences prefs, LocalDate monthAnchor) {
        return categoryTotals(forMonth(prefs, monthAnchor));
    }

    public static long parseAmountToPaise(String raw) {
        if (raw == null) throw new NumberFormatException("Amount is empty");

        String normalized = raw.trim()
                .replace(",", "")
                .replaceAll("\\s+", "")
                .replaceFirst("(?i)^(?:₹|rs\\.?|inr)", "");
        if (!normalized.matches("[0-9]+(?:\\.[0-9]+)?")) {
            throw new NumberFormatException("Enter a valid amount, for example 1200 or 1200.50");
        }

        BigDecimal amount = new BigDecimal(normalized);
        if (amount.signum() < 0) throw new NumberFormatException("Negative amount");
        return amount.movePointRight(2)
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .longValueExact();
    }
}
