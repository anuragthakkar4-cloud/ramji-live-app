const { app, BrowserWindow, ipcMain, dialog, shell } = require("electron");
const path = require("path");
const fs = require("fs");
const { execFile, spawn } = require("child_process");

let mainWindow = null;
let ffmpegProc = null;

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1180,
    height: 760,
    minWidth: 900,
    minHeight: 620,
    title: "Apni Stream (2026 Version)",
    backgroundColor: "#0f0f12",
    icon: path.join(__dirname, "assets", "apni-stream.ico"),
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false
    }
  });
  mainWindow.setMenuBarVisibility(false);
  mainWindow.loadFile(path.join(__dirname, "renderer.html"));
}

app.whenReady().then(() => {
  createWindow();
  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("window-all-closed", () => {
  stopFfmpeg();
  if (process.platform !== "darwin") app.quit();
});

function stopFfmpeg() {
  if (ffmpegProc) {
    try {
      ffmpegProc.stdin.write("q");
    } catch (_) {}
    try {
      ffmpegProc.kill("SIGTERM");
    } catch (_) {}
    ffmpegProc = null;
  }
}

// List ONLY real software installed on this Windows PC/laptop
ipcMain.handle("software:list", async () => {
  if (process.platform !== "win32") {
    return [];
  }
  const psScript = `
    $paths = @(
      'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*',
      'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*',
      'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*'
    )
    $items = Get-ItemProperty $paths -ErrorAction SilentlyContinue |
      Where-Object { $_.DisplayName -and $_.SystemComponent -ne 1 } |
      Select-Object DisplayName, Publisher, DisplayVersion, InstallLocation |
      Sort-Object DisplayName -Unique
    $items | ConvertTo-Json -Compress
  `;
  return new Promise((resolve) => {
    execFile(
      "powershell.exe",
      ["-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", psScript],
      { maxBuffer: 8 * 1024 * 1024, timeout: 15000 },
      (err, stdout) => {
        if (err || !stdout || !stdout.trim()) {
          return resolve([]);
        }
        try {
          const parsed = JSON.parse(stdout);
          const list = Array.isArray(parsed) ? parsed : [parsed];
          resolve(
            list.map((it) => ({
              name: String(it.DisplayName || "").trim(),
              publisher: String(it.Publisher || "").trim(),
              version: String(it.DisplayVersion || "").trim(),
              location: String(it.InstallLocation || "").trim()
            })).filter((it) => it.name.length > 0)
          );
        } catch (_) {
          resolve([]);
        }
      }
    );
  });
});

ipcMain.handle("software:openFolder", async (_evt, folderPath) => {
  if (folderPath && fs.existsSync(folderPath)) {
    await shell.openPath(folderPath);
    return true;
  }
  return false;
});

ipcMain.handle("thumbnail:pick", async () => {
  const result = await dialog.showOpenDialog(mainWindow, {
    title: "Select YouTube Live Thumbnail",
    properties: ["openFile"],
    filters: [{ name: "Images", extensions: ["jpg", "jpeg", "png", "webp"] }]
  });
  if (result.canceled || !result.filePaths.length) return null;
  const filePath = result.filePaths[0];
  const ext = path.extname(filePath).toLowerCase().replace(".", "") || "png";
  const mime = ext === "jpg" ? "jpeg" : ext;
  const base64 = fs.readFileSync(filePath).toString("base64");
  return {
    name: path.basename(filePath),
    path: filePath,
    dataUrl: `data:image/${mime};base64,${base64}`
  };
});

ipcMain.handle("external:open", async (_evt, url) => {
  if (url && (url.startsWith("https://") || url.startsWith("mailto:") || url.startsWith("tel:"))) {
    await shell.openExternal(url);
    return true;
  }
  return false;
});

ipcMain.handle("stream:checkFfmpeg", async () => {
  return new Promise((resolve) => {
    execFile("ffmpeg", ["-version"], { timeout: 4000 }, (err) => {
      resolve(!err);
    });
  });
});

ipcMain.handle("stream:start", async (_evt, { rtmpUrl, videoBitrate = "6000k", fps = 30 }) => {
  if (!rtmpUrl || (!rtmpUrl.startsWith("rtmps://") && !rtmpUrl.startsWith("rtmp://"))) {
    return { ok: false, error: "Enter a valid rtmps:// or rtmp:// URL." };
  }
  stopFfmpeg();
  const args = [
    "-f", "gdigrab",
    "-framerate", String(fps),
    "-i", "desktop",
    "-f", "lavfi",
    "-i", "anullsrc=channel_layout=stereo:sample_rate=44100",
    "-c:v", "libx264",
    "-preset", "veryfast",
    "-b:v", videoBitrate,
    "-maxrate", videoBitrate,
    "-bufsize", "12000k",
    "-pix_fmt", "yuv420p",
    "-g", String(fps * 2),
    "-c:a", "aac",
    "-b:a", "128k",
    "-shortest",
    "-f", "flv",
    rtmpUrl
  ];
  try {
    ffmpegProc = spawn("ffmpeg", args, { windowsHide: true });
    ffmpegProc.on("error", (err) => {
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send("stream:status", {
          live: false,
          message: err.code === "ENOENT"
            ? "FFmpeg not found in PATH. Install FFmpeg to push live desktop video."
            : `Stream error: ${err.message}`
        });
      }
      ffmpegProc = null;
    });
    ffmpegProc.on("close", (code) => {
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send("stream:status", {
          live: false,
          message: `Stream ended (code ${code ?? 0}).`
        });
      }
      ffmpegProc = null;
    });
    return { ok: true, message: "Desktop stream started via FFmpeg." };
  } catch (err) {
    return { ok: false, error: err.message };
  }
});

ipcMain.handle("stream:stop", async () => {
  stopFfmpeg();
  return { ok: true };
});
