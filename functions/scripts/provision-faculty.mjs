import { readFile } from "node:fs/promises";
import { resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { applicationDefault, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import nodemailer from "nodemailer";

export function parseCsv(source) {
  const rows = [];
  let row = [];
  let field = "";
  let quoted = false;

  for (let index = 0; index < source.length; index += 1) {
    const char = source[index];
    if (quoted) {
      if (char === '"' && source[index + 1] === '"') {
        field += '"';
        index += 1;
      } else if (char === '"') {
        quoted = false;
      } else {
        field += char;
      }
      continue;
    }

    if (char === '"' && field.length === 0) {
      quoted = true;
    } else if (char === ",") {
      row.push(field.trim());
      field = "";
    } else if (char === "\n") {
      row.push(field.trim());
      if (row.some((value) => value.length > 0)) rows.push(row);
      row = [];
      field = "";
    } else if (char !== "\r") {
      field += char;
    }
  }

  if (quoted) throw new Error("CSV contains an unclosed quoted field.");
  row.push(field.trim());
  if (row.some((value) => value.length > 0)) rows.push(row);
  return rows;
}

export function normalizeFacultyRows(source, allowedDomain = "") {
  const rows = parseCsv(source);
  if (rows.length < 2) throw new Error("The faculty CSV must contain a header and at least one teacher.");

  const headers = rows[0].map((value) => value.trim().toLowerCase());
  const required = ["teachername", "email", "departmentid", "subjectcodes"];
  for (const name of required) {
    if (!headers.includes(name)) throw new Error(`Missing required CSV column: ${name}`);
  }

  const seenEmails = new Set();
  return rows.slice(1).map((values, index) => {
    const record = Object.fromEntries(headers.map((header, column) => [header, values[column] ?? ""]));
    const teacherName = record.teachername.trim();
    const email = record.email.trim().toLowerCase();
    const departmentId = record.departmentid.trim().toUpperCase();
    const subjectCodes = [...new Set(record.subjectcodes
      .split(";")
      .map((code) => code.trim().toUpperCase())
      .filter(Boolean))];
    const staffId = (record.staffid || "").trim();

    if (!teacherName) throw new Error(`Row ${index + 2}: teacherName is required.`);
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      throw new Error(`Row ${index + 2}: a valid existing email address is required.`);
    }
    if (allowedDomain && email.split("@")[1] !== allowedDomain.toLowerCase()) {
      throw new Error(`Row ${index + 2}: ${email} is outside the approved domain ${allowedDomain}.`);
    }
    if (seenEmails.has(email)) throw new Error(`Row ${index + 2}: duplicate email ${email}.`);
    seenEmails.add(email);
    if (!departmentId) throw new Error(`Row ${index + 2}: departmentId is required.`);
    if (subjectCodes.length === 0) throw new Error(`Row ${index + 2}: assign at least one subject code.`);
    if (subjectCodes.length > 30) throw new Error(`Row ${index + 2}: assign no more than 30 subject codes.`);

    return { teacherName, email, departmentId, subjectCodes, staffId };
  });
}

function parseArgs(argv) {
  const args = { apply: false, input: "", institution: "" };
  for (let index = 0; index < argv.length; index += 1) {
    const value = argv[index];
    if (value === "--apply") args.apply = true;
    else if (value === "--input") args.input = argv[++index] || "";
    else if (value === "--institution") args.institution = argv[++index] || "";
    else if (value === "--help" || value === "-h") args.help = true;
    else throw new Error(`Unknown argument: ${value}`);
  }
  return args;
}

function printUsage() {
  process.stdout.write(
    "Usage: npm run provision:faculty -- --input faculty.csv --institution NMIET [--apply]\\n" +
    "Default is a dry run. --apply creates Firebase Auth users, teacher memberships, and invitation emails.\\n"
  );
}

async function provision(rows, institutionId) {
  const projectId = process.env.NEXTBELL_FIREBASE_PROJECT_ID || "next-bell-f484e";
  const smtpHost = process.env.SMTP_HOST;
  const smtpPort = Number(process.env.SMTP_PORT || 587);
  const smtpUser = process.env.SMTP_USER;
  const smtpPass = process.env.SMTP_PASS;
  const smtpFrom = process.env.SMTP_FROM;
  const secure = process.env.SMTP_SECURE === "true" || smtpPort === 465;
  const allowedDomain = (process.env.FACULTY_EMAIL_DOMAIN || "").trim().toLowerCase();

  if (!allowedDomain) throw new Error("Set FACULTY_EMAIL_DOMAIN to the college's approved email domain before provisioning.");
  if (!smtpHost || !smtpUser || !smtpPass || !smtpFrom) {
    throw new Error("Set SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASS, and SMTP_FROM before provisioning.");
  }

  const app = getApps()[0] || initializeApp({
    credential: applicationDefault(),
    projectId
  });
  const auth = getAuth(app);
  const db = getFirestore(app);
  const institutionRef = db.collection("institutions").doc(institutionId);
  const mailer = nodemailer.createTransport({
    host: smtpHost,
    port: smtpPort,
    secure,
    auth: { user: smtpUser, pass: smtpPass }
  });

  await mailer.verify();
  await institutionRef.set({
    institutionId,
    name: process.env.NEXTBELL_INSTITUTION_NAME || institutionId,
    status: "ACTIVE",
    schemaVersion: 1,
    updatedAt: FieldValue.serverTimestamp()
  }, { merge: true });

  const outcomes = [];
  for (const teacher of rows) {
    let createdUser = null;
    let memberRef = null;
    let memberCreated = false;

    try {
      createdUser = await auth.createUser({
        email: teacher.email,
        displayName: teacher.teacherName,
        emailVerified: false,
        disabled: false
      });
      memberRef = institutionRef.collection("members").doc(createdUser.uid);
      await memberRef.create({
        role: "teacher",
        teacherName: teacher.teacherName,
        displayName: teacher.teacherName,
        email: teacher.email,
        departmentId: teacher.departmentId,
        subjectCodes: teacher.subjectCodes,
        staffId: teacher.staffId,
        institutionId,
        accountStatus: "ACTIVE",
        schemaVersion: 1,
        provisionedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
      memberCreated = true;

      const [passwordSetupLink, emailVerificationLink] = await Promise.all([
        auth.generatePasswordResetLink(teacher.email),
        auth.generateEmailVerificationLink(teacher.email)
      ]);

      await mailer.sendMail({
        from: smtpFrom,
        to: teacher.email,
        subject: "Your NextBell Faculty account",
        text: [
          `Hello ${teacher.teacherName},`,
          "",
          "Your institution has created your NextBell Faculty account.",
          `Institution: ${institutionId}`,
          `Department: ${teacher.departmentId}`,
          `Assigned subjects: ${teacher.subjectCodes.join(", ")}`,
          "",
          "1. Set your password using this secure, one-time Firebase link:",
          passwordSetupLink,
          "",
          "2. Verify your email address using this link:",
          emailVerificationLink,
          "",
          "Sign in to the NextBell Faculty app with this email and the password you choose.",
          "You will only be able to access sessions and records for your approved subject assignments.",
          "",
          "Do not forward these links. Contact your college administrator if you did not expect this invitation."
        ].join("\\n")
      });

      outcomes.push({ email: teacher.email, status: "INVITED" });
      process.stdout.write(`Invited ${teacher.email} — ${teacher.subjectCodes.join(", ")}\\n`);
    } catch (error) {
      if (memberCreated && memberRef) {
        try { await memberRef.delete(); } catch { /* retain the original failure */ }
      }
      if (createdUser) {
        try { await auth.deleteUser(createdUser.uid); } catch { /* retain the original failure */ }
      }
      outcomes.push({ email: teacher.email, status: "FAILED", message: error.message });
      process.stderr.write(`Failed ${teacher.email}: ${error.message}\\n`);
    }
  }

  await mailer.close();
  const invited = outcomes.filter((item) => item.status === "INVITED").length;
  const failed = outcomes.length - invited;
  process.stdout.write(`\\nCompleted: ${invited} invited, ${failed} failed.\\n`);
  if (failed > 0) process.exitCode = 1;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) return printUsage();
  if (!args.input || !args.institution) {
    printUsage();
    throw new Error("--input and --institution are required.");
  }

  const csv = await readFile(resolve(args.input), "utf8");
  const domain = (process.env.FACULTY_EMAIL_DOMAIN || "").trim().toLowerCase();
  const rows = normalizeFacultyRows(csv, domain);

  if (!args.apply) {
    process.stdout.write(`DRY RUN — no accounts or emails created.\\nInstitution: ${args.institution}\\n`);
    for (const teacher of rows) {
      process.stdout.write(`• ${teacher.teacherName} <${teacher.email}> | ${teacher.departmentId} | ${teacher.subjectCodes.join(", ")}\\n`);
    }
    process.stdout.write("\\nReview the roster, set the secure environment variables, then rerun with --apply.\\n");
    return;
  }

  if (!domain) throw new Error("Set FACULTY_EMAIL_DOMAIN before using --apply.");
  await provision(rows, args.institution);
}

if (process.argv[1] && pathToFileURL(resolve(process.argv[1])).href === import.meta.url) {
  main().catch((error) => {
    process.stderr.write(`\\nProvisioning stopped: ${error.message}\\n`);
    process.exitCode = 1;
  });
}
