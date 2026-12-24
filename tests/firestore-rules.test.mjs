import { after, before, beforeEach, describe, it } from "node:test";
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
  query,
  where,
  setDoc,
  updateDoc,
} from "firebase/firestore";

const PROJECT_ID = "nextbell-rules-test";
const INST_A = "NMIET";
const INST_B = "DYPIT";
const SESSION_ID = "NMIET_2026-12-24_CS201_B_ALL";
const OTHER_SESSION_ID = "NMIET_2026-12-24_MA201_A_ALL";
const INST_B_SESSION_ID = "DYPIT_2026-12-24_CS101_A_ALL";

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
    // Institution A (NMIET)
    await setDoc(doc(db, `institutions/${INST_A}/members/student1`), {
      role: "student",
      departmentId: "CE",
      divisionId: "B",
      batchId: "B2",
      rollNumber: 34,
      studentName: "Neal Aringale",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/student2`), {
      role: "student",
      departmentId: "CE",
      divisionId: "A",
      batchId: "A1",
      rollNumber: 12,
      studentName: "Other Student",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/studentB1`), {
      role: "student",
      departmentId: "CE",
      divisionId: "B",
      batchId: "B1",
      rollNumber: 18,
      studentName: "Peer B1",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/teacher1`), {
      role: "teacher",
      departmentId: "CE",
      subjectCodes: ["CS201"],
      teacherName: "Prof. Sharma",
      staffId: "STAFF-001",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/teacher2`), {
      role: "teacher",
      departmentId: "CE",
      subjectCodes: ["MA201"],
      teacherName: "Prof. Verma",
      staffId: "STAFF-002",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/hod1`), {
      role: "hod",
      departmentId: "CE",
    });
    await setDoc(doc(db, `institutions/${INST_A}/members/mgmt1`), {
      role: "management",
      departmentId: "ALL",
    });
    await setDoc(doc(db, `institutions/${INST_A}/sessions/${SESSION_ID}`), {
      institutionId: INST_A,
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
    await setDoc(doc(db, `institutions/${INST_A}/sessions/teacher1_wrong_subject`), {
      institutionId: INST_A, departmentId: "CE", teacherUid: "teacher1",
      teacherName: "Prof. Sharma", subject: "Discrete Math", subjectCode: "MA201",
      divisionId: "B", batchId: "", sessionDate: "2026-12-24",
      startsAt: "11:00", endsAt: "12:00", room: "204", kind: "CLASS",
    });
    await setDoc(doc(db, `institutions/${INST_A}/sessions/${OTHER_SESSION_ID}`), {
      institutionId: INST_A,
      departmentId: "CE",
      teacherUid: "teacher2",
      teacherName: "Prof. Verma",
      subject: "Discrete Math",
      subjectCode: "MA201",
      divisionId: "A",
      batchId: "",
      sessionDate: "2026-12-24",
      startsAt: "10:00",
      endsAt: "11:00",
      room: "301",
      kind: "CLASS",
    });
    await setDoc(
      doc(db, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/student1`),
      {
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B2",
        sessionId: SESSION_ID,
        institutionId: INST_A,
      }
    );
    await setDoc(
      doc(db, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/studentB1`),
      {
        studentUid: "studentB1",
        studentName: "Peer B1",
        rollNumber: 18,
        departmentId: "CE",
        divisionId: "B",
        batchId: "B1",
        sessionId: SESSION_ID,
        institutionId: INST_A,
      }
    );
    await setDoc(doc(db, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`), {
      institutionId: INST_A,
      sessionId: SESSION_ID,
      teacherUid: "teacher1",
      departmentId: "CE",
      subjectCode: "CS201",
      responseCount: 6,
      q1Average: 4.5,
    });
    await setDoc(doc(db, `institutions/${INST_A}/assignments/assign_wrong_subject`), {
      title: "Private subject assignment",
      description: "Wrong subject for teacher1",
      teacherUid: "teacher1",
      departmentId: "CE",
      institutionId: INST_A,
      sessionId: "teacher1_wrong_subject",
      subject: "Discrete Math",
      subjectCode: "MA201",
      divisionId: "B",
      batchId: "",
      dueAtMs: Date.now() + 86400_000,
      maximumMarks: 25,
      status: "PUBLISHED",
    });
    await setDoc(doc(db, `institutions/${INST_A}/assignments/assign1`), {
      title: "Linked Lists",
      description: "Implement doubly linked list",
      teacherUid: "teacher1",
      departmentId: "CE",
      institutionId: INST_A,
      sessionId: SESSION_ID,
      subject: "Data Structures",
      subjectCode: "CS201",
      divisionId: "B",
      batchId: "",
      dueAtMs: Date.now() + 86400_000,
      maximumMarks: 25,
      status: "PUBLISHED",
    });
    await setDoc(
      doc(db, `institutions/${INST_A}/assignments/assign1/submissions/student1`),
      {
        studentUid: "student1",
        assignmentId: "assign1",
        content: "Solution v1",
        submittedAtMs: Date.now(),
      }
    );
    await setDoc(
      doc(db, `institutions/${INST_A}/assignments/assign1/grades/student1`),
      {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 20,
        maximumMarks: 25,
        percentage: 80,
        remarks: "Solid",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      }
    );

    // Institution B (DYPIT)
    await setDoc(doc(db, `institutions/${INST_B}/members/studentBInst`), {
      role: "student",
      departmentId: "IT",
      divisionId: "A",
      batchId: "A1",
      rollNumber: 5,
      studentName: "DYPIT Student",
    });
    await setDoc(doc(db, `institutions/${INST_B}/members/teacherBInst`), {
      role: "teacher",
      departmentId: "IT",
      subjectCodes: ["CS101"],
      teacherName: "Prof. Deshmukh",
      staffId: "DYP-01",
    });
    await setDoc(doc(db, `institutions/${INST_B}/sessions/${INST_B_SESSION_ID}`), {
      institutionId: INST_B,
      departmentId: "IT",
      teacherUid: "teacherBInst",
      teacherName: "Prof. Deshmukh",
      subject: "Operating Systems",
      subjectCode: "CS101",
      divisionId: "A",
      batchId: "",
      sessionDate: "2026-12-24",
      startsAt: "09:00",
      endsAt: "10:00",
      room: "101",
      kind: "CLASS",
    });
  });
});

