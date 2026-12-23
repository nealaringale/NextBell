package com.nealaringale.nextbell;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.Test;

public class CampusAttendanceStoreTest {
    private TimetableData.ClassItem classItem(String id, String audience, String batch) {
        return new TimetableData.ClassItem(id, "10:00", "11:00", "Engineering Physics",
                "PHY", "Faculty Member", "Room 202", batch, audience,
                TimetableData.Kind.CLASS);
    }

    @Test
    public void lectureSessionIdIsStableAcrossStudentsInTheSameLecture() {
        LocalDate date = LocalDate.of(2026, 12, 23);
        CampusAttendanceStore.Session first = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", date,
                classItem("wed-phy", "COMMON", ""));
        CampusAttendanceStore.Session second = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 29, "B2", date,
                classItem("wed-phy", "COMMON", ""));
        assertNotNull(first);
        assertEquals(first.id, second.id);
    }

    @Test
    public void commonLectureSessionIdIsSharedAcrossPracticalBatches() {
        LocalDate date = LocalDate.of(2026, 12, 23);
        CampusAttendanceStore.Session first = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 10, "B1", date,
                classItem("wed-phy", "COMMON", ""));
        CampusAttendanceStore.Session second = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", date,
                classItem("wed-phy", "COMMON", ""));
        assertEquals(first.id, second.id);
    }

    @Test
    public void batchSpecificLecturesHaveDifferentSessionIds() {
        LocalDate date = LocalDate.of(2026, 12, 23);
        CampusAttendanceStore.Session first = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 10, "B1", date,
                classItem("parallel-practical", "B1", "B1"));
        CampusAttendanceStore.Session second = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", date,
                classItem("parallel-practical", "B2", "B2"));
        assertNotEquals(first.id, second.id);
    }

    @Test
    public void sessionChangesForAnotherDate() {
        CampusAttendanceStore.Session first = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", LocalDate.of(2026, 12, 23),
                classItem("wed-phy", "COMMON", ""));
        CampusAttendanceStore.Session second = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", LocalDate.of(2026, 12, 24),
                classItem("wed-phy", "COMMON", ""));
        assertNotEquals(first.id, second.id);
    }

    @Test
    public void presentWindowIsLimitedToFinalTenMinutesOnTheSessionDate() {
        LocalDate date = LocalDate.of(2026, 12, 24);
        CampusAttendanceStore.Session session = CampusAttendanceStore.Session.from(
                CollegeCatalog.NMIET, "B", 34, "B2", date,
                classItem("wed-phy", "COMMON", ""));
        assertFalse(CampusAttendanceStore.isPresentWindowOpen(session,
                LocalDateTime.of(date, java.time.LocalTime.of(10, 49))));
        assertTrue(CampusAttendanceStore.isPresentWindowOpen(session,
                LocalDateTime.of(date, java.time.LocalTime.of(10, 50))));
        assertTrue(CampusAttendanceStore.isPresentWindowOpen(session,
                LocalDateTime.of(date, java.time.LocalTime.of(10, 59, 59))));
        assertFalse(CampusAttendanceStore.isPresentWindowOpen(session,
                LocalDateTime.of(date, java.time.LocalTime.of(11, 0))));
        assertFalse(CampusAttendanceStore.isPresentWindowOpen(session,
                LocalDateTime.of(date.plusDays(1), java.time.LocalTime.of(10, 55))));
    }

    @Test
    public void feedbackAverageIsRoundedForStudentHistory() {
        assertEquals(4, CampusAttendanceStore.feedbackAverage(new int[]{5, 4, 4, 3, 4}));
        assertEquals(0, CampusAttendanceStore.feedbackAverage(new int[0]));
    }
}
