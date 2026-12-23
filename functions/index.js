const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { onDocumentWritten, onDocumentCreated } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");

initializeApp();
const db = getFirestore();
const MIN_FEEDBACK_RESPONSES = 5;
const CHUNK_SIZE = 400;

function text(value) {
  return typeof value === "string" ? value.trim() : "";
}

function institutionRef(institutionId) {
  return db.collection("institutions").doc(institutionId);
}

function assignedSessionRef(institutionId, sessionId) {
  return institutionRef(institutionId).collection("sessions").doc(sessionId);
}

async function commitInChunks(operations) {
  for (let index = 0; index < operations.length; index += CHUNK_SIZE) {
    const batch = db.batch();
    for (const operation of operations.slice(index, index + CHUNK_SIZE)) {
      operation(batch);
    }
    await batch.commit();
  }
}

/**
 * HOD/management publish a session with teacherUid and the official class scope.
 * This trusted trigger creates a read-only roster and attaches the teacher
 * mapping to student self-report documents. Clients cannot assign teachers.
 */
exports.syncFacultySession = onDocumentWritten(
  "institutions/{institutionId}/sessions/{sessionId}",
  async (event) => {
    const after = event.data && event.data.after;
    if (!after || !after.exists) return;

    const session = after.data();
    const teacherUid = text(session.teacherUid);
    const departmentId = text(session.departmentId);
    const divisionId = text(session.divisionId);
    if (!teacherUid || !departmentId || !divisionId) {
      logger.info("Session is not ready for faculty roster sync.", {
        sessionId: event.params.sessionId
      });
      return;
    }

    const { institutionId, sessionId } = event.params;
    const institution = institutionRef(institutionId);
    let members = institution.collection("members")
      .where("role", "==", "student")
      .where("departmentId", "==", departmentId)
      .where("divisionId", "==", divisionId);

    const batchId = text(session.batchId);
    if (batchId) members = members.where("batchId", "==", batchId);

    const studentSnapshot = await members.get();
    const rosterRef = assignedSessionRef(institutionId, sessionId).collection("roster");
    const currentRoster = await rosterRef.get();
    const allowedUids = new Set(studentSnapshot.docs.map((doc) => doc.id));
    const rosterOperations = [];

    for (const student of studentSnapshot.docs) {
      const profile = student.data();
      const name = text(profile.studentName) || text(profile.displayName)
        || text(profile.name) || "Student";
      rosterOperations.push((batch) => batch.set(rosterRef.doc(student.id), {
        studentUid: student.id,
        studentName: name,
        rollNumber: Number(profile.rollNumber || 0),
        departmentId,
        divisionId,
        batchId: text(profile.batchId),
        sessionId,
        institutionId,
        updatedAt: FieldValue.serverTimestamp()
      }, { merge: true }));
    }

    for (const oldStudent of currentRoster.docs) {
      if (!allowedUids.has(oldStudent.id)) {
        rosterOperations.push((batch) => batch.delete(oldStudent.ref));
      }
    }
    await commitInChunks(rosterOperations);

    // Student app writes teacherUid="" by design. Only this trusted function
    // enriches those records after a staff-owned session is published.
    const attendance = await institution.collection("attendance")
      .where("sessionId", "==", sessionId).get();
    const attendanceOperations = attendance.docs
      .filter((doc) => text(doc.get("teacherUid")) !== teacherUid)
      .map((doc) => (batch) => batch.update(doc.ref, {
        teacherUid,
        teacherName: text(session.teacherName),
        facultyMappedAt: FieldValue.serverTimestamp()
      }));
    await commitInChunks(attendanceOperations);

    await rebuildFeedbackSummary(institutionId, sessionId, session);
  }
);

/** Maps newly arriving student attendance to an already-published faculty session. */
exports.attachFacultyToNewAttendance = onDocumentCreated(
  "institutions/{institutionId}/attendance/{attendanceId}",
  async (event) => {
    const record = event.data && event.data.data();
    if (!record || !text(record.sessionId)) return;
    const sessionSnapshot = await assignedSessionRef(
      event.params.institutionId, record.sessionId
    ).get();
    if (!sessionSnapshot.exists) return;
    const session = sessionSnapshot.data();
    const teacherUid = text(session.teacherUid);
    if (!teacherUid) return;
    await event.data.ref.update({
      teacherUid,
      teacherName: text(session.teacherName),
      facultyMappedAt: FieldValue.serverTimestamp()
    });
  }
);

/**
 * Student memberships can be approved after the timetable has already been
 * published. Keep every matching official session roster in sync on create,
 * update (including division/batch changes) and revoke.
 */
