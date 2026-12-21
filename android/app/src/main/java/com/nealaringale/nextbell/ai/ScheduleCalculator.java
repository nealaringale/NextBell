package com.nealaringale.nextbell.ai;

import com.nealaringale.nextbell.TimetableData;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic date/time calculations over authoritative TimetableData.ClassItem lists.
 * Never delegates schedule math to an LLM.
 */
public final class ScheduleCalculator {

    public static final class NextClassInfo {
        public final TimetableData.ClassItem item;
        public final boolean ongoing;
        public final int minutesRemaining;
        public final LocalDate date;

        public NextClassInfo(TimetableData.ClassItem item, boolean ongoing,
                             int minutesRemaining, LocalDate date) {
            this.item = item;
            this.ongoing = ongoing;
            this.minutesRemaining = minutesRemaining;
            this.date = date;
        }
    }

    public static final class FreeSlot {
        public final String start;
        public final String end;
        public final int durationMinutes;
        public final String label;

        public FreeSlot(String start, String end, int durationMinutes, String label) {
            this.start = start;
            this.end = end;
            this.durationMinutes = durationMinutes;
            this.label = label;
        }
    }

    private ScheduleCalculator() {}

    public static int toMinutes(String hhmm) {
        if (hhmm == null) return -1;
        String[] parts = hhmm.trim().split(":");
        if (parts.length != 2) return -1;
        try {
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    public static String formatMinutes(int mins) {
        int h = Math.max(0, mins / 60);
        int m = Math.max(0, mins % 60);
        return String.format(Locale.ENGLISH, "%02d:%02d", h, m);
    }

    /**
     * Finds either the currently ongoing academic session or the next upcoming academic session
     * on the given date relative to `now`.
     */
    public static NextClassInfo findNextOrOngoing(
            List<TimetableData.ClassItem> dayEntries, LocalDate date, LocalTime now) {
        if (dayEntries == null || dayEntries.isEmpty() || now == null) return null;
        int nowMin = now.getHour() * 60 + now.getMinute();

        for (TimetableData.ClassItem item : dayEntries) {
            if (item == null || !item.isAcademic()) continue;
            int start = toMinutes(item.start);
            int end = toMinutes(item.end);
            if (start < 0 || end <= start) continue;

            if (nowMin >= start && nowMin < end) {
                return new NextClassInfo(item, true, end - nowMin, date);
            }
            if (nowMin < start) {
                return new NextClassInfo(item, false, start - nowMin, date);
            }
        }
        return null;
    }

    /**
     * Returns all free windows (>= 15 minutes) between the first and last class of the day,
     * including explicit break/lunch entries and unscheduled gaps.
     */
    public static List<FreeSlot> findFreeSlots(List<TimetableData.ClassItem> dayEntries) {
        if (dayEntries == null || dayEntries.isEmpty()) return Collections.emptyList();

        List<TimetableData.ClassItem> academic = new ArrayList<>();
        List<FreeSlot> slots = new ArrayList<>();

        for (TimetableData.ClassItem item : dayEntries) {
            if (item == null) continue;
            int s = toMinutes(item.start);
            int e = toMinutes(item.end);
            if (s < 0 || e <= s) continue;
            if (item.isBreak()) {
                int dur = e - s;
                if (dur >= 15) {
                    slots.add(new FreeSlot(item.start, item.end, dur, item.subject));
                }
            } else if (item.isAcademic()) {
                academic.add(item);
            }
        }

        academic.sort((a, b) -> Integer.compare(toMinutes(a.start), toMinutes(b.start)));
        for (int i = 0; i < academic.size() - 1; i++) {
            int endCurrent = toMinutes(academic.get(i).end);
            int startNext = toMinutes(academic.get(i + 1).start);
            int gap = startNext - endCurrent;
            if (gap >= 15) {
                String startStr = formatMinutes(endCurrent);
                String endStr = formatMinutes(startNext);
                boolean alreadyCovered = false;
                for (FreeSlot existing : slots) {
                    if (existing.start.equals(startStr) && existing.end.equals(endStr)) {
                        alreadyCovered = true;
                        break;
                    }
                }
                if (!alreadyCovered) {
                    slots.add(new FreeSlot(startStr, endStr, gap, "Open gap between classes"));
                }
            }
        }

        slots.sort((a, b) -> Integer.compare(toMinutes(a.start), toMinutes(b.start)));
        return Collections.unmodifiableList(slots);
    }

    public static List<TimetableData.ClassItem> upcomingOnly(
            List<TimetableData.ClassItem> dayEntries, LocalTime now) {
        if (dayEntries == null || dayEntries.isEmpty() || now == null) {
            return Collections.emptyList();
        }
        int nowMin = now.getHour() * 60 + now.getMinute();
        List<TimetableData.ClassItem> out = new ArrayList<>();
        for (TimetableData.ClassItem item : dayEntries) {
            if (item == null || !item.isAcademic()) continue;
            int end = toMinutes(item.end);
            if (end > nowMin) out.add(item);
        }
        return Collections.unmodifiableList(out);
    }
}
