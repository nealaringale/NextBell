package com.nealaringale.nextbell.ai;

import android.content.SharedPreferences;

import com.nealaringale.nextbell.CollegeCatalog;
import com.nealaringale.nextbell.CollegeScheduleData;
import com.nealaringale.nextbell.StudentPlannerStore;
import com.nealaringale.nextbell.TimetableData;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Authorized, privacy-preserving student data adapter.
 * Exposes ONLY timetable, non-PII academic profile, and study planner data—never SMS,
 * call logs, phone numbers, or expense records.
 */
public interface StudentContextProvider {

    final class ProfileSnapshot {
        public final String firstName;
        public final String collegeId;
        public final String collegeName;
        public final String division;
        public final int rollNumber;
        public final String practicalGroup;
        public final String academicLabel;

        public ProfileSnapshot(String firstName, String collegeId, String collegeName,
                               String division, int rollNumber, String practicalGroup,
                               String academicLabel) {
            this.firstName = firstName == null ? "" : firstName.trim();
            this.collegeId = collegeId == null ? CollegeCatalog.NMIET : collegeId;
            this.collegeName = collegeName == null ? "" : collegeName;
            this.division = division == null ? "" : division;
            this.rollNumber = rollNumber;
            this.practicalGroup = practicalGroup == null ? "" : practicalGroup;
            this.academicLabel = academicLabel == null ? "" : academicLabel;
        }
    }

    ProfileSnapshot getProfile();
    List<TimetableData.ClassItem> getScheduleForDate(LocalDate date);
    List<StudentPlannerStore.Item> getPlannerItems();
    LocalDate today();
    LocalTime now();
    ZoneId zone();

    default String buildRuntimeContextBlock() {
        ProfileSnapshot p = getProfile();
        LocalDate d = today();
        LocalTime t = now();
        String timeStr = t.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH));
        return "ACTIVE CONTEXT (device local time, authoritative):\n"
                + "- Local date: " + d + " (" + CollegeScheduleData.dayName(d) + ")\n"
                + "- Local time: " + timeStr + " (" + zone().getId() + ")\n"
                + "- College: " + CollegeCatalog.shortName(p.collegeId)
                + " | Division: " + p.division
                + (p.practicalGroup.isEmpty() ? "" : " | Group/Batch: " + p.practicalGroup);
    }

    /** Production SharedPreferences-backed provider. */
    final class SharedPrefsProvider implements StudentContextProvider {
        private final SharedPreferences prefs;
        private final ZoneId zoneId;

        public SharedPrefsProvider(SharedPreferences prefs) {
            this(prefs, ZoneId.systemDefault());
        }

        public SharedPrefsProvider(SharedPreferences prefs, ZoneId zoneId) {
            this.prefs = prefs;
            this.zoneId = zoneId == null ? ZoneId.systemDefault() : zoneId;
        }

        @Override public ProfileSnapshot getProfile() {
            if (prefs == null) {
                return new ProfileSnapshot("", CollegeCatalog.NMIET,
                        CollegeCatalog.name(CollegeCatalog.NMIET), "B", 1, "",
                        CollegeCatalog.academicLabel(CollegeCatalog.NMIET));
            }
            String name = prefs.getString("name", "").trim();
            String firstName = name.isEmpty() ? "" : name.split("\\s+")[0];
            String collegeId = CollegeCatalog.normalize(prefs.getString("college_id", CollegeCatalog.NMIET));
            String division = prefs.getString("division", "B");
            int roll = prefs.getInt("roll_number", 1);
            String group = prefs.getString("practical_group", "");
            if (group.isEmpty() && !CollegeCatalog.DYPIT.equals(collegeId)) {
                group = CollegeScheduleData.batchForRoll(collegeId, division, roll);
            }
            return new ProfileSnapshot(
                    firstName,
                    collegeId,
                    CollegeCatalog.name(collegeId),
                    division,
                    roll,
                    group,
                    CollegeCatalog.academicLabel(collegeId)
            );
        }

        @Override public List<TimetableData.ClassItem> getScheduleForDate(LocalDate date) {
            if (date == null) return Collections.emptyList();
            ProfileSnapshot p = getProfile();
            return CollegeScheduleData.forDate(
                    p.collegeId, p.division, p.rollNumber, p.practicalGroup, date);
        }

        @Override public List<StudentPlannerStore.Item> getPlannerItems() {
            if (prefs == null) return Collections.emptyList();
            return StudentPlannerStore.load(prefs);
        }

        @Override public LocalDate today() { return LocalDate.now(zoneId); }
        @Override public LocalTime now() { return LocalTime.now(zoneId); }
        @Override public ZoneId zone() { return zoneId; }
    }
}