function validAttendancePayload(overrides = {}) {
  return {
    studentUid: "student1",
    studentName: "Neal Aringale",
    rollNumber: 34,
    institutionId: INST_A,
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
    ...overrides,
  };
}

function validFeedbackPayload(overrides = {}) {
  return {
    studentUid: "student1",
    studentName: "Neal Aringale",
    rollNumber: 34,
    institutionId: INST_A,
    departmentId: "CE",
    divisionId: "B",
    batchId: "B2",
    sessionId: SESSION_ID,
    sessionDate: "2026-12-24",
    subject: "Data Structures",
    subjectCode: "CS201",
    teacherName: "Prof. Sharma",
    teacherUid: "",
    room: "204",
    startsAt: "09:00",
    endsAt: "10:00",
    schemaVersion: 1,
    ratings: [5, 4, 4, 3, 5],
    comment: "Clear explanation",
    submittedAtMs: Date.now(),
    ...overrides,
  };
}

describe("1. Student attendance rules", () => {
  it("allows student to create own valid self-report, but denies update, delete, impersonation, and wrong metadata", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    const ref = doc(s1, `institutions/${INST_A}/attendance/${SESSION_ID}_student1`);

    // Create allowed
    await assertSucceeds(setDoc(ref, validAttendancePayload()));

    // Update denied
    await assertFails(updateDoc(ref, { status: "ABSENT" }));

    // Delete denied
    await assertFails(deleteDoc(ref));

    // Another UID denied
    await assertFails(
      setDoc(
        doc(s1, `institutions/${INST_A}/attendance/${SESSION_ID}_studentB1`),
        validAttendancePayload({ studentUid: "studentB1", rollNumber: 18 })
      )
    );

    // Different session metadata denied
    await assertFails(
      setDoc(
        doc(s1, `institutions/${INST_A}/attendance/${SESSION_ID}_student1_bad`),
        validAttendancePayload({ subject: "Wrong Subject" })
      )
    );
  });
});

