package com.nealaringale.nextbell;

import android.content.Context;

import java.time.LocalDate;
import java.util.List;

/**
 * Single timetable source for the application. An approved user import overrides the
 * bundled college timetable; existing NMIET/DYP profiles keep their built-in schedule
 * until they explicitly import another timetable.
 */
public final class TimetableRepository {
    private TimetableRepository() {}

    public static List<TimetableData.ClassItem> forDate(
            Context context,
            String collegeId,
            String division,
            int rollNumber,
            String practicalGroup,
            LocalDate date
    ) {
        if (CustomTimetableStore.hasSchedule(context)) {
            return CustomTimetableStore.forDate(context, date);
        }
        return CollegeScheduleData.forDate(
                collegeId, division, rollNumber, practicalGroup, date);
    }

    public static List<TimetableData.ClassItem> forDate(
            Context context,
            String collegeId,
            String division,
            int rollNumber,
            LocalDate date
    ) {
        return forDate(context, collegeId, division, rollNumber, "", date);
    }

    public static List<TimetableData.ClassItem> forDay(
            Context context,
            String collegeId,
            String division,
            int rollNumber,
            String practicalGroup,
            String day,
            LocalDate anchorDate
    ) {
        if (CustomTimetableStore.hasSchedule(context)) {
            return CustomTimetableStore.forDay(context, day);
        }
        return CollegeScheduleData.forDay(
                collegeId, division, rollNumber, practicalGroup, day, anchorDate);
    }
}
