import { describe, it } from "node:test";
import assert from "node:assert/strict";
import { normalizeFacultyRows, parseCsv } from "./provision-faculty.mjs";
describe("faculty roster CSV",()=>{
 it("parses username and multiple subjects",()=>{const [x]=normalizeFacultyRows('teacherName,username,departmentId,subjectCodes,staffId\n"Prof. A. Rao","a.rao","CE","ESC102;PHY101","STAFF-01"');assert.deepEqual(x,{teacherName:"Prof. A. Rao",username:"a.rao",departmentId:"CE",subjectCodes:["ESC102","PHY101"],staffId:"STAFF-01"});});
 it("supports commas inside quoted fields",()=>assert.equal(parseCsv('teacherName,username,departmentId,subjectCodes\n"Rao, A.","rao.a","CE","ESC102"')[1][0],"Rao, A."));
 it("rejects invalid usernames",()=>assert.throws(()=>normalizeFacultyRows("teacherName,username,departmentId,subjectCodes\nTeacher,ab,CE,ESC102"),/username must be 3-30 characters/));
 it("rejects missing subjects",()=>assert.throws(()=>normalizeFacultyRows("teacherName,username,departmentId,subjectCodes\nTeacher,teacher.one,CE,"),/assign at least one subject code/));
 it("rejects duplicate usernames",()=>assert.throws(()=>normalizeFacultyRows("teacherName,username,departmentId,subjectCodes\nOne,same.name,CE,ESC102\nTwo,same.name,CE,PHY101"),/duplicate username/));
});
