package com.nealaringale.nextbell;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses a narrow set of bank transaction alerts without retaining the message text. */
public final class SmsTransactionParser {
    private static final Pattern AMOUNT = Pattern.compile(
            "(?i)(?:₹|\\bINR\\b|\\bRs\\.?\\s*)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    );
    // Truecaller and some bank notification templates render the amount as "- Rs1.00"
    // and omit the underlying SMS text from the standard notification extras.
    private static final Pattern SIGNED_DEBIT_AMOUNT = Pattern.compile(
            "(?i)(?:^|[\\s(])[-−]\\s*(?:₹|\\bINR\\b|\\bRs\\.?\\s*)\\s*"
                    + "([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    );
    private static final Pattern BALANCE = Pattern.compile(
            "(?i)(?:(?:available|avl\\.?|closing|current|ledger|account|acct|a/c)\\s+)?"
                    + "(?:balance|bal\\.?)(?:\\s+(?:is|of))?\\s*[:=\\-]?\\s*"
                    + "(?:₹|INR|Rs\\.?\\s*)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    );
    private static final Pattern BARE_TRANSACTION_AMOUNT = Pattern.compile(
            "(?i)\\b(?:debited|credited|deducted|withdrawn|spent|charged)\\s+"
                    + "(?:by|of|with|for|amount(?:\\s+of)?)\\s+"
                    + "(?:₹|INR|Rs\\.?\\s*)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\b"
    );
    private static final Pattern REFERENCE_ID = Pattern.compile(
            "(?i)\\b(?:UTR(?:\\s*(?:NO|NUMBER))?|RRN|"
                    + "(?:UPI\\s*)?REF(?:ERENCE)?(?:\\s*(?:NO|NUMBER))?|"
                    + "TXN(?:SACTION)?\\s*ID|TRANSACTION\\s*ID)\\b"
                    + "\\s*[:#=\\-]?\\s*([A-Z0-9]{8,30})"
    );
    private static final Pattern ACCOUNT_SUFFIX = Pattern.compile(
            "(?i)(?:\\b(?:a/c|acct|account|card)(?:\\s*(?:no\\.?|ending|xx))?"
                    + "\\s*[:#-]?\\s*(?:[x*]{2,})?|[x*]{2,})"
                    + "([0-9]{3,6})\\b"
    );
    private static final Pattern CREDIT_AMOUNT_ACTION = Pattern.compile(
            "(?i)\\b(?:refund(?:ed)?|reversal|reversed|cashback|credited|received|"
                    + "deposited|deposit)\\b"
    );
    private static final Pattern HARD_DEBIT_AMOUNT_ACTION = Pattern.compile(
            "(?i)\\b(?:debited|deducted|withdrawn|withdrawal|spent|charged|paid|sent|"
                    + "transferred|transfer)\\b"
    );
    private static final Pattern EXPLICIT_DATE = Pattern.compile(
            "(?i)(?:on|dated|txn(?:\\s+date)?)\\s*[:\\-]?\\s*"
                    + "(\\d{1,2})[-/ ]([A-Za-z]{3,9}|\\d{1,2})[-/ ](\\d{2,4})"
    );
    // "credited to VPA" describes the UPI payee, not money credited to the sender's account.
    private static final Pattern CREDIT_TERMS = Pattern.compile(
            "(?i)\\b(?:refund(?:ed)?|reversal|reversed|cashback|credit\\s+received|"
                    + "payment\\s+received|you\\s+received|received\\s+from|"
                    + "(?:amount|funds|money)\\s+credited|credited\\s+with|"
                    + "credit(?:ed)?\\s+(?:(?:to|into)\\s+)?(?:(?:your|my|the)\\s+)?(?:account|a/c)|"
                    + "(?:(?:your|my|the)\\s+)?account\\s+(?:has\\s+been\\s+)?credited|"
                    + "received\\s+(?:into|in)\\s+(?:(?:your|my|the)\\s+)?(?:account|a/c)|"
                    + "deposit(?:ed)?\\s+(?:into|to)\\s+(?:(?:your|my|the)\\s+)?(?:account|a/c))\\b"
    );
    private static final Pattern DEBIT_TERMS = Pattern.compile(
            "(?i)\\b(?:debited|deducted|withdrawn|withdrawal|spent|purchase|purchased|sent|charged|"
                    + "paid|transfer\\s+to|transferred\\s+to)\\b"
    );
    private static final Pattern RAIL_SUCCESS = Pattern.compile(
            "(?i)(?:upi|atm|pos|neft|imps|rtgs|card|nach|ach|payment|transaction).{0,90}"
                    + "(?:successful|successfully|completed|processed|paid)"
    );
    private static final Pattern FAILED = Pattern.compile(
            "(?i)\\b(?:failed|failure|declined|unsuccessful|rejected|pending|not processed)\\b"
    );
    private static final Pattern TRANSACTION_CONTEXT = Pattern.compile(
            "(?i)\\b(?:debited|debit|deducted|withdrawn|withdrawal|spent|purchase|purchased|paid|charged|payment|"
                    + "transfer|transferred|sent|received|credited|refund|cashback|deposit|txn|transaction)\\b"
    );
    private static final Pattern DEBIT_MERCHANT = Pattern.compile(
            "(?i)\\b(?:(?:paid|sent|transferred|transfer|payment|purchase)\\b.{0,40}?\\bto\\b|"
                    + "(?:merchant(?:\\s+name)?|towards|at|spent\\s+at|spent\\s+on|"
                    + "purchase\\s+at|to))\\s+(.{2,64}?)"
                    + "(?=\\s+(?:on|ref|upi|txn|transaction|avl|available|balance|"
                    + "a/c|ac|from|using|via|through|success|successfully|completed|for|rrn|utr)\\b|[,.;]|$)"
    );
    private static final Pattern CREDIT_COUNTERPARTY = Pattern.compile(
            "(?i)\\b(?:received\\s+from|credited\\s+by|from)\\s+(.{2,64}?)"
                    + "(?=\\s+(?:on|ref|upi|txn|transaction|avl|available|balance|"
                    + "a/c|ac|using|via|rrn|utr)\\b|[,.;]|$)"
    );
    private static final Pattern DEBIT_PAYEE_CREDITED = Pattern.compile(
            "(?i)\\bon\\s+\\d{1,2}[-/ ][A-Za-z]{3,9}[-/ ]\\d{2,4}\\s*[,;:]\\s*"
                    + "([A-Za-z][A-Za-z0-9 &'._-]{1,58}?)\\s+credited\\b"
    );

    public static final String DEBIT = "DEBIT";
    public static final String CREDIT = "CREDIT";

    public static final class ParsedTransaction {
        public final long amountPaise;
        public final long availableBalancePaise;
        public final LocalDate date;
        public final String direction;
        public final String merchant;
        public final String category;
        public final String paymentMode;
        public final float confidence;
        public final String fingerprint;
        public final String referenceId;
        public final String accountSuffix;
        public final long eventTimestampMillis;

        ParsedTransaction(long amountPaise, long availableBalancePaise, LocalDate date,
                          String direction, String merchant, String category,
                          String paymentMode, float confidence, String fingerprint,
                          String referenceId, String accountSuffix, long eventTimestampMillis) {
            this.amountPaise = amountPaise;
            this.availableBalancePaise = availableBalancePaise;
            this.date = date;
            this.direction = direction;
            this.merchant = merchant;
            this.category = category;
            this.paymentMode = paymentMode;
            this.confidence = confidence;
            this.fingerprint = fingerprint;
            this.referenceId = referenceId == null ? "" : referenceId;
            this.accountSuffix = accountSuffix == null ? "" : accountSuffix;
            this.eventTimestampMillis = Math.max(0L, eventTimestampMillis);
        }
    }

    private SmsTransactionParser() {}

    public static ParsedTransaction parse(String sender, String body, LocalDate receivedDate) {
        return parseInternal(sender, body, receivedDate, 0L, false);
    }

    /**
     * Legacy parser-only helper retained for regression fixtures. It validates
     * known bank-style sender IDs, but is not called by the Android platform
     * integration: the app does not read SMS inboxes or receive SMS broadcasts.
     */
    public static ParsedTransaction parseIncomingSms(
            String originatingAddress, String body, LocalDate receivedDate
    ) {
        return parseIncomingSms(originatingAddress, body, receivedDate, 0L);
    }

    public static ParsedTransaction parseIncomingSms(
            String originatingAddress, String body, LocalDate receivedDate,
            long eventTimestampMillis
    ) {
        if (body == null || body.trim().isEmpty() || receivedDate == null) return null;
        return parseInternal(
                originatingAddress, body, receivedDate, eventTimestampMillis, false
        );
    }

    /** Parses a transaction preview only when it came from a supported messaging/payment app. */
    public static ParsedTransaction parseNotification(String packageName, String title,
                                                       String body, LocalDate receivedDate) {
        return parseNotification(packageName, title, body, receivedDate, 0L);
    }

    public static ParsedTransaction parseNotification(String packageName, String title,
                                                       String body, LocalDate receivedDate,
                                                       long eventTimestampMillis) {
        String cleanTitle = title == null ? "" : title.trim();
        String cleanBody = body == null ? "" : body.trim();
        if ((cleanTitle.isEmpty() && cleanBody.isEmpty()) || receivedDate == null
                || !TransactionNotificationAccess.isLikelyFinancialNotification(
                        packageName, cleanTitle, cleanBody)) return null;
        // Keep the title's bank/source and direction evidence with the transaction text.
        String message = cleanTitle.isEmpty() ? cleanBody
                : cleanBody.isEmpty() ? cleanTitle : cleanTitle + ". " + cleanBody;
        ParsedTransaction parsed = parseInternal(
                "PAYMENT_EVENT", message, receivedDate, eventTimestampMillis, true
        );
        if (parsed == null) return null;

        String merchant = parsed.merchant.isEmpty()
                ? "Unidentified merchant" : parsed.merchant;
        return new ParsedTransaction(parsed.amountPaise, parsed.availableBalancePaise,
                parsed.date, parsed.direction, merchant, parsed.category,
                parsed.paymentMode, parsed.confidence, parsed.fingerprint,
                parsed.referenceId, parsed.accountSuffix, parsed.eventTimestampMillis);
    }

    /** Returns a safe, non-sensitive explanation for why a notification was not imported. */
    public static String notificationFailureReason(String packageName, String title,
                                                   String body, LocalDate receivedDate) {
        String cleanTitle = title == null ? "" : title.trim();
        String cleanBody = body == null ? "" : body.trim();
        if ((cleanTitle.isEmpty() && cleanBody.isEmpty()) || receivedDate == null) {
            return "Notification preview contains no readable message text";
        }
        String message = cleanTitle.isEmpty() ? cleanBody
                : cleanBody.isEmpty() ? cleanTitle : cleanTitle + ". " + cleanBody;
        if (FAILED.matcher(message).find()) return "Payment is failed, declined or pending";

        if (extractSignedDebitAmountPaise(message) <= 0L
                && extractTransactionAmountPaise(message) <= 0L) {
            String lower = message.toLowerCase(Locale.ENGLISH);
            boolean bankContext = lower.contains("bank") || lower.contains("account")
                    || lower.contains("a/c") || lower.contains("upi")
                    || lower.contains("debited") || lower.contains("credited")
                    || lower.contains("transaction") || lower.contains("card");
            return bankContext ? "Amount not present in the notification preview"
                    : "Preview does not contain enough bank or payment evidence";
        }
        if (!TransactionNotificationAccess.isLikelyFinancialNotification(
                packageName, title, body)) {
            return "Preview does not contain enough bank or payment evidence";
        }
        boolean hasDirection = DEBIT_TERMS.matcher(message).find()
                || CREDIT_TERMS.matcher(message).find()
                || RAIL_SUCCESS.matcher(message).find()
                || extractSignedDebitAmountPaise(message) > 0L;
        if (!hasDirection) return "Amount found, but debit or credit type is missing";
        return "Transaction text could not be converted";
    }

    private static ParsedTransaction parseInternal(String sender, String body,
                                                    LocalDate receivedDate,
                                                    long eventTimestampMillis,
                                                    boolean trustedNotificationSource) {
        if ((!trustedNotificationSource && !isBankLikeSender(sender))
                || body == null || body.trim().isEmpty() || receivedDate == null) return null;

        String normalized = body.replace('\u00a0', ' ')
                .replaceAll("\\s+", " ")
                .trim();

        long signedDebitAmountPaise = extractSignedDebitAmountPaise(normalized);
        AmountCandidate amountCandidate = signedDebitAmountPaise > 0L
                ? new AmountCandidate(signedDebitAmountPaise, signedAmountContext(normalized), 0)
                : extractTransactionAmount(normalized);
        if (amountCandidate == null || amountCandidate.amountPaise <= 0L) return null;

        // Failure words in a separate help sentence must not suppress a completed
        // transaction. Only status wording in the selected amount clause is relevant.
        if (FAILED.matcher(amountCandidate.context).find()
                || amountCandidate.context.matches("(?i).*\\bnot\\s+(?:debited|credited)\\b.*")) {
            return null;
        }

        String direction = signedDebitAmountPaise > 0L
                ? DEBIT : classifyDirection(amountCandidate.context, amountCandidate.amountIndex);
        if (direction.isEmpty()) return null;

        long balancePaise = extractAvailableBalancePaise(normalized);
        String paymentMode = paymentMode(normalized);
        String extractedMerchant = extractMerchant(normalized, direction);
        String merchant = MerchantCatalog.match(normalized, extractedMerchant);
        if (merchant.isEmpty()) merchant = extractedMerchant;
        String category = MerchantCatalog.categoryFor(normalized, merchant, direction);
        String fingerprint = fingerprint(sender, normalized);
        String referenceId = extractReferenceId(normalized);
        String accountSuffix = extractAccountSuffix(normalized);
        float confidence = signedDebitAmountPaise > 0L ? 0.78f
                : merchant.isEmpty() ? 0.72f : 0.92f;

        return new ParsedTransaction(amountCandidate.amountPaise, balancePaise,
                transactionDate(normalized, receivedDate), direction, merchant,
                category, paymentMode, confidence, fingerprint,
                referenceId, accountSuffix, eventTimestampMillis);
    }

    /**
     * Chooses the money movement amount, not the first currency value in the SMS.
     * Explicit balance fields are excluded before transaction-context scoring.
     */
    private static long extractSignedDebitAmountPaise(String body) {
        Matcher matcher = SIGNED_DEBIT_AMOUNT.matcher(body);
        if (!matcher.find()) return 0L;
        try {
            return toPaise(matcher.group(1));
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    private static final class AmountCandidate {
        final long amountPaise;
        final String context;
        final int amountIndex;

        AmountCandidate(long amountPaise, String context, int amountIndex) {
            this.amountPaise = amountPaise;
            this.context = context == null ? "" : context;
            this.amountIndex = Math.max(0, amountIndex);
        }
    }

    private static AmountCandidate extractTransactionAmount(String body) {
        Matcher amountMatcher = AMOUNT.matcher(body);
        AmountCandidate best = null;
        int bestScore = Integer.MIN_VALUE;

        while (amountMatcher.find()) {
            if (insideBalanceField(body, amountMatcher.start(), amountMatcher.end())) continue;

            String context = sentenceContext(body, amountMatcher.start(), amountMatcher.end());
            boolean hasTransactionContext = TRANSACTION_CONTEXT.matcher(context).find();
            if (!hasTransactionContext && BALANCE.matcher(context).find()) continue;

            int amountIndex = Math.max(0, context.indexOf(amountMatcher.group()));
            int debitDistance = nearestSignalDistance(context, amountIndex, HARD_DEBIT_AMOUNT_ACTION);
            int creditDistance = nearestSignalDistance(context, amountIndex, CREDIT_AMOUNT_ACTION);
            int score = hasTransactionContext ? 20 : 0;
            if (debitDistance != Integer.MAX_VALUE) score += Math.max(1, 40 - Math.min(39, debitDistance));
            if (creditDistance != Integer.MAX_VALUE) score += Math.max(1, 40 - Math.min(39, creditDistance));

            if (score > bestScore) {
                try {
                    best = new AmountCandidate(toPaise(amountMatcher.group(1)), context, amountIndex);
                    bestScore = score;
                } catch (RuntimeException ignored) {
                    // Ignore malformed/overflowing currency values and keep searching.
                }
            }
        }

        if (best != null) return best;

        Matcher bare = BARE_TRANSACTION_AMOUNT.matcher(body);
        if (bare.find()) {
            try {
                String context = sentenceContext(body, bare.start(), bare.end());
                return new AmountCandidate(toPaise(bare.group(1)), context,
                        Math.max(0, context.indexOf(bare.group())));
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        return null;
    }

    private static long extractTransactionAmountPaise(String body) {
        AmountCandidate candidate = extractTransactionAmount(body);
        return candidate == null ? 0L : candidate.amountPaise;
    }

    private static String signedAmountContext(String body) {
        Matcher matcher = SIGNED_DEBIT_AMOUNT.matcher(body);
        return matcher.find() ? sentenceContext(body, matcher.start(), matcher.end()) : body;
    }

    private static String classifyDirection(String context, int amountIndex) {
        int creditDistance = nearestSignalDistance(context, amountIndex, CREDIT_TERMS);
        int debitDistance = nearestSignalDistance(context, amountIndex, HARD_DEBIT_AMOUNT_ACTION);

        // "Refund of Rs X credited to your account" must stay CREDIT even if
        // the same sentence also mentions the original purchase/transfer.
        // Conversely, "debited ... and credited to VPA" stays DEBIT because
        // recipient-side VPA wording is not an account-credit signal.
        if (creditDistance != Integer.MAX_VALUE
                && (debitDistance == Integer.MAX_VALUE || creditDistance <= debitDistance)) {
            return CREDIT;
        }
        if (debitDistance != Integer.MAX_VALUE) return DEBIT;

        // A completed "paid/sent/purchased to merchant" clause is outgoing;
        // a bare "payment successful" is intentionally treated as ambiguous.
        if (RAIL_SUCCESS.matcher(context).find()
                && DEBIT_TERMS.matcher(context).find()) {
            return DEBIT;
        }
        return "";
    }

    private static int nearestSignalDistance(String context, int amountIndex, Pattern signals) {
        if (context == null || context.isEmpty()) return Integer.MAX_VALUE;
        Matcher matcher = signals.matcher(context);
        int nearest = Integer.MAX_VALUE;
        int target = Math.max(0, Math.min(amountIndex, context.length()));
        while (matcher.find()) {
            nearest = Math.min(nearest, Math.abs(matcher.start() - target));
        }
        return nearest;
    }

    private static String extractReferenceId(String body) {
        Matcher matcher = REFERENCE_ID.matcher(body);
        return matcher.find() ? matcher.group(1).toUpperCase(Locale.ENGLISH) : "";
    }

    private static String extractAccountSuffix(String body) {
        Matcher matcher = ACCOUNT_SUFFIX.matcher(body);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static boolean insideBalanceField(String body, int start, int end) {
        Matcher balance = BALANCE.matcher(body);
        while (balance.find()) {
            if (start >= balance.start() && end <= balance.end()) return true;
        }
        return false;
    }

    private static String sentenceContext(String body, int start, int end) {
        int left = 0;
        for (int i = start - 1; i >= 0; i--) {
            char c = body.charAt(i);
            if (c == '.' || c == ';' || c == '|' || c == '\n' || c == '\r') {
                left = i + 1;
                break;
            }
        }

        int right = body.length();
        for (int i = end; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '.' || c == ';' || c == '|' || c == '\n' || c == '\r') {
                right = i;
                break;
            }
        }
        return body.substring(left, right);
    }

    private static long extractAvailableBalancePaise(String body) {
        Matcher matcher = BALANCE.matcher(body);
        if (!matcher.find()) return -1L;
        try {
            return toPaise(matcher.group(1));
        } catch (RuntimeException ignored) {
            return -1L;
        }
    }

    private static boolean isBankLikeSender(String sender) {
        if (sender == null) return false;
        String value = sender.trim().toUpperCase(Locale.ENGLISH);
        if (value.length() < 4 || value.length() > 18 || value.contains(" ")) return false;
        // Indian sender IDs may include a final telecom/category suffix,
        // for example AX-ICICIT-S. This is parser-fixture validation only;
        // the Android notification path uses exact package names instead.
        if (value.matches("[A-Z]{2,3}-[A-Z0-9]{4,12}(?:-[A-Z0-9])?")) return true;
        return value.matches("(?:HDFC|HDFCBK|SBI|SBIINB|SBIUPI|ICICI|ICICIB|AXIS|AXISBK|"
                + "KOTAK|KOTAKB|YESBNK|YESBANK|PNBSMS|BOIIND|BARODA|CANBNK|INDUSB|"
                + "IDFCFB|PAYTM|PHONEPE|BANKEX)[A-Z0-9]{0,6}");
    }

    private static LocalDate transactionDate(String body, LocalDate fallback) {
        Matcher matcher = EXPLICIT_DATE.matcher(body);
        if (!matcher.find()) return fallback;
        try {
            int day = Integer.parseInt(matcher.group(1));
            String monthText = matcher.group(2);
            int month = monthText.matches("\\d{1,2}")
                    ? Integer.parseInt(monthText)
                    : java.time.Month.from(
                            java.time.format.DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
                                    .parse(monthText)
                    ).getValue();
            int year = Integer.parseInt(matcher.group(3));
            if (year < 100) year += 2000;
            return LocalDate.of(year, month, day);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static long toPaise(String value) {
        return new BigDecimal(value.replace(",", ""))
                .movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String paymentMode(String body) {
        if (hasToken(body, "upi")) return "UPI";
        if (hasToken(body, "atm")) return "ATM";
        if (hasToken(body, "pos") || hasToken(body, "card")) return "Card";
        if (hasToken(body, "neft")) return "NEFT";
        if (hasToken(body, "imps")) return "IMPS";
        if (hasToken(body, "rtgs")) return "RTGS";
        if (hasToken(body, "nach") || hasToken(body, "ach")) return "Bank Transfer";
        return "Other";
    }

    private static boolean hasToken(String text, String token) {
        return Pattern.compile("(?i)\\b" + Pattern.quote(token) + "\\b")
                .matcher(text == null ? "" : text).find();
    }

    private static String extractMerchant(String body, String direction) {
        if (DEBIT.equals(direction) && DEBIT_TERMS.matcher(body).find()) {
            Matcher payee = DEBIT_PAYEE_CREDITED.matcher(body);
            if (payee.find()) return cleanCounterparty(payee.group(1));
        }
        Pattern sourcePattern = CREDIT.equals(direction) ? CREDIT_COUNTERPARTY : DEBIT_MERCHANT;
        Matcher matcher = sourcePattern.matcher(body);
        if (!matcher.find()) return "";
        String value = matcher.group(1)
                .replaceAll("(?i)\\b(?:a/c|ac|account|vpa|upi id|reference|ref no|rrn|utr)\\b.*$", "")
                .replaceAll("[.\\s]+$", "").trim();
        value = value.replaceAll("(?i)^(?:your|my|the)\\s+", "").trim();
        if (value.length() > 40
                || value.matches("(?i)your account|the account|account|bank account|"
                + "account|a/c|upi|payment|transaction|successful|successfully")
                || value.matches("(?i)(?:rs\\.?|inr|₹).*")) return "";
        if (value.contains("@")) value = value.substring(0, value.indexOf('@'));
        return cleanCounterparty(value);
    }

    private static String cleanCounterparty(String raw) {
        if (raw == null) return "";
        String value = raw.replaceAll("(?i)\\b(?:a/c|ac|account|vpa|upi id|reference|ref no|rrn|utr)\\b.*$", "")
                .replaceAll("[.\\s]+$", "").trim();
        value = value.replaceAll("(?i)^(?:your|my|the)\\s+", "").trim();
        if (value.length() > 40
                || value.matches("(?i)your account|the account|account|bank account|a/c|upi|payment|transaction|successful|successfully")
                || value.matches("(?i)(?:rs\\.?|inr|₹).*")) return "";
        if (value.contains("@")) value = value.substring(0, value.indexOf('@'));
        return value.replaceAll("[^A-Za-z0-9&' ._-]", "").trim();
    }

    private static String fingerprint(String sender, String normalizedBody) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = (sender == null ? "" : sender.trim().toUpperCase(Locale.ENGLISH))
                    + "|" + normalizedBody.toLowerCase(Locale.ENGLISH);
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return out.toString();
        } catch (Exception impossible) {
            return "";
        }
    }

    /** Small, local, human-maintained seed catalog; corrections extend it per user. */
    private static final class MerchantCatalog {
        private static final String[][] MERCHANTS = {
                {"Swiggy", "Food & Drinks", "swiggy"},
                {"Zomato", "Food & Drinks", "zomato"},
                {"Blinkit", "Groceries", "blinkit"},
                {"Zepto", "Groceries", "zepto"},
                {"BigBasket", "Groceries", "bigbasket, big basket"},
                {"DMart", "Groceries", "dmart, d mart, avenue supermarts"},
                {"JioMart", "Groceries", "jiomart, jio mart"},
                {"Reliance Smart", "Groceries", "reliance smart, smart bazaar"},
                {"Amazon", "Shopping", "amazon, amzn"},
                {"Flipkart", "Shopping", "flipkart, flip kart"},
                {"Myntra", "Shopping", "myntra"},
                {"Ajio", "Shopping", "ajio"},
                {"Meesho", "Shopping", "meesho"},
                {"Uber", "Travel", "uber"},
                {"Ola", "Travel", "ola cabs, ola"},
                {"Rapido", "Travel", "rapido"},
                {"IRCTC", "Travel", "irctc, indian railways"},
                {"redBus", "Travel", "redbus, red bus"},
                {"MakeMyTrip", "Travel", "makemytrip, make my trip, mmt"},
                {"IndianOil", "Travel", "indianoil, indian oil, iocl"},
                {"Bharat Petroleum", "Travel", "bharat petroleum, bpcl"},
                {"Hindustan Petroleum", "Travel", "hindustan petroleum, hpcl"},
                {"Shell", "Travel", "shell petrol, shell"},
                {"Netflix", "Subscriptions", "netflix"},
                {"Spotify", "Subscriptions", "spotify"},
                {"YouTube Premium", "Subscriptions", "youtube premium, youtube"},
                {"Prime Video", "Subscriptions", "prime video, amazon prime"},
                {"Jio", "Bills & Recharge", "jio recharge, reliance jio"},
                {"Airtel", "Bills & Recharge", "airtel recharge, bharti airtel"},
                {"Vi", "Bills & Recharge", "vodafone idea, vi recharge"},
                {"BSNL", "Bills & Recharge", "bsnl"},
                {"Google Play", "Entertainment", "google play, play store"},
                {"BookMyShow", "Fun & Social", "bookmyshow, book my show"},
                {"PVR INOX", "Fun & Social", "pvr, inox"},
                {"Apollo Pharmacy", "Health", "apollo pharmacy, apollo 24|7"},
                {"PharmEasy", "Health", "pharmeasy, pharm easy"},
                {"Tata 1mg", "Health", "1mg, tata 1mg"},
                {"Decathlon", "Shopping", "decathlon"},
                {"IKEA", "Shopping", "ikea"},
                {"Croma", "Shopping", "croma"},
                {"Reliance Digital", "Shopping", "reliance digital"},
                {"Maharashtra State Electricity", "Home & Bills", "mahadiscom, mseb, mahavitaran"},
                {"Tata Power", "Home & Bills", "tata power"},
                {"Mahanagar Gas", "Home & Bills", "mahanagar gas, mgl"},
                {"Tata Play", "Home & Bills", "tata play, tata sky"},
                {"College Fees", "College", "college fee, tuition fee, examination fee, exam fee"},
                {"Canteen", "Food & Drinks", "canteen, cafeteria, mess"},
                {"Cafe", "Food & Drinks", "cafe, coffee shop, tea stall"},
                {"Grocery Store", "Groceries", "grocery, supermarket, kirana"},
                {"Rent", "Rent & Accommodation", "rent, hostel fee, accommodation"}
        };

        static String match(String body) {
            return match(body, "");
        }

        static String match(String body, String extractedMerchant) {
            String normalized = normalize(body);
            String extracted = normalize(extractedMerchant);
            String bestName = "";
            int bestLength = -1;
            boolean ambiguousExact = false;

            // Prefer the most specific exact alias. This prevents "Amazon Prime"
            // from being classified as generic Amazon shopping.
            for (String[] merchant : MERCHANTS) {
                for (String alias : merchant[2].split(",")) {
                    String candidate = normalize(alias);
                    if (candidate.isEmpty() || !containsPhrase(normalized, candidate)) continue;
                    if (candidate.length() > bestLength) {
                        bestName = merchant[0];
                        bestLength = candidate.length();
                        ambiguousExact = false;
                    } else if (candidate.length() == bestLength
                            && !bestName.equals(merchant[0])) {
                        ambiguousExact = true;
                    }
                }
            }
            if (bestLength >= 0) return ambiguousExact ? "" : bestName;

            // Fuzzy correction is intentionally constrained to the extracted
            // payee, never arbitrary bank IDs, balance text or notification boilerplate.
            if (extracted.isEmpty()) return "";
            int bestDistance = Integer.MAX_VALUE;
            String fuzzyName = "";
            boolean ambiguousFuzzy = false;
            for (String[] merchant : MERCHANTS) {
                for (String alias : merchant[2].split(",")) {
                    String candidate = normalize(alias);
                    if (candidate.isEmpty() || candidate.contains(" ") || candidate.length() < 6) {
                        continue;
                    }
                    for (String word : extracted.split(" ")) {
                        if (Math.abs(word.length() - candidate.length()) > 1) continue;
                        if (!editDistanceAtMostOne(word, candidate)) continue;
                        int distance = word.equals(candidate) ? 0 : 1;
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            fuzzyName = merchant[0];
                            ambiguousFuzzy = false;
                        } else if (distance == bestDistance
                                && !fuzzyName.equals(merchant[0])) {
                            ambiguousFuzzy = true;
                        }
                    }
                }
            }
            return bestDistance == Integer.MAX_VALUE || ambiguousFuzzy ? "" : fuzzyName;
        }

        static String categoryFor(String body, String merchant, String direction) {
            if (direction.equals(CREDIT)) return "Income & Refunds";
            String normalized = normalize(body + " " + merchant);
            String known = match(body, merchant);
            if (!known.isEmpty()) {
                for (String[] item : MERCHANTS) {
                    if (item[0].equals(known)) return item[1];
                }
            }
            if (containsAny(normalized, "tea", "coffee", "snack", "chai", "bakery")) {
                return "Tea & Coffee";
            }
            if (containsAny(normalized, "petrol", "fuel", "diesel")) {
                return "Transport & Fuel";
            }
            if (containsAny(normalized, "metro", "bus", "taxi", "railway", "travel")) {
                return "Travel";
            }
            if (containsAny(normalized, "rent", "hostel", "electricity", "water bill", "gas bill")) {
                return "Home & Bills";
            }
            if (containsAny(normalized, "grocery", "vegetable", "supermarket", "kirana")) {
                return "Groceries";
            }
            if (containsAny(normalized, "college", "tuition", "university", "exam fee", "stationery")) {
                return "College";
            }
            if (containsAny(normalized, "recharge", "mobile bill", "broadband", "internet bill")) {
                return "Bills & Recharge";
            }
            if (containsAny(normalized, "subscription", "monthly plan", "membership")) {
                return "Subscriptions";
            }
            if (containsAny(normalized, "atm", "cash withdrawal", "self transfer",
                    "transfer to", "transferred to", "sent to", "p2p", "person to person",
                    "upi transfer", "imps transfer", "neft transfer", "rtgs transfer")) {
                return "Transfers & ATM";
            }
            if (containsAny(normalized, "restaurant", "food", "dining", "swiggy", "zomato")) {
                return "Food & Drinks";
            }
            return "Other";
        }

        private static boolean containsPhrase(String text, String phrase) {
            return (" " + text + " ").contains(" " + phrase + " ");
        }

        private static boolean containsAny(String text, String... terms) {
            for (String term : terms) if (containsPhrase(text, normalize(term))) return true;
            return false;
        }

        private static String normalize(String value) {
            return value.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", " ")
                    .trim().replaceAll("\\s+", " ");
        }

        private static boolean fuzzyWordPresent(String normalizedText, String candidate) {
            for (String word : normalizedText.split(" ")) {
                if (Math.abs(word.length() - candidate.length()) > 1) continue;
                if (editDistanceAtMostOne(word, candidate)) return true;
            }
            return false;
        }

        private static boolean editDistanceAtMostOne(String a, String b) {
            if (a.equals(b)) return true;
            if (Math.abs(a.length() - b.length()) > 1) return false;
            int i = 0, j = 0, edits = 0;
            while (i < a.length() && j < b.length()) {
                if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
                if (++edits > 1) return false;
                if (a.length() > b.length()) i++;
                else if (b.length() > a.length()) j++;
                else { i++; j++; }
            }
            return edits + (i < a.length() || j < b.length() ? 1 : 0) <= 1;
        }
    }
}
