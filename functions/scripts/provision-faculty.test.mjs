import { describe, it } from "node:test";
import assert from "node:assert/strict";
import { normalizeFacultyRows, parseCsv } from "./provision-faculty.mjs";

describe("faculty roster CSV", () => {
  it("parses quoted teacher names and multiple assigned subjects", () => {
    const input = [
      "teacherName,email,departmentId,subjectCodes,staffId",
      '"Prof. A. Rao","a.rao@example.edu","CE","ESC102;PHY101","STAFF-01"'
    ].join("\n");
    const [teacher] = normalizeFacultyRows(input, "example.edu");
    assert.deepEqual(teacher, {
      teacherName: "Prof. A. Rao",
      email: "a.rao@example.edu",
      departmentId: "CE",
      subjectCodes: ["ESC102", "PHY101"],
      staffId: "STAFF-01"
    });
  });

  it("supports commas inside quoted fields", () => {
    const rows = parseCsv('teacherName,email,departmentId,subjectCodes\n"Rao, A.","rao@example.edu","CE","ESC102"');
    assert.equal(rows[1][0], "Rao, A.");
  });

  it("rejects emails outside the approved college domain", () => {
    assert.throws(
      () => normalizeFacultyRows(
        "teacherName,email,departmentId,subjectCodes\nTeacher,teacher@gmail.com,CE,ESC102",
        "example.edu"
      ),
      /outside the approved domain/
    );
  });

  it("rejects a teacher with no assigned subject codes", () => {
    assert.throws(
      () => normalizeFacultyRows(
        "teacherName,email,departmentId,subjectCodes\nTeacher,teacher@example.edu,CE,",
        "example.edu"
      ),
      /assign at least one subject code/
    );
  });

  it("rejects duplicate email addresses", () => {
    const input = [
      "teacherName,email,departmentId,subjectCodes",
      "Teacher One,same@example.edu,CE,ESC102",
      "Teacher Two,same@example.edu,CE,PHY101"
    ].join("\n");
    assert.throws(() => normalizeFacultyRows(input, "example.edu"), /duplicate email/);
  });
});