describe("2. Feedback privacy & scoping", () => {
  it("allows student to create and read own feedback, blocks overwrite/delete/other-student, and blocks staff raw access", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    const ref = doc(s1, `institutions/${INST_A}/feedbackResponses/${SESSION_ID}_student1`);

    // Create & get own allowed
    await assertSucceeds(setDoc(ref, validFeedbackPayload()));
    await assertSucceeds(getDoc(ref));

    // Overwrite / modify ratings / delete denied
    await assertFails(updateDoc(ref, { ratings: [1, 1, 1, 1, 1] }));
    await assertFails(deleteDoc(ref));

    // List denied even for student
    await assertFails(getDocs(collection(s1, `institutions/${INST_A}/feedbackResponses`)));

    // Submit for another student denied
    await assertFails(
      setDoc(
        doc(s1, `institutions/${INST_A}/feedbackResponses/${SESSION_ID}_studentB1`),
        validFeedbackPayload({ studentUid: "studentB1", rollNumber: 18 })
      )
    );

    // Teacher, HOD, Management denied on raw feedbackResponses
    for (const uid of ["teacher1", "hod1", "mgmt1"]) {
      const db = testEnv.authenticatedContext(uid).firestore();
      await assertFails(getDoc(doc(db, `institutions/${INST_A}/feedbackResponses/${SESSION_ID}_student1`)));
      await assertFails(getDocs(collection(db, `institutions/${INST_A}/feedbackResponses`)));
    }
  });

  it("scopes feedbackSummaries to assigned teacher, department HOD, and management only", async () => {
    const unverifiedTeacher = testEnv.authenticatedContext("teacher1").firestore();
    await assertFails(getDoc(doc(unverifiedTeacher, `institutions/${INST_A}/sessions/${SESSION_ID}`)));

    const t1 = testEnv.authenticatedContext("teacher1", { email_verified: true }).firestore();
    const hod = testEnv.authenticatedContext("hod1").firestore();
    const mgmt = testEnv.authenticatedContext("mgmt1").firestore();
    const t2 = testEnv.authenticatedContext("teacher2", { email_verified: true }).firestore();
    const s1 = testEnv.authenticatedContext("student1").firestore();

    await assertSucceeds(getDoc(doc(t1, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`)));
    await assertFails(getDoc(doc(t1, `institutions/${INST_A}/assignments/assign_wrong_subject`)));
    await assertSucceeds(getDocs(query(
      collection(t1, `institutions/${INST_A}/assignments`),
      where("teacherUid", "==", "teacher1"),
      where("subjectCode", "in", ["CS201"])
    )));
    await assertSucceeds(getDoc(doc(hod, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`)));
    await assertSucceeds(getDoc(doc(mgmt, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`)));

    await assertFails(getDoc(doc(t2, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`)));
    await assertFails(getDoc(doc(s1, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`)));
    await assertFails(
      setDoc(doc(t1, `institutions/${INST_A}/feedbackSummaries/${SESSION_ID}`), {
        teacherUid: "teacher1",
        responseCount: 10,
      })
    );
  });
});

describe("3. Grades and submissions", () => {
  it("scopes grade & submission reads to student owner and assigned teacher, and blocks student self-grading", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    const s2 = testEnv.authenticatedContext("student2").firestore();

    await assertSucceeds(getDoc(doc(s1, `institutions/${INST_A}/assignments/assign1/submissions/student1`)));
    await assertSucceeds(getDoc(doc(s1, `institutions/${INST_A}/assignments/assign1/grades/student1`)));

    await assertFails(getDoc(doc(s2, `institutions/${INST_A}/assignments/assign1/submissions/student1`)));
    await assertFails(getDoc(doc(s2, `institutions/${INST_A}/assignments/assign1/grades/student1`)));

    // Student cannot assign or modify own marks
    await assertFails(
      setDoc(doc(s1, `institutions/${INST_A}/assignments/assign1/grades/student1`), {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 25,
        maximumMarks: 25,
        percentage: 100,
        remarks: "",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );
  });

  it("enforces marks bounds, percentage consistency, and blocks unassigned teachers", async () => {
    const t1 = testEnv.authenticatedContext("teacher1", { email_verified: true }).firestore();
    const gradeRef = doc(t1, `institutions/${INST_A}/assignments/assign1/grades/student1`);

    // Valid grade (22/25 = 88%)
    await assertSucceeds(
      setDoc(gradeRef, {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 22,
        maximumMarks: 25,
        percentage: 88,
        remarks: "Great",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );

    // Negative marks denied
    await assertFails(
      setDoc(gradeRef, {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: -1,
        maximumMarks: 25,
        percentage: 0,
        remarks: "",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );

    // Exceeds maximumMarks denied
    await assertFails(
      setDoc(gradeRef, {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 26,
        maximumMarks: 25,
        percentage: 104,
        remarks: "",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );

    // Mismatched percentage denied
    await assertFails(
      setDoc(gradeRef, {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 10,
        maximumMarks: 25,
        percentage: 99,
        remarks: "",
        teacherUid: "teacher1",
        gradedAtMs: Date.now(),
      })
    );

    // Unassigned teacher denied
    const t2 = testEnv.authenticatedContext("teacher2", { email_verified: true }).firestore();
    await assertFails(
      setDoc(doc(t2, `institutions/${INST_A}/assignments/assign1/grades/student1`), {
        assignmentId: "assign1",
        studentUid: "student1",
        studentName: "Neal Aringale",
        rollNumber: 34,
        marks: 15,
        maximumMarks: 25,
        percentage: 60,
        remarks: "",
        teacherUid: "teacher2",
        gradedAtMs: Date.now(),
      })
    );
  });
});

describe("4. Sessions and rosters", () => {
  it("isolates sessions between teachers, blocks self-reassignment, and blocks student writes", async () => {
    const t1 = testEnv.authenticatedContext("teacher1", { email_verified: true }).firestore();
    const s1 = testEnv.authenticatedContext("student1").firestore();

    // Unassigned teacher cannot read or modify another teacher's session
    await assertFails(getDoc(doc(t1, `institutions/${INST_A}/sessions/${OTHER_SESSION_ID}`)));
    await assertFails(
      updateDoc(doc(t1, `institutions/${INST_A}/sessions/${OTHER_SESSION_ID}`), {
        teacherUid: "teacher1",
      })
    );

    // A matching teacher UID is not enough: the subject must also be assigned.
    await assertFails(getDoc(doc(t1, `institutions/${INST_A}/sessions/teacher1_wrong_subject`)));

    // Student cannot create or modify official sessions
    await assertFails(
      setDoc(doc(s1, `institutions/${INST_A}/sessions/FAKE_SESSION`), {
        institutionId: INST_A,
        departmentId: "CE",
        teacherUid: "teacher1",
        divisionId: "B",
        batchId: "",
      })
    );
    await assertFails(
      updateDoc(doc(s1, `institutions/${INST_A}/sessions/${SESSION_ID}`), { room: "999" })
    );
  });

  it("isolates roster reads to own UID for students and blocks all client roster writes", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    const t1 = testEnv.authenticatedContext("teacher1", { email_verified: true }).firestore();
    const hod = testEnv.authenticatedContext("hod1").firestore();

    await assertSucceeds(getDoc(doc(s1, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/student1`)));
    await assertFails(getDoc(doc(s1, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/studentB1`)));

    // Client writes to roster denied for student, teacher, and HOD
    for (const db of [s1, t1, hod]) {
      await assertFails(
        setDoc(doc(db, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/student2`), {
          studentUid: "student2",
        })
      );
      await assertFails(
        deleteDoc(doc(db, `institutions/${INST_A}/sessions/${SESSION_ID}/roster/student1`))
      );
    }
  });
});

