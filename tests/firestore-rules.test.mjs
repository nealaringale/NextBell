import { after, before, beforeEach, describe, it } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  setDoc,
} from "firebase/firestore";

const PROJECT_ID = "nextbell-rules-test";
const INST = "NMIET";
const SESSION_ID = "NMIET_2026-12-24_CS201_B_ALL";

let testEnv;

before(async () => {
  const rules = fs.readFileSync(path.resolve("firestore.rules"), "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: "127.0.0.1",
      port: 8080,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `institutions/${INST}/members/student1`), {
      role: "student",
      departmentId: "CE",
      divisionId: "B",
      batchId: "B2",
      rollNumber: 34,
      studentName: "Neal Aringale",
    });
    await setDoc(doc(db, `institutions/${INST}/members/student2`), {
      role: "student",
      departmentId: "CE",
      divisionId: "A",
      batchId: "A1",
      rollNumber: 12,
      studentName: "Other Student",
    });
    await setDoc(doc(db, `institutions/${INST}/members/teacher1`), {
      role: "teacher",
      departmentId: "CE",
      teacherName: "Prof. Sharma",
      staffId: "STAFF-001",
    });
    await setDoc(doc(db, `institutions/${INST}/members/teacher2`), {
      role: "teacher",
      departmentId: "CE",
      teacherName: "Prof. Verma",
      staffId: "STAFF-002",
    });
    await setDoc(doc(db, `institutions/${INST}/members/hod1`), {
      role: "hod",
      departmentId: "CE",
    });
    await setDoc(doc(db, `institutions/${INST}/sessions/${SESSION_ID}`), {
      institutionId: INST,
      departmentId: "CE",
      teacherUid: "teacher1",
      teacherName: "Prof. Sharma",
      subject: "Data Structures",
      subjectCode: "CS201",
      divisionId: "B",
      batchId: "",
      sessionDate: "2026-12-24",
      startsAt: "09:00",
      endsAt: "10:00",
      room: "204",
      kind: "CLASS",
    });
    await setDoc(
      doc(db, `institutions/${INST}/sessions/${SESSION_ID}/roster/student1`),
      {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        institutionId: INST,
      }
    );
    await setDoc(doc(db, `institutions/${INST}/feedbackSummaries/${SESSION_ID}`), {
      institutionId: INST,
      sessionId: SESSION_ID,
      teacherUid: "teacher1",
      departmentId: "CE",
      responseCount: 6,
      q1Average: 4.5,
    });
    await setDoc(doc(db, `institutions/${INST}/assignments/assign1`), {
      title: "Linked Lists",
      description: "Implement doubly linked list",
      teacherUid: "teacher1",
      departmentId: "CE",
      institutionId: INST,
      sessionId: SESSION_ID,
      divisionId: "B",
      batchId: "",
      dueAtMs: Date.now() + 86400_000,
      maximumMarks: 25,
      status: "PUBLISHED",
    });
  });
});

