const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("apniStream", {
  listInstalledSoftware: () => ipcRenderer.invoke("software:list"),
  openFolder: (p) => ipcRenderer.invoke("software:openFolder", p),
  pickThumbnail: () => ipcRenderer.invoke("thumbnail:pick"),
  openExternal: (url) => ipcRenderer.invoke("external:open", url),
  checkFfmpeg: () => ipcRenderer.invoke("stream:checkFfmpeg"),
  startStream: (opts) => ipcRenderer.invoke("stream:start", opts),
  stopStream: () => ipcRenderer.invoke("stream:stop"),
  onStreamStatus: (cb) => ipcRenderer.on("stream:status", (_e, data) => cb(data))
});
