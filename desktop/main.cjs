const { app, BrowserWindow, Menu, dialog, ipcMain, shell } = require('electron');
const fs = require('node:fs/promises');
const path = require('node:path');

const APP_ID = 'com.nealaringale.nextbell.desktop';
const MAX_BACKUP_BYTES = 1_048_576;
let mainWindow = null;

app.setName('NextBell');
if (process.platform === 'win32') app.setAppUserModelId(APP_ID);

function isTrustedLocalUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    return (url.protocol === 'http:' || url.protocol === 'https:')
      && url.hostname === '127.0.0.1' && url.port === '5173';
  } catch {
    return false;
  }
}

async function openExternalSafely(rawUrl) {
  try {
    const url = new URL(rawUrl);
    if (url.protocol === 'https:') await shell.openExternal(url.toString());
  } catch {
    // Ignore malformed or unsupported external destinations.
  }
}

function buildMenu() {
  const template = [
    {
      label: 'File',
      submenu: [
        { role: 'close', accelerator: 'CmdOrCtrl+W' },
        { type: 'separator' },
        { role: 'quit', accelerator: 'CmdOrCtrl+Q' },
      ],
    },
    { role: 'editMenu' },
    {
      label: 'View',
      submenu: [
        { role: 'reload', accelerator: 'CmdOrCtrl+R' },
        { role: 'togglefullscreen' },
        ...(app.isPackaged ? [] : [{ role: 'toggleDevTools', accelerator: 'CmdOrCtrl+Shift+I' }]),
      ],
    },
    {
      label: 'Help',
      submenu: [
        { label: 'NextBell privacy policy', click: () => openExternalSafely('https://nealaringale.github.io/NextBell/privacy-policy.html') },
        { label: 'NextBell on GitHub', click: () => openExternalSafely('https://github.com/nealaringale/NextBell') },
      ],
    },
  ];
  Menu.setApplicationMenu(Menu.buildFromTemplate(template));
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1480,
    height: 960,
    minWidth: 1040,
    minHeight: 720,
    show: false,
    backgroundColor: '#090d16',
    title: 'NextBell',
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
    },
  });

  mainWindow.once('ready-to-show', () => mainWindow?.show());
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    void openExternalSafely(url);
    return { action: 'deny' };
  });
  mainWindow.webContents.on('will-navigate', (event, targetUrl) => {
    if (isTrustedLocalUrl(targetUrl) || targetUrl.startsWith('file://')) return;
    event.preventDefault();
    void openExternalSafely(targetUrl);
  });

  if (app.isPackaged) {
    void mainWindow.loadFile(path.join(process.resourcesPath, 'app-dist', 'index.html'));
  } else {
    void mainWindow.loadURL('http://127.0.0.1:5173');
  }

  mainWindow.on('closed', () => { mainWindow = null; });
}

ipcMain.handle('nextbell:app-info', () => ({
  name: 'NextBell',
  version: app.getVersion(),
  platform: process.platform,
}));

ipcMain.handle('nextbell:save-backup', async (_event, payload) => {
  const json = payload?.json;
  const fileName = typeof payload?.fileName === 'string'
    ? path.basename(payload.fileName).slice(0, 120)
    : 'nextbell-backup.json';

  if (typeof json !== 'string' || Buffer.byteLength(json, 'utf8') > MAX_BACKUP_BYTES) {
    throw new Error('Backup file is invalid or larger than 1 MB.');
  }

  let parsed;
  try { parsed = JSON.parse(json); }
  catch { throw new Error('NextBell could not validate this backup file.'); }
  if (parsed?.format !== 'com.nealaringale.nextbell.backup'
      || parsed?.schemaVersion !== 1 || !parsed?.preferences) {
    throw new Error('This is not a supported NextBell backup.');
  }

  const result = await dialog.showSaveDialog(mainWindow, {
    title: 'Save NextBell backup',
    defaultPath: fileName,
    buttonLabel: 'Save backup',
    filters: [{ name: 'NextBell backup', extensions: ['json'] }],
  });
  if (result.canceled || !result.filePath) return { canceled: true };

  await fs.writeFile(result.filePath, json, { encoding: 'utf8', flag: 'w' });
  return { saved: true, fileName: path.basename(result.filePath) };
});

app.whenReady().then(() => {
  buildMenu();
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
