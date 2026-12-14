const { spawn } = require('node:child_process');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const npmCommand = process.platform === 'win32' ? 'npm.cmd' : 'npm';
const vite = spawn(npmCommand, ['run', 'desktop:web'], {
  cwd: root,
  stdio: 'inherit',
  shell: process.platform === 'win32',
});

let electronProcess = null;
let shuttingDown = false;

async function waitForVite() {
  const started = Date.now();
  while (Date.now() - started < 60_000) {
    if (vite.exitCode !== null) throw new Error('Vite stopped before it became ready.');
    try {
      const response = await fetch('http://127.0.0.1:5173');
      if (response.ok) return;
    } catch {
      // Vite is still starting.
    }
    await new Promise((resolve) => setTimeout(resolve, 350));
  }
  throw new Error('Vite did not become ready within 60 seconds.');
}

function stop() {
  if (shuttingDown) return;
  shuttingDown = true;
  if (electronProcess && !electronProcess.killed) electronProcess.kill();
  if (!vite.killed) vite.kill();
}

process.on('SIGINT', stop);
process.on('SIGTERM', stop);

waitForVite().then(() => {
  const electronBinary = require('electron');
  electronProcess = spawn(electronBinary, [__dirname], {
    cwd: root,
    stdio: 'inherit',
    env: { ...process.env, ELECTRON_DISABLE_SECURITY_WARNINGS: 'true' },
  });
  electronProcess.on('error', (error) => {
    console.error('Could not start Electron:', error.message);
    stop();
    process.exitCode = 1;
  });
  electronProcess.on('exit', (code) => {
    stop();
    process.exitCode = code ?? 0;
  });
}).catch((error) => {
  console.error(error.message);
  stop();
  process.exitCode = 1;
});
