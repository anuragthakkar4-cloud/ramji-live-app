let state = {
  lang: "en",
  isNewUserMode: false,
  user: null,
  live: false,
  seconds: 0,
  timerId: null,
  software: []
};

const STORAGE_KEY = "apni_stream_state_v2";

function loadSaved() {
  try {
    const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) || "{}");
    if (raw.lang) state.lang = raw.lang;
    if (raw.user) state.user = raw.user;
    if (raw.route) document.getElementById("serverRoute").value = raw.route;
    if (raw.customUrl) document.getElementById("customUrl").value = raw.customUrl;
    if (raw.streamKey) document.getElementById("streamKey").value = raw.streamKey;
    if (raw.bitrate) document.getElementById("streamBitrate").value = raw.bitrate;
    if (raw.fps) document.getElementById("streamFps").value = raw.fps;
    if (raw.ytTitle) document.getElementById("ytTitle").value = raw.ytTitle;
    if (raw.ytDesc) document.getElementById("ytDesc").value = raw.ytDesc;
    if (raw.thumbDataUrl) setThumbPreview(raw.thumbDataUrl);
  } catch (_) {}
  updateRouteVisibility();
  applyLang();
  syncView();
}

function saveSettings() {
  updateRouteVisibility();
  const payload = {
    lang: state.lang,
    user: state.user,
    route: document.getElementById("serverRoute").value,
    customUrl: document.getElementById("customUrl").value,
    streamKey: document.getElementById("streamKey").value,
    bitrate: document.getElementById("streamBitrate").value,
    fps: document.getElementById("streamFps").value,
    ytTitle: document.getElementById("ytTitle").value,
    ytDesc: document.getElementById("ytDesc").value,
    thumbDataUrl: window._thumbDataUrl || ""
  };
  localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
  const saved = document.getElementById("studioSaved");
  if (saved) saved.classList.remove("hidden");
}

function updateRouteVisibility() {
  const isCustom = document.getElementById("serverRoute").value === "custom";
  document.getElementById("customUrlWrap").classList.toggle("hidden", !isCustom);
}

function setLoginMode(isNew) {
  state.isNewUserMode = isNew;
  document.getElementById("tabSignIn").classList.toggle("active", !isNew);
  document.getElementById("tabNewUser").classList.toggle("active", isNew);
  document.getElementById("newUserNameWrap").classList.toggle("hidden", !isNew);
  document.getElementById("loginSubmitBtn").textContent = isNew
    ? (state.lang === "hi" ? "अकाउंट बनाएं और शुरू करें" : "Create Account & Start")
    : (state.lang === "hi" ? "लॉग इन करें" : "Continue to Apni Stream");
}

function submitLogin() {
  const email = document.getElementById("loginEmail").value.trim();
  const errEl = document.getElementById("loginError");
  if (!email.includes("@") || !email.includes(".")) {
    errEl.textContent = state.lang === "hi" ? "कृपया सही Google / YouTube ईमेल दर्ज करें।" : "Enter a valid Google or YouTube email.";
    errEl.classList.remove("hidden");
    return;
  }
  errEl.classList.add("hidden");
  const nameInput = document.getElementById("loginName").value.trim();
  state.user = {
    email,
    name: nameInput || email.split("@")[0],
    isNew: state.isNewUserMode
  };
  saveSettings();
  syncView();
  loadSoftware();
}

function syncView() {
  const signedIn = !!state.user;
  document.getElementById("loginView").classList.toggle("hidden", signedIn);
  document.getElementById("appView").classList.toggle("hidden", !signedIn);
  if (signedIn) {
    const letter = (state.user.email[0] || "A").toUpperCase();
    document.getElementById("profileAvatarBtn").textContent = letter;
    document.getElementById("modalAvatar").textContent = letter;
    document.getElementById("modalName").textContent = state.user.name;
    document.getElementById("modalEmail").textContent = state.user.email;
    document.getElementById("modalBadge").textContent = state.user.isNew ? "New User" : "Signed In";
  }
}

function openProfile() {
  document.getElementById("profileModal").classList.remove("hidden");
}
function closeProfile(evt) {
  if (evt.target.id === "profileModal") {
    document.getElementById("profileModal").classList.add("hidden");
  }
}
function signOut() {
  state.user = null;
  document.getElementById("profileModal").classList.add("hidden");
  saveSettings();
  syncView();
}

function toggleDrawer() {
  document.getElementById("sideDrawer").classList.toggle("hidden");
}

function showPage(id) {
  document.querySelectorAll(".page").forEach((el) => el.classList.remove("active"));
  document.getElementById("page-" + id).classList.add("active");
  document.querySelectorAll(".nav-item").forEach((el) => {
    el.classList.toggle("active", el.getAttribute("data-page") === id);
  });
  document.getElementById("sideDrawer").classList.add("hidden");
  if (id === "software" && state.software.length === 0) loadSoftware();
}

function toggleLang() {
  state.lang = state.lang === "en" ? "hi" : "en";
  applyLang();
  saveSettings();
}

