package com.nealaringale.nextbell;

import java.util.regex.Pattern;

/**
 * Client-side input guard for the optional cloud Study Coach.
 *
 * This is a best-effort privacy filter, not a guarantee that personal information
 * can never be entered. The UI also explains the data transfer before every use.
 */
public final class StudyCoachInputPolicy {
    public static final int MAX_TOPIC_CHARS = 1200;
    public static final int MAX_REQUESTS_PER_DAY = 5;

    private static final Pattern EMAIL = Pattern.compile(
            "(?i)[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}");
    private static final Pattern INDIAN_MOBILE = Pattern.compile(
            "(?<!\\d)(?:\\+?91[\\s-]?)?[6-9]\\d{9}(?!\\d)");
    private static final Pattern LONG_NUMBER = Pattern.compile(
            "(?<!\\d)\\d{8,}(?!\\d)");

    private StudyCoachInputPolicy() {}

    /**
     * @return an explanation when input is invalid, otherwise null.
     */
    public static String validate(String rawTopic) {
        if (rawTopic == null || rawTopic.trim().isEmpty()) {
            return "Enter a subject or topic first.";
        }

        String topic = rawTopic.trim();
        if (topic.length() > MAX_TOPIC_CHARS) {
            return "Keep the topic under " + MAX_TOPIC_CHARS + " characters.";
        }

        if (EMAIL.matcher(topic).find()
                || INDIAN_MOBILE.matcher(topic).find()
                || LONG_NUMBER.matcher(topic).find()) {
            return "This text may contain contact details or a personal identifier. "
                    + "Remove those details and enter only the academic topic.";
        }

        return null;
    }

    public static String buildPrompt(String mode, String topic) {
        String cleanMode = mode == null ? "Explain concept" : mode.trim();
        String cleanTopic = topic == null ? "" : topic.trim();

        String task;
        switch (cleanMode) {
            case "Build a study plan":
                task = "Create a realistic 5-day study plan. Break the topic into "
                        + "small sessions, include active recall and practice, and "
                        + "finish with a short self-check.";
                break;
            case "Practice quiz":
                task = "Create exactly 5 progressive practice questions. Put the "
                        + "answer key after the questions, with a short explanation "
                        + "for each answer.";
                break;
            default:
                task = "Explain the topic from first principles in clear student-friendly "
                        + "language. Include a simple analogy, one worked example, key "
                        + "terms and 3 quick revision questions.";
                break;
        }

        return "You are NextBell's academic study coach. Help a college student learn; "
                + "do not claim to know the student's official syllabus or examination "
                + "scheme unless it is explicitly included in the topic. If information "
                + "is uncertain, say so. Do not invent citations or official rules. "
                + "Keep the response structured, practical and under 500 words. "
                + "This request contains only a user-entered academic topic; do not ask "
                + "for identity, contact, financial or other personal details.\n\n"
                + "Requested mode: " + cleanMode + "\n"
                + "Academic topic: " + cleanTopic + "\n\n"
                + task;
    }
}
