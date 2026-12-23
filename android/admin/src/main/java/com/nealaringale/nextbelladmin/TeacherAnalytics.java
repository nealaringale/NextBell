package com.nealaringale.nextbelladmin;

import java.util.List;

/** Pure calculations used by the teacher's charts and insight cards. */
public final class TeacherAnalytics {
    private TeacherAnalytics() {}

    public static double mean(List<Double> values) {
        if (values == null || values.isEmpty()) return Double.NaN;
        double total = 0d;
        int count = 0;
        for (Double value : values) {
            if (value == null || Double.isNaN(value) || Double.isInfinite(value)) continue;
            total += value;
            count++;
        }
        return count == 0 ? Double.NaN : total / count;
    }

    public static int attendancePercentage(int present, int eligible) {
        if (eligible <= 0) return 0;
        return Math.max(0, Math.min(100, Math.round(present * 100f / eligible)));
    }

    public static int[] distribution(List<Integer> ratings) {
        int[] counts = new int[5];
        if (ratings == null) return counts;
        for (Integer rating : ratings) {
            if (rating != null && rating >= 1 && rating <= 5) counts[rating - 1]++;
        }
        return counts;
    }

    /**
     * Q4 uses 3 = just right, 1 = much too slow, 5 = much too fast.
     * This index measures closeness to 3; the raw distribution must always
     * be displayed beside it to avoid hiding polarized responses.
     */
    public static int paceFitIndex(double averagePaceRating) {
        if (Double.isNaN(averagePaceRating) || Double.isInfinite(averagePaceRating)) return -1;
        double distance = Math.min(2d, Math.abs(averagePaceRating - 3d));
        return Math.max(0, Math.min(100, (int) Math.round(100d - distance * 50d)));
    }

    public static String attendanceRisk(int percentage) {
        if (percentage < 65) return "HIGH";
        if (percentage < 75) return "WATCH";
        return "OK";
    }

    public static String gradeBand(double percentage) {
        if (percentage >= 90) return "Outstanding";
        if (percentage >= 75) return "Strong";
        if (percentage >= 60) return "Developing";
        if (percentage >= 40) return "Needs support";
        return "Critical support";
    }
}