describe("Legacy /users/{uid}/records/{recordId} preservation", () => {
  it("allows owner to create, read, update, and delete valid records", async () => {
    const db = testEnv.authenticatedContext("student1").firestore();
    const ref = doc(db, "users/student1/records/exp_1");
    await assertSucceeds(
      setDoc(ref, {
        collection: "expenses",
        recordId: "exp_1",
        payloadJson: '{"amount":120}',
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );
    await assertSucceeds(getDoc(ref));
    await assertSucceeds(deleteDoc(ref));
  });

  it("denies cross-user access and invalid collections", async () => {
    const otherDb = testEnv.authenticatedContext("student2").firestore();
    await assertFails(
      setDoc(doc(otherDb, "users/student1/records/exp_1"), {
        collection: "expenses",
        recordId: "exp_1",
        payloadJson: "{}",
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );
    const ownDb = testEnv.authenticatedContext("student1").firestore();
    await assertFails(
      setDoc(doc(ownDb, "users/student1/records/bad_1"), {
        collection: "admin_secrets",
        recordId: "bad_1",
        payloadJson: "{}",
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );
  });
});

describe("Membership & role escalation prevention", () => {
  it("allows member to read own doc but denies role escalation or reading others", async () => {
    const db = testEnv.authenticatedContext("student1").firestore();
    await assertSucceeds(getDoc(doc(db, `institutions/${INST}/members/student1`)));
    await assertFails(getDoc(doc(db, `institutions/${INST}/members/teacher1`)));
    await assertFails(
      setDoc(doc(db, `institutions/${INST}/members/student1`), {
        role: "teacher",
        departmentId: "CE",
      })
    );
    await assertFails(
      setDoc(doc(db, `institutions/${INST}/members/fakeTeacher`), {
        role: "teacher",
        departmentId: "CE",
      })
    );
  });

  it("allows student to submit PENDING enrollmentRequest but not APPROVED", async () => {
    const db = testEnv.authenticatedContext("student1").firestore();
    await assertSucceeds(
      setDoc(doc(db, `institutions/${INST}/enrollmentRequests/student1`), {
        studentUid: "student1",
        institutionId: INST,
        status: "PENDING",
        rollNumber: 34,
        studentName: "Neal Aringale",
        divisionId: "B",
        departmentId: "CE",
      })
    );
    await assertFails(
      setDoc(doc(db, `institutions/${INST}/enrollmentRequests/student1`), {
        studentUid: "student1",
        institutionId: INST,
        status: "APPROVED",
        rollNumber: 34,
        studentName: "Neal Aringale",
        divisionId: "B",
      })
    );
  });
});

describe("Attendance separation (self-report vs official)", () => {
  it("allows student self-report with empty teacherUid and blocks teacher impersonation", async () => {
    const db = testEnv.authenticatedContext("student1").firestore();
    await assertSucceeds(
      setDoc(doc(db, `institutions/${INST}/attendance/${SESSION_ID}_student1`), {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        institutionId: INST,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        sessionDate: "2026-12-24",
        subject: "Data Structures",
        subjectCode: "CS201",
        teacherName: "",
        teacherUid: "",
        room: "204",
        startsAt: "09:00",
        endsAt: "10:00",
        schemaVersion: 1,
        status: "PRESENT",
        recordedAtMs: Date.now(),
        source: "student-self-report",
      })
    );
    await assertFails(
      setDoc(doc(db, `institutions/${INST}/attendance/${SESSION_ID}_student1`), {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        institutionId: INST,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        sessionDate: "2026-12-24",
        subject: "Data Structures",
        subjectCode: "CS201",
        teacherName: "Prof. Sharma",
        teacherUid: "teacher1",
        room: "204",
        startsAt: "09:00",
        endsAt: "10:00",
        schemaVersion: 1,
        status: "PRESENT",
        recordedAtMs: Date.now(),
        source: "student-self-report",
      })
    );
  });

  it("allows assigned teacher to mark officialAttendance for roster student only", async () => {
    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertSucceeds(
      setDoc(doc(t1, `institutions/${INST}/officialAttendance/${SESSION_ID}_student1`), {
        sessionId: SESSION_ID,
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        divisionId: "B",
        batchId: "B2",
        departmentId: "CE",
        teacherUid: "teacher1",
        teacherName: "Prof. Sharma",
        status: "PRESENT",
        note: "",
        markedAtMs: Date.now(),
        source: "teacher-manual",
      })
    );
    // Not on roster
    await assertFails(
      setDoc(doc(t1, `institutions/${INST}/officialAttendance/${SESSION_ID}_student2`), {
        sessionId: SESSION_ID,
        studentUid: "student2",
        studentName: "Other Student",
        rollNumber: 12,
        divisionId: "A",
        batchId: "A1",
        departmentId: "CE",
        teacherUid: "teacher1",
        teacherName: "Prof. Sharma",
        status: "PRESENT",
        note: "",
        markedAtMs: Date.now(),
        source: "teacher-manual",
      })
    );
    // Unassigned teacher denied
    const t2 = testEnv.authenticatedContext("teacher2").firestore();
    await assertFails(
      setDoc(doc(t2, `institutions/${INST}/officialAttendance/${SESSION_ID}_student1`), {
        sessionId: SESSION_ID,
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        divisionId: "B",
        batchId: "B2",
        departmentId: "CE",
        teacherUid: "teacher2",
        teacherName: "Prof. Verma",
        status: "ABSENT",
        note: "",
        markedAtMs: Date.now(),
        source: "teacher-manual",
      })
    );
    // Student denied
    const s1 = testEnv.authenticatedContext("student1").firestore();
    await assertFails(
      setDoc(doc(s1, `institutions/${INST}/officialAttendance/${SESSION_ID}_student1`), {
        sessionId: SESSION_ID,
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        divisionId: "B",
        batchId: "B2",
        departmentId: "CE",
        teacherUid: "teacher1",
        teacherName: "Prof. Sharma",
        status: "PRESENT",
        note: "",
        markedAtMs: Date.now(),
        source: "teacher-manual",
      })
    );
  });
});

describe("Feedback privacy & aggregate-only access", () => {
  it("allows valid student feedback creation and blocks teacher/HOD from reading raw responses", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    await assertSucceeds(
      setDoc(doc(s1, `institutions/${INST}/feedbackResponses/${SESSION_ID}_student1`), {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        institutionId: INST,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        sessionDate: "2026-12-24",
        subject: "Data Structures",
        subjectCode: "CS201",
        teacherName: "",
        teacherUid: "",
        room: "204",
        startsAt: "09:00",
        endsAt: "10:00",
        schemaVersion: 1,
        ratings: [5, 4, 4, 3, 5],
        comment: "Clear explanation",
        submittedAtMs: Date.now(),
      })
    );
    // Out-of-range rating denied
    await assertFails(
      setDoc(doc(s1, `institutions/${INST}/feedbackResponses/${SESSION_ID}_student1_bad`), {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        institutionId: INST,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        sessionDate: "2026-12-24",
        subject: "Data Structures",
        subjectCode: "CS201",
        teacherName: "",
        teacherUid: "",
        room: "204",
        startsAt: "09:00",
        endsAt: "10:00",
        schemaVersion: 1,
        ratings: [6, 4, 4, 3, 5],
        comment: "",
        submittedAtMs: Date.now(),
      })
    );

    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertFails(getDoc(doc(t1, `institutions/${INST}/feedbackResponses/${SESSION_ID}_student1`)));
    await assertFails(getDocs(collection(t1, `institutions/${INST}/feedbackResponses`)));

    const hod = testEnv.authenticatedContext("hod1").firestore();
    await assertFails(getDoc(doc(hod, `institutions/${INST}/feedbackResponses/${SESSION_ID}_student1`)));
    await assertFails(getDocs(collection(hod, `institutions/${INST}/feedbackResponses`)));
  });

  it("allows assigned teacher to read feedbackSummaries but blocks client writes", async () => {
    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertSucceeds(getDoc(doc(t1, `institutions/${INST}/feedbackSummaries/${SESSION_ID}`)));
    await assertFails(
      setDoc(doc(t1, `institutions/${INST}/feedbackSummaries/${SESSION_ID}`), {
        teacherUid: "teacher1",
        responseCount: 10,
      })
    );
    const t2 = testEnv.authenticatedContext("teacher2").firestore();
    await assertFails(getDoc(doc(t2, `institutions/${INST}/feedbackSummaries/${SESSION_ID}`)));
  });
});

describe("Assignments, grades, lessonPlans, resources & private notes", () => {
  it("enforces marks <= maximumMarks and blocks unassigned teachers", async () => {
    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertSucceeds(
      setDoc(doc(t1, `institutions/${INST}/assignments/assign1/grades/student1`), {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 22,
        maximumMarks: 25,
        percentage: 88,
        remarks: "Good work",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );
    // Exceeds max marks
    await assertFails(
      setDoc(doc(t1, `institutions/${INST}/assignments/assign1/grades/student1`), {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 30,
        maximumMarks: 25,
        percentage: 120,
        remarks: "",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );
    const t2 = testEnv.authenticatedContext("teacher2").firestore();
    await assertFails(
      setDoc(doc(t2, `institutions/${INST}/assignments/assign1/grades/student1`), {
        assignmentId: "assign1",
        studentUid: "student1",
        marks: 20,
        maximumMarks: 25,
        percentage: 80,
        teacherUid: "teacher2",
        gradedAtMs: Date.now(),
      })
    );
  });

  it("keeps lessonPlans and teacherNotes private to the assigned/authoring teacher", async () => {
    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertSucceeds(
      setDoc(doc(t1, `institutions/${INST}/lessonPlans/${SESSION_ID}`), {
        sessionId: SESSION_ID,
        teacherUid: "teacher1",
        departmentId: "CE",
        subject: "Data Structures",
        objectives: "Trees",
        topicsCovered: "BST",
        homework: "Ex 4",
        privateNotes: "Revise recursion next class",
      })
    );
    await assertSucceeds(getDoc(doc(t1, `institutions/${INST}/lessonPlans/${SESSION_ID}`)));

    const s1 = testEnv.authenticatedContext("student1").firestore();
    await assertFails(getDoc(doc(s1, `institutions/${INST}/lessonPlans/${SESSION_ID}`)));

    const t2 = testEnv.authenticatedContext("teacher2").firestore();
    await assertFails(getDoc(doc(t2, `institutions/${INST}/lessonPlans/${SESSION_ID}`)));

    await assertSucceeds(
      setDoc(doc(t1, `institutions/${INST}/teacherNotes/teacher1_student1_${SESSION_ID}`), {
        teacherUid: "teacher1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        sessionId: SESSION_ID,
        departmentId: "CE",
        note: "Needs extra lab practice",
      })
    );
    await assertFails(getDoc(doc(t2, `institutions/${INST}/teacherNotes/teacher1_student1_${SESSION_ID}`)));
    await assertFails(getDoc(doc(s1, `institutions/${INST}/teacherNotes/teacher1_student1_${SESSION_ID}`)));
  });

  it("validates resource URLs and teacher scope", async () => {
    const t1 = testEnv.authenticatedContext("teacher1").firestore();
    await assertSucceeds(
      setDoc(doc(t1, `institutions/${INST}/resources/res1`), {
        title: "Lecture Notes",
        description: "PDF link",
        url: "https://example.edu/notes.pdf",
        teacherUid: "teacher1",
        institutionId: INST,
        departmentId: "CE",
        sessionId: SESSION_ID,
        divisionId: "B",
        batchId: "",
      })
    );
    await assertFails(
      setDoc(doc(t1, `institutions/${INST}/resources/resBad`), {
        title: "Bad Link",
        description: "",
        url: "javascript:alert(1)",
        teacherUid: "teacher1",
        institutionId: INST,
        departmentId: "CE",
        sessionId: SESSION_ID,
        divisionId: "B",
        batchId: "",
      })
    );
  });
});
