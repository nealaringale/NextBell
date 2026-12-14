const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('nextbellDesktop', Object.freeze({
  getAppInfo: () => ipcRenderer.invoke('nextbell:app-info'),
  saveBackup: (payload) => ipcRenderer.invoke('nextbell:save-backup', payload),
}));
