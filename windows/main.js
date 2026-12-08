// Groundwork for Windows: one window that shows the Groundwork screens (renderer/groundwork.html).
// Projects are kept by the window's own storage inside the app's data folder, so they survive restarts.
const { app, BrowserWindow, nativeTheme, shell, dialog } = require('electron');
const path = require('path');
const fs = require('fs');

if (!app.requestSingleInstanceLock()) app.quit();

// Same ID as the installer's Start menu and desktop shortcuts, so Windows shows one Groundwork icon
// on the taskbar (pinned or running) and in notifications, not two.
app.setAppUserModelId('com.rheo.groundwork');

const boundsFile = () => path.join(app.getPath('userData'), 'window.json');
function readBounds() {
  try { return JSON.parse(fs.readFileSync(boundsFile(), 'utf8')); } catch { return null; }
}

let win;
function createWindow() {
  const saved = readBounds();
  win = new BrowserWindow({
    width: saved?.width || 1240,
    height: saved?.height || 820,
    x: saved?.x, y: saved?.y,
    minWidth: 380, minHeight: 520,
    title: 'Groundwork',
    icon: path.join(__dirname, 'renderer', 'icon.ico'),
    backgroundColor: nativeTheme.shouldUseDarkColors ? '#111519' : '#EDEEEA',
    autoHideMenuBar: true,
    show: false,
    webPreferences: { contextIsolation: true, sandbox: true, nodeIntegration: false, spellcheck: true }
  });
  win.setMenu(null);
  if (saved?.maximized) win.maximize();
  win.once('ready-to-show', () => win.show());
  win.loadFile(path.join(__dirname, 'renderer', 'groundwork.html'));

  // Stay on the Groundwork page; open any outside link in the normal browser.
  win.webContents.on('will-navigate', (e, url) => {
    if (!url.startsWith('file://')) { e.preventDefault(); shell.openExternal(url); }
  });
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });

  // Word files, progress files and backups: ask where to save, then say so in the app.
  win.webContents.session.on('will-download', (_e, item) => {
    const p = dialog.showSaveDialogSync(win, {
      defaultPath: path.join(app.getPath('documents'), item.getFilename())
    });
    if (!p) { item.cancel(); return; }
    item.setSavePath(p);
    item.once('done', (_ev, state) => {
      const msg = state === 'completed' ? 'Saved to ' + p : 'The file was not saved.';
      win.webContents.executeJavaScript('window.gwNotice&&gwNotice(' + JSON.stringify(msg) + ')').catch(() => {});
    });
  });

  win.on('close', () => {
    try {
      const b = win.getNormalBounds();
      fs.writeFileSync(boundsFile(), JSON.stringify({ ...b, maximized: win.isMaximized() }));
    } catch {}
  });
}

app.on('second-instance', () => {
  if (win) { if (win.isMinimized()) win.restore(); win.focus(); }
});
app.whenReady().then(createWindow);
app.on('window-all-closed', () => app.quit());