function applyLang() {
  document.documentElement.lang = state.lang;
  const label = state.lang === "en" ? "हिन्दी" : "English";
  document.getElementById("loginLangBtn").textContent = label;
  document.getElementById("appLangBtn").textContent = label;
  document.querySelectorAll("[data-en]").forEach((el) => {
    el.textContent = el.getAttribute("data-" + state.lang);
  });
  setLoginMode(state.isNewUserMode);
}

function setThumbPreview(dataUrl) {
  window._thumbDataUrl = dataUrl;
  const box = document.getElementById("thumbPreview");
  box.innerHTML = `<img src="${dataUrl}" alt="Thumbnail Preview" />`;
}

async function chooseThumbnail() {
  const res = await window.apniStream.pickThumbnail();
  if (res && res.dataUrl) {
    setThumbPreview(res.dataUrl);
    saveSettings();
  }
}

function clearTopic() {
  document.getElementById("ytTitle").value = "";
  document.getElementById("ytDesc").value = "";
  window._thumbDataUrl = "";
  document.getElementById("thumbPreview").innerHTML = `<span class="muted">No thumbnail selected (1280×720 recommended)</span>`;
  saveSettings();
}

async function loadSoftware() {
  const box = document.getElementById("softwareList");
  box.innerHTML = `<p class="muted">Scanning installed software on this PC...</p>`;
  const items = await window.apniStream.listInstalledSoftware();
  state.software = items || [];
  renderSoftware();
}

function renderSoftware() {
  const q = (document.getElementById("softwareSearch").value || "").toLowerCase();
  const filtered = state.software.filter((s) =>
    s.name.toLowerCase().includes(q) || s.publisher.toLowerCase().includes(q)
  );
  const box = document.getElementById("softwareList");
  if (!filtered.length) {
    box.innerHTML = `<p class="muted">No matching software found on this device.</p>`;
    return;
  }
  box.innerHTML = filtered.slice(0, 120).map((s) => `
    <div class="software-item">
      <div>
        <strong>${escapeHtml(s.name)}</strong><br/>
        <small class="muted">${escapeHtml(s.publisher || "Installed")} ${s.version ? "• v" + escapeHtml(s.version) : ""}</small>
      </div>
      ${s.location ? `<button class="ghost-btn" onclick="openAppFolder('${escapeAttr(s.location)}')">Open Folder</button>` : ""}
    </div>
  `).join("");
}

function openAppFolder(loc) {
  window.apniStream.openFolder(loc);
}

function escapeHtml(str) {
  return String(str).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}
function escapeAttr(str) {
  return String(str).replace(/\\/g, "\\\\").replace(/'/g, "\\'");
}

function formatTime(sec) {
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  const pad = (n) => String(n).padStart(2, "0");
  return h > 0 ? `${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`;
}

async function toggleLive() {
  const badge = document.getElementById("streamStatusBadge");
  const msg = document.getElementById("streamStatusMsg");
  const btn = document.getElementById("goLiveBtn");

  if (state.live) {
    await window.apniStream.stopStream();
    setLiveUi(false, "Stream stopped.");
    return;
  }

  const route = document.getElementById("serverRoute").value;
  const customUrl = document.getElementById("customUrl").value.trim().replace(/\/$/, "");
  const key = document.getElementById("streamKey").value.trim();
  const fullUrl = route === "custom" ? (key ? `${customUrl}/${key}` : customUrl) : `${route}/${key}`;

  if (!key && route !== "custom") {
    msg.textContent = "Please enter your YouTube Stream Key first.";
    return;
  }

  const res = await window.apniStream.startStream({
    rtmpUrl: fullUrl,
    videoBitrate: document.getElementById("streamBitrate").value,
    fps: Number(document.getElementById("streamFps").value)
  });

  if (res.ok) {
    setLiveUi(true, res.message);
  } else {
    msg.textContent = res.error || "Unable to start stream.";
    badge.textContent = "ERROR";
    btn.textContent = state.lang === "hi" ? "लाइव शुरू करें" : "Go Live";
  }
}

function setLiveUi(isLive, message) {
  state.live = isLive;
  const badge = document.getElementById("streamStatusBadge");
  const msg = document.getElementById("streamStatusMsg");
  const btn = document.getElementById("goLiveBtn");
  badge.textContent = isLive ? "● LIVE" : "IDLE";
  badge.className = isLive ? "status-live" : "status-idle";
  msg.textContent = message || "";
  btn.textContent = isLive
    ? (state.lang === "hi" ? "स्ट्रीम रोकें" : "Stop Stream")
    : (state.lang === "hi" ? "लाइव शुरू करें" : "Go Live");

  clearInterval(state.timerId);
  if (isLive) {
    state.seconds = 0;
    state.timerId = setInterval(() => {
      state.seconds++;
      document.getElementById("streamTimer").textContent = formatTime(state.seconds);
    }, 1000);
  } else {
    document.getElementById("streamTimer").textContent = "00:00";
  }
}

window.apniStream.onStreamStatus((data) => {
  setLiveUi(!!data.live, data.message);
});

loadSaved();