describe("5. Institutional isolation", () => {
  it("prevents users in Institution A from reading or writing Institution B data", async () => {
    const t1 = testEnv.authenticatedContext("teacher1", { email_verified: true }).firestore();
    const s1 = testEnv.authenticatedContext("student1").firestore();

    await assertFails(getDoc(doc(t1, `institutions/${INST_B}/members/teacherBInst`)));
    await assertFails(getDoc(doc(t1, `institutions/${INST_B}/sessions/${INST_B_SESSION_ID}`)));
    await assertFails(getDoc(doc(s1, `institutions/${INST_B}/sessions/${INST_B_SESSION_ID}`)));

    // Cannot spoof institutionId in request
    await assertFails(
      setDoc(doc(t1, `institutions/${INST_B}/assignments/crossInst`), {
        institutionId: INST_A,
        teacherUid: "teacher1",
        departmentId: "CE",
        sessionId: SESSION_ID,
        title: "Spoof",
        description: "",
        maximumMarks: 10,
        dueAtMs: Date.now() + 10000,
        status: "PUBLISHED",
      })
    );
  });
});

describe("6. Legacy /users/{uid}/records/{recordId}", () => {
  it("supports owner create/read/update/delete and denies invalid schema, oversized payload, and cross-user access", async () => {
    const s1 = testEnv.authenticatedContext("student1").firestore();
    const s2 = testEnv.authenticatedContext("student2").firestore();
    const ref = doc(s1, "users/student1/records/rec_1");

    await assertSucceeds(
      setDoc(ref, {
        collection: "expenses",
        recordId: "rec_1",
        payloadJson: '{"amount":50}',
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );
    await assertSucceeds(getDoc(ref));
    await assertSucceeds(
      updateDoc(ref, { payloadJson: '{"amount":75}', updatedAtMs: Date.now() })
    );
    await assertSucceeds(deleteDoc(ref));

    // Invalid schemaVersion
    await assertFails(
      setDoc(doc(s1, "users/student1/records/bad_ver"), {
        collection: "expenses",
        recordId: "bad_ver",
        payloadJson: "{}",
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 2,
      })
    );

    // Oversized payload (>900000 bytes)
    await assertFails(
      setDoc(doc(s1, "users/student1/records/big_1"), {
        collection: "expenses",
        recordId: "big_1",
        payloadJson: "x".repeat(900005),
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );

    // Cross-user access denied
    await assertFails(getDoc(doc(s2, "users/student1/records/rec_1")));
    await assertFails(
      setDoc(doc(s2, "users/student1/records/rec_2"), {
        collection: "expenses",
        recordId: "rec_2",
        payloadJson: "{}",
        deleted: false,
        updatedAtMs: Date.now(),
        schemaVersion: 1,
      })
    );
  });
});