exports.syncStudentMembershipToRosters = onDocumentWritten(
  "institutions/{institutionId}/members/{studentUid}",
  async (event) => {
    const after = event.data && event.data.after;
    const before = event.data && event.data.before;
    const beforeProfile = before && before.exists ? before.data() : null;
    const afterProfile = after && after.exists ? after.data() : null;
    const { institutionId, studentUid } = event.params;
    const institution = institutionRef(institutionId);
    const rosterChanges = new Map();

    // Remove old placement first. If the student remains in the same class,
    // the new placement below overwrites that pending delete with an upsert.
    if (beforeProfile && text(beforeProfile.role) === "student") {
      const oldDepartment = text(beforeProfile.departmentId);
      const oldDivision = text(beforeProfile.divisionId);
      const oldBatch = text(beforeProfile.batchId);
      if (oldDepartment && oldDivision) {
        const oldSessions = await institution.collection("sessions")
          .where("departmentId", "==", oldDepartment)
          .where("divisionId", "==", oldDivision).get();
        for (const sessionDoc of oldSessions.docs) {
          const assignedBatch = text(sessionDoc.get("batchId"));
          if (!assignedBatch || assignedBatch === oldBatch) {
            const rosterRef = sessionDoc.ref.collection("roster").doc(studentUid);
            rosterChanges.set(rosterRef.path, (batch) => batch.delete(rosterRef));
          }
        }
      }
    }

    // Add the current student placement to every matching common or batch session.
    if (afterProfile && text(afterProfile.role) === "student") {
      const departmentId = text(afterProfile.departmentId);
      const divisionId = text(afterProfile.divisionId);
      const batchId = text(afterProfile.batchId);
      if (departmentId && divisionId) {
        const newSessions = await institution.collection("sessions")
          .where("departmentId", "==", departmentId)
          .where("divisionId", "==", divisionId).get();
        for (const sessionDoc of newSessions.docs) {
          const session = sessionDoc.data();
          const assignedBatch = text(session.batchId);
          if (assignedBatch && assignedBatch !== batchId) continue;
          const rosterRef = sessionDoc.ref.collection("roster").doc(studentUid);
          rosterChanges.set(rosterRef.path, (batch) => batch.set(rosterRef, {
            studentUid,
            studentName: text(afterProfile.studentName) || text(afterProfile.displayName)
              || text(afterProfile.name) || "Student",
            rollNumber: Number(afterProfile.rollNumber || 0),
            departmentId,
            divisionId,
            batchId,
            sessionId: sessionDoc.id,
            institutionId,
            updatedAt: FieldValue.serverTimestamp()
          }, { merge: true }));
        }
      }
    }

    await commitInChunks(Array.from(rosterChanges.values()));
  }
);

/** Rebuilds the threshold-protected summary when a new anonymous response arrives. */
exports.aggregateLectureFeedback = onDocumentCreated(
  "institutions/{institutionId}/feedbackResponses/{responseId}",
  async (event) => {
    const response = event.data && event.data.data();
    if (!response || !text(response.sessionId)) return;
    const sessionSnapshot = await assignedSessionRef(
      event.params.institutionId, response.sessionId
    ).get();
    if (!sessionSnapshot.exists) {
      logger.info("Feedback stored; waiting for its official session mapping.", {
        sessionId: response.sessionId
      });
      return;
    }
    await rebuildFeedbackSummary(
      event.params.institutionId, response.sessionId, sessionSnapshot.data()
    );
  }
);

async function rebuildFeedbackSummary(institutionId, sessionId, session) {
  const institution = institutionRef(institutionId);
  const summaryRef = institution.collection("feedbackSummaries").doc(sessionId);
  const responses = await institution.collection("feedbackResponses")
    .where("sessionId", "==", sessionId).get();

  if (responses.size < MIN_FEEDBACK_RESPONSES) {
    // Concurrent create triggers can finish out of order. A stale <5-response
    // snapshot must not delete a summary already built from a newer snapshot.
    await db.runTransaction(async (transaction) => {
      const current = await transaction.get(summaryRef);
      const currentCount = current.exists ? Number(current.get("responseCount") || 0) : 0;
      if (currentCount <= responses.size) transaction.delete(summaryRef);
    });
    return;
  }

  const distributions = Array.from({ length: 5 }, () => [0, 0, 0, 0, 0]);
  const totals = [0, 0, 0, 0, 0];
  const validCounts = [0, 0, 0, 0, 0];

  for (const responseDoc of responses.docs) {
    const ratings = responseDoc.get("ratings");
    if (!Array.isArray(ratings) || ratings.length !== 5) continue;
    for (let index = 0; index < 5; index += 1) {
      const rating = ratings[index];
      if (Number.isInteger(rating) && rating >= 1 && rating <= 5) {
        distributions[index][rating - 1] += 1;
        totals[index] += rating;
        validCounts[index] += 1;
      }
    }
  }

  // Q4 is pace fit, not a higher-is-better score. Its distribution is published
  // alongside an index whose optimum is 3 ("just right").
  const averages = totals.map((total, index) =>
    validCounts[index] ? Number((total / validCounts[index]).toFixed(3)) : null);
  // Score each response's distance from ideal pace (3) before averaging.
  const q4Distance = distributions[3].reduce(
    (distance, count, index) => distance + count * Math.abs((index + 1) - 3), 0
  );
  const paceFitIndex = validCounts[3] === 0
    ? null
    : Math.round(100 - (q4Distance / validCounts[3]) * 50);

  const summary = {
    institutionId,
    sessionId,
    teacherUid: text(session.teacherUid),
    teacherName: text(session.teacherName),
    departmentId: text(session.departmentId),
    subject: text(session.subject),
    subjectCode: text(session.subjectCode),
    divisionId: text(session.divisionId),
    batchId: text(session.batchId),
    sessionDate: text(session.sessionDate),
    responseCount: responses.size,
    minimumResponses: MIN_FEEDBACK_RESPONSES,
    q1Average: averages[0],
    q2Average: averages[1],
    q3Average: averages[2],
    q4Average: averages[3],
    q5Average: averages[4],
    q1Distribution: distributions[0],
    q2Distribution: distributions[1],
    q3Distribution: distributions[2],
    q4Distribution: distributions[3],
    q5Distribution: distributions[4],
    paceFitIndex,
    // Do not expose individual comments or student-linked feedback to staff.
    commentsWithheld: true,
    generatedAt: FieldValue.serverTimestamp()
  };

  // Older trigger invocations must not overwrite a newer aggregate.
  await db.runTransaction(async (transaction) => {
    const current = await transaction.get(summaryRef);
    const currentCount = current.exists ? Number(current.get("responseCount") || 0) : 0;
    if (currentCount > responses.size) return;
    transaction.set(summaryRef, summary, { merge: true });
  });
}
