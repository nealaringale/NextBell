import { readFile, writeFile } from "node:fs/promises";
import { randomBytes } from "node:crypto";
import { resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { applicationDefault, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";

export function parseCsv(source) {
  const rows=[]; let row=[]; let field=""; let quoted=false;
  for(let i=0;i<source.length;i++){
    const c=source[i];
    if(quoted){if(c==='"'&&source[i+1]==='"'){field+='"';i++;}else if(c==='"')quoted=false;else field+=c;continue;}
    if(c==='"'&&field.length===0)quoted=true;
    else if(c===","){row.push(field.trim());field="";}
    else if(c==="\\n"){row.push(field.trim());if(row.some(Boolean))rows.push(row);row=[];field="";}
    else if(c!=="\\r")field+=c;
  }
  if(quoted)throw new Error("CSV contains an unclosed quoted field.");
  row.push(field.trim());if(row.some(Boolean))rows.push(row);
  return rows;
}

export function normalizeFacultyRows(source) {
  const rows=parseCsv(source);
  if(rows.length<2)throw new Error("The faculty CSV must contain a header and at least one teacher.");
  const headers=rows[0].map(x=>x.toLowerCase());
  for(const key of ["teachername","username","departmentid","subjectcodes"])
    if(!headers.includes(key))throw new Error(`Missing required CSV column: ${key}`);
  const seen=new Set();
  return rows.slice(1).map((values,i)=>{
    const record=Object.fromEntries(headers.map((h,j)=>[h,values[j]??""]));
    const teacherName=record.teachername.trim();
    const username=record.username.trim().toLowerCase();
    const departmentId=record.departmentid.trim().toUpperCase();
    const subjectCodes=[...new Set(record.subjectcodes.split(";").map(x=>x.trim().toUpperCase()).filter(Boolean))];
    const staffId=(record.staffid||"").trim();
    if(!teacherName)throw new Error(`Row ${i+2}: teacherName is required.`);
    if(!/^[a-z0-9][a-z0-9._-]{2,29}$/.test(username))throw new Error(`Row ${i+2}: username must be 3-30 characters.`);
    if(seen.has(username))throw new Error(`Row ${i+2}: duplicate username ${username}.`);
    seen.add(username);
    if(!departmentId)throw new Error(`Row ${i+2}: departmentId is required.`);
    if(!subjectCodes.length)throw new Error(`Row ${i+2}: assign at least one subject code.`);
    if(subjectCodes.length>30)throw new Error(`Row ${i+2}: assign no more than 30 subject codes.`);
    return {teacherName,username,departmentId,subjectCodes,staffId};
  });
}

function parseArgs(argv){
  const args={apply:false,input:"",institution:""};
  for(let i=0;i<argv.length;i++){
    if(argv[i]==="--apply")args.apply=true;
    else if(argv[i]==="--input")args.input=argv[++i]||"";
    else if(argv[i]==="--institution")args.institution=argv[++i]||"";
    else if(argv[i]==="--help"||argv[i]==="-h")args.help=true;
    else throw new Error(`Unknown argument: ${argv[i]}`);
  }
  return args;
}

function printUsage(){
  process.stdout.write("Usage: npm run provision:faculty -- --input faculty.csv --institution NMIET [--apply]\\n");
  process.stdout.write("Default is dry-run. --apply creates NextBell username/password accounts.\\n");
}

async function provision(rows,institutionId){
  const projectId=process.env.NEXTBELL_FIREBASE_PROJECT_ID||"next-bell-f484e";
  const app=getApps()[0]||initializeApp({credential:applicationDefault(),projectId});
  const auth=getAuth(app),db=getFirestore(app);
  const institutionRef=db.collection("institutions").doc(institutionId);
  await institutionRef.set({institutionId,name:process.env.NEXTBELL_INSTITUTION_NAME||institutionId,status:"ACTIVE",schemaVersion:1,updatedAt:FieldValue.serverTimestamp()},{merge:true});
  const outcomes=[];
  for(const teacher of rows){
    let user=null,memberRef=null,memberCreated=false;
    try{
      const loginEmail=`${teacher.username}@faculty.nextbell.invalid`;
      const temporaryPassword=randomBytes(18).toString("base64url")+"aA1!";
      user=await auth.createUser({email:loginEmail,password:temporaryPassword,displayName:teacher.teacherName,emailVerified:true,disabled:false});
      memberRef=institutionRef.collection("members").doc(user.uid);
      await memberRef.create({
        role:"teacher",teacherName:teacher.teacherName,displayName:teacher.teacherName,
        email:loginEmail,username:teacher.username,mustChangePassword:true,
        departmentId:teacher.departmentId,subjectCodes:teacher.subjectCodes,staffId:teacher.staffId,
        institutionId,accountStatus:"ACTIVE",schemaVersion:1,
        provisionedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()
      });
      memberCreated=true;
      outcomes.push({username:teacher.username,temporaryPassword,status:"CREATED"});
      process.stdout.write(`Created ${teacher.username} — ${teacher.subjectCodes.join(", ")}\\n`);
    }catch(error){
      if(memberCreated&&memberRef){try{await memberRef.delete();}catch{}}
      if(user){try{await auth.deleteUser(user.uid);}catch{}}
      outcomes.push({username:teacher.username,status:"FAILED",message:error.message});
      process.stderr.write(`Failed ${teacher.username}: ${error.message}\\n`);
    }
  }
  const created=outcomes.filter(x=>x.status==="CREATED");
  const failed=outcomes.filter(x=>x.status==="FAILED").length;
  if(created.length){
    const outputPath=resolve(process.env.NEXTBELL_CREDENTIALS_OUTPUT||"faculty-credentials.local.csv");
    const q=v=>`"${String(v).replaceAll('"','""')}"`;
    const output=["username,temporaryPassword,teacherName,subjectCodes",...created.map(item=>{
      const teacher=rows.find(x=>x.username===item.username);
      return [item.username,item.temporaryPassword,teacher.teacherName,teacher.subjectCodes.join(";")].map(q).join(",");
    })].join("\\n")+"\\n";
    await writeFile(outputPath,output,{flag:"wx",mode:0o600});
    process.stdout.write(`Credentials saved locally: ${outputPath}. Deliver securely and delete after use.\\n`);
  }
  process.stdout.write(`Completed: ${created.length} created, ${failed} failed.\\n`);
  if(failed)process.exitCode=1;
}

async function main(){
  const args=parseArgs(process.argv.slice(2));
  if(args.help)return printUsage();
  if(!args.input||!args.institution){printUsage();throw new Error("--input and --institution are required.");}
  const rows=normalizeFacultyRows(await readFile(resolve(args.input),"utf8"));
  if(!args.apply){
    process.stdout.write(`DRY RUN — no accounts created.\\nInstitution: ${args.institution}\\n`);
    for(const t of rows)process.stdout.write(`• ${t.teacherName} (${t.username}) | ${t.departmentId} | ${t.subjectCodes.join(", ")}\\n`);
    process.stdout.write("Review the roster and rerun with --apply after institutional approval.\\n");
    return;
  }
  await provision(rows,args.institution);
}
if(process.argv[1]&&pathToFileURL(resolve(process.argv[1])).href===import.meta.url)
  main().catch(error=>{process.stderr.write(`\\nProvisioning stopped: ${error.message}\\n`);process.exitCode=1;});
