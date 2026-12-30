"use strict";

const DEFAULT_SETTINGS = {
  layout: "vertical_zen",
  theme: "veloce_dark",
  searchEngine: "duckduckgo",
  adBlockEnabled: true,
  httpsOnlyMode: true,
  blockPopups: true,
  forcedDarkWeb: false,
  clearOnExit: false,
  autoHibernate: false,
  focusModeActive: false,
  focusBlockedDomains: ["tiktok.com", "instagram.com", "facebook.com", "x.com", "twitter.com", "reddit.com", "twitch.tv"],
  enabledFilterPacks: ["ads", "privacy", "annoyances"],
  defaultTranslateLanguage: "es",
  totalBlocked: 0,
  activeWorkspaceId: "personal",
  workspaces: [
    { id: "personal", name: "Personal", color: "#38BDF8", urls: [] },
    { id: "work", name: "Trabajo", color: "#818CF8", urls: [] },
    { id: "study", name: "Estudio", color: "#34D399", urls: [] },
    { id: "media", name: "Ocio", color: "#FB923C", urls: [] }
  ],
  notes: "",
  todos: [],
  quickAccess: [
    { title: "DuckDuckGo", url: "https://duckduckgo.com", badgeColor: "#DE5833" },
    { title: "Wikipedia", url: "https://es.wikipedia.org", badgeColor: "#64748B" },
    { title: "GitHub", url: "https://github.com", badgeColor: "#334155" },
    { title: "YouTube", url: "https://www.youtube.com", badgeColor: "#EF4444" },
    { title: "Reddit", url: "https://www.reddit.com", badgeColor: "#F97316" },
    { title: "Hacker News", url: "https://news.ycombinator.com", badgeColor: "#EA580C" },
    { title: "MDN Docs", url: "https://developer.mozilla.org", badgeColor: "#0EA5E9" },
    { title: "OpenStreetMap", url: "https://www.openstreetmap.org", badgeColor: "#22C55E" }
  ],
  customRules: [],
  account: { isSignedIn: false, email: "", displayName: "", lastSyncedAt: 0 }
};

const THEME_DEFS = {
  veloce_dark: {
    frame: "#0B1120", toolbar: "#0F172A", toolbar_text: "#F1F5F9",
    toolbar_field: "#1E293B", toolbar_field_text: "#F1F5F9",
    tab_background_text: "#94A3B8", tab_selected: "#163A56",
    tab_line: "#38BDF8", sidebar: "#0B1120", sidebar_text: "#F1F5F9",
    popup: "#0F172A", popup_text: "#F1F5F9", popup_border: "#334155"
  },
  veloce_light: {
    frame: "#E2E8F0", toolbar: "#FFFFFF", toolbar_text: "#0F172A",
    toolbar_field: "#F1F5F9", toolbar_field_text: "#0F172A",
    tab_background_text: "#475569", tab_selected: "#E0F2FE",
    tab_line: "#0284C7", sidebar: "#F8FAFC", sidebar_text: "#0F172A",
    popup: "#FFFFFF", popup_text: "#0F172A", popup_border: "#CBD5E1"
  },
  oled_black: {
    frame: "#000000", toolbar: "#08080A", toolbar_text: "#F8FAFC",
    toolbar_field: "#141418", toolbar_field_text: "#F8FAFC",
    tab_background_text: "#94A3B8", tab_selected: "#0C2D48",
    tab_line: "#38BDF8", sidebar: "#000000", sidebar_text: "#F8FAFC",
    popup: "#08080A", popup_text: "#F8FAFC", popup_border: "#202028"
  },
  nord_arctic: {
    frame: "#2E3440", toolbar: "#3B4252", toolbar_text: "#ECEFF4",
    toolbar_field: "#434C5E", toolbar_field_text: "#ECEFF4",
    tab_background_text: "#D8DEE9", tab_selected: "#4C566A",
    tab_line: "#88C0D0", sidebar: "#2E3440", sidebar_text: "#ECEFF4",
    popup: "#3B4252", popup_text: "#ECEFF4", popup_border: "#4C566A"
  },
  cyber_violet: {
    frame: "#120C1F", toolbar: "#1A122B", toolbar_text: "#F5F3FF",
    toolbar_field: "#2B1F44", toolbar_field_text: "#F5F3FF",
    tab_background_text: "#C4B5FD", tab_selected: "#3B1D6B",
    tab_line: "#C084FC", sidebar: "#120C1F", sidebar_text: "#F5F3FF",
    popup: "#1A122B", popup_text: "#F5F3FF", popup_border: "#4C3A70"
  }
};

const PACK_ADS_DOMAINS = new Set([
  "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
  "adservice.google.com", "pagead2.googlesyndication.com", "amazon-adsystem.com", "adnxs.com",
  "adsrvr.org", "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "pubmatic.com",
  "rubiconproject.com", "openx.net", "casalemedia.com", "indexww.com", "smartadserver.com",
  "moatads.com", "doubleverify.com", "adsafeprotected.com", "popads.net", "popcash.net",
  "propellerads.com", "exoclick.com", "mgid.com", "revcontent.com", "adform.net", "adroll.com",
  "teads.tv", "33across.com", "triplelift.com", "mediavine.com", "adthrive.com", "ezoic.net"
]);

const PACK_PRIVACY_DOMAINS = new Set([
  "google-analytics.com", "googletagmanager.com", "scorecardresearch.com", "quantserve.com",
  "hotjar.com", "mixpanel.com", "segment.io", "segment.com", "amplitude.com", "fullstory.com",
  "mouseflow.com", "crazyegg.com", "clarity.ms", "bat.bing.com", "branch.io", "appsflyer.com",
  "adjust.com", "newrelic.com", "bam.nr-data.net", "bugsnag.com", "omtrdc.net", "demdex.net"
]);

const PACK_SOCIAL_DOMAINS = new Set([
  "connect.facebook.net", "pixel.facebook.com", "analytics.tiktok.com", "ads-twitter.com",
  "static.ads-twitter.com", "platform.twitter.com", "platform.linkedin.com", "ct.pinterest.com"
]);

const PACK_ADS_PATTERNS = [/\/pagead\//i, /\/adserver\//i, /\/popunder/i, /\/prebid(\.min)?\.js/i, /\/adsbygoogle\.js/i];
const PACK_PRIVACY_PATTERNS = [/\/fbevents\.js/i, /\/gtag\/js/i, /\/analytics\.js/i];

let state = structuredClone(DEFAULT_SETTINGS);
let tabBlockedCounts = new Map();
let tabLastActive = new Map();
let nativePort = null;
let pendingNativeCalls = new Map();
let callSeq = 1;

let compiledBlockDomains = new Set();
let compiledAllowDomains = new Set();
let compiledUrlPatterns = [];
let compiledCosmeticSelectors = [];

function rebuildCompiledRules() {
  compiledBlockDomains = new Set();
  compiledAllowDomains = new Set();
  compiledUrlPatterns = [];
  compiledCosmeticSelectors = [];
  for (const r of (state.customRules || [])) {
    if (r.enabled === false) continue;
    if (r.ruleType === "BLOCK_DOMAIN") compiledBlockDomains.add(r.value.toLowerCase());
    else if (r.ruleType === "ALLOW_DOMAIN") compiledAllowDomains.add(r.value.toLowerCase());
    else if (r.ruleType === "URL_PATTERN") compiledUrlPatterns.push(r.value.toLowerCase());
    else if (r.ruleType === "COSMETIC_SELECTOR") compiledCosmeticSelectors.push(r.value);
  }
}

function parseEasyListLine(line) {
  const trimmed = (line || "").trim();
  if (!trimmed || trimmed.startsWith("!") || trimmed.startsWith("[Adblock") || (trimmed.startsWith("#") && !trimmed.startsWith("##"))) {
    return null;
  }
  if (trimmed.startsWith("##")) {
    const sel = trimmed.slice(2).trim();
    if (!sel || sel.length > 180) return null;
    return { rawRule: trimmed, ruleType: "COSMETIC_SELECTOR", value: sel, source: "Manual", enabled: true, createdAt: Date.now() };
  }
  if (trimmed.includes("##") || trimmed.includes("#@#")) return null;

  const cleanDomain = (raw) => {
    const d = raw.replace(/^https?:\/\//i, "").replace(/^www\./i, "").split(/[/?^*]/)[0].trim().toLowerCase();
    return /^[a-z0-9.-]+\.[a-z]{2,}$/.test(d) ? d : null;
  };

  if (trimmed.startsWith("@@")) {
    const body = trimmed.slice(2).replace(/^\|\|/, "").split("$")[0];
    const dom = cleanDomain(body);
    return dom ? { rawRule: trimmed, ruleType: "ALLOW_DOMAIN", value: dom, source: "Lista blanca", enabled: true, createdAt: Date.now() } : null;
  }
  if (trimmed.startsWith("||")) {
    const body = trimmed.slice(2).split("$")[0];
    const dom = cleanDomain(body);
    return dom ? { rawRule: trimmed, ruleType: "BLOCK_DOMAIN", value: dom, source: "Manual", enabled: true, createdAt: Date.now() } : null;
  }
  const base = trimmed.split("$")[0];
  if (!base.includes(" ") && !base.startsWith("/")) {
    const dom = cleanDomain(base);
    if (dom) return { rawRule: trimmed, ruleType: "BLOCK_DOMAIN", value: dom, source: "Manual", enabled: true, createdAt: Date.now() };
  }
  if (base.startsWith("/") && base.length >= 4 && !base.includes(" ")) {
    return { rawRule: trimmed, ruleType: "URL_PATTERN", value: base.toLowerCase(), source: "Manual", enabled: true, createdAt: Date.now() };
  }
  return null;
}

function connectNativeHost() {
  try {
    nativePort = browser.runtime.connectNative("veloce_desktop");
    nativePort.onMessage.addListener((msg) => {
      if (!msg) return;
      if (msg.type === "syncMerged" && msg.mergedData) {
        applyCloudMergedData(msg.mergedData);
        return;
      }
      if (msg.id && pendingNativeCalls.has(msg.id)) {
        const resolver = pendingNativeCalls.get(msg.id);
        pendingNativeCalls.delete(msg.id);
        resolver(msg);
      }
    });
    nativePort.onDisconnect.addListener(() => { nativePort = null; });
  } catch (_e) {
    nativePort = null;
  }
}

function sendNative(action, payload = {}) {
  return new Promise((resolve) => {
    if (!nativePort) connectNativeHost();
    if (!nativePort) {
      resolve({ ok: false, error: "Host nativo no conectado" });
      return;
    }
    const id = String(callSeq++);
    const timer = setTimeout(() => {
      if (pendingNativeCalls.has(id)) {
        pendingNativeCalls.delete(id);
        resolve({ ok: false, error: "Timeout del host nativo" });
      }
    }, 15000);
    pendingNativeCalls.set(id, (resp) => { clearTimeout(timer); resolve(resp); });
    try {
      nativePort.postMessage({ id, action, ...payload });
    } catch (e) {
      clearTimeout(timer);
      pendingNativeCalls.delete(id);
      resolve({ ok: false, error: String(e) });
    }
  });
}

async function applyLiveTheme(themeId) {
  const colors = THEME_DEFS[themeId] || THEME_DEFS.veloce_dark;
  try { await browser.theme.update({ colors }); } catch (_e) {}
}

async function saveState() {
  rebuildCompiledRules();
  await browser.storage.local.set({ veloceState: state });
  broadcastContentConfig();
}

async function loadState() {
  const stored = await browser.storage.local.get("veloceState");
  if (stored && stored.veloceState) {
    state = { ...DEFAULT_SETTINGS, ...stored.veloceState };
    if (!Array.isArray(state.workspaces) || state.workspaces.length === 0) {
      state.workspaces = structuredClone(DEFAULT_SETTINGS.workspaces);
    }
  }
  rebuildCompiledRules();
  await applyLiveTheme(state.theme);
}

function extractHost(rawUrl) {
  try { return new URL(rawUrl).hostname.toLowerCase().replace(/^www\./, ""); } catch (_e) { return ""; }
}

function domainInSet(host, set) {
  if (!host || set.size === 0) return false;
  if (set.has(host)) return true;
  const parts = host.split(".");
  for (let i = 1; i < parts.length - 1; i++) {
    if (set.has(parts.slice(i).join("."))) return true;
  }
  return false;
}

function shouldBlock(details) {
  const pageHost = extractHost(details.documentUrl || details.originUrl);
  if (pageHost && domainInSet(pageHost, compiledAllowDomains)) return false;

  const host = extractHost(details.url);
  if (!host || domainInSet(host, compiledAllowDomains)) return false;

  if (domainInSet(host, compiledBlockDomains)) return true;
  const packs = new Set(state.enabledFilterPacks || []);
  if (packs.has("ads") && domainInSet(host, PACK_ADS_DOMAINS)) return true;
  if (packs.has("privacy") && domainInSet(host, PACK_PRIVACY_DOMAINS)) return true;
  if (packs.has("social") && domainInSet(host, PACK_SOCIAL_DOMAINS)) return true;

  const lowUrl = details.url.toLowerCase();
  for (const pat of compiledUrlPatterns) {
    if (pat && lowUrl.includes(pat)) return true;
  }
  if (packs.has("ads") && PACK_ADS_PATTERNS.some((rx) => rx.test(details.url))) return true;
  if (packs.has("privacy") && PACK_PRIVACY_PATTERNS.some((rx) => rx.test(details.url))) return true;
  return false;
}

// Focus Mode main_frame redirect + AdBlock subresource blocking
browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (details.type === "main_frame") {
      if (state.focusModeActive) {
        const host = extractHost(details.url);
        const focusSet = new Set((state.focusBlockedDomains || []).map((d) => d.toLowerCase()));
        if (host && domainInSet(host, focusSet)) {
          const target = browser.runtime.getURL(`focus.html?site=${encodeURIComponent(host)}&orig=${encodeURIComponent(details.url)}`);
          return { redirectUrl: target };
        }
      }
      return {};
    }

    if (!state.adBlockEnabled) return {};
    if (shouldBlock(details)) {
      if (details.tabId >= 0) {
        const next = (tabBlockedCounts.get(details.tabId) || 0) + 1;
        tabBlockedCounts.set(details.tabId, next);
        browser.browserAction.setBadgeText({ tabId: details.tabId, text: String(next) });
        browser.browserAction.setBadgeBackgroundColor({ tabId: details.tabId, color: "#0284C7" });
      }
      state.totalBlocked = (state.totalBlocked || 0) + 1;
      return { cancel: true };
    }
    return {};
  },
  {
    urls: ["<all_urls>"],
    types: ["main_frame", "script", "image", "xmlhttprequest", "sub_frame", "beacon", "ping", "object", "media", "other"]
  },
  ["blocking"]
);

browser.tabs.onActivated.addListener(({ tabId }) => {
  tabLastActive.set(tabId, Date.now());
});

browser.tabs.onUpdated.addListener((tabId, changeInfo) => {
  if (changeInfo.status === "loading") {
    tabBlockedCounts.set(tabId, 0);
    browser.browserAction.setBadgeText({ tabId, text: "" });
  }
});

browser.tabs.onRemoved.addListener((tabId) => {
  tabBlockedCounts.delete(tabId);
  tabLastActive.delete(tabId);
});

// Optional Auto-Hibernate RAM Saver every 5 minutes
setInterval(async () => {
  if (!state.autoHibernate) return;
  const now = Date.now();
  const tabs = await browser.tabs.query({ active: false, pinned: false, audible: false, discarded: false });
  const toDiscard = tabs
    .filter((t) => now - (tabLastActive.get(t.id) || 0) > 20 * 60 * 1000)
    .map((t) => t.id);
  if (toDiscard.length > 0) {
    try { await browser.tabs.discard(toDiscard); } catch (_e) {}
  }
}, 5 * 60 * 1000);

async function hibernateInactiveTabs() {
  const tabs = await browser.tabs.query({ active: false, pinned: false, audible: false, discarded: false });
  const ids = tabs.filter((t) => t.url && /^https?:\/\//i.test(t.url)).map((t) => t.id);
  if (ids.length === 0) return 0;
  try {
    await browser.tabs.discard(ids);
    return ids.length;
  } catch (_e) {
    return 0;
  }
}

async function captureCurrentTabScreenshot() {
  const dataUrl = await browser.tabs.captureVisibleTab(null, { format: "png" });
  const d = new Date();
  const stamp = `${d.getFullYear()}${String(d.getMonth() + 1).padStart(2, "0")}${String(d.getDate()).padStart(2, "0")}-${String(d.getHours()).padStart(2, "0")}${String(d.getMinutes()).padStart(2, "0")}`;
  await browser.downloads.download({
    url: dataUrl,
    filename: `Veloce-Captura-${stamp}.png`,
    saveAs: false
  });
  return `Veloce-Captura-${stamp}.png`;
}

async function switchWorkspace(targetId) {
  if (targetId === state.activeWorkspaceId) return state;
  const currentWs = state.workspaces.find((w) => w.id === state.activeWorkspaceId);
  const targetWs = state.workspaces.find((w) => w.id === targetId);
  if (!targetWs) return state;

  const currentTabs = await browser.tabs.query({ currentWindow: true, pinned: false });
  if (currentWs) {
    currentWs.urls = currentTabs
      .map((t) => t.url)
      .filter((u) => u && /^https?:\/\//i.test(u));
  }

  const urlsToOpen = (targetWs.urls || []).filter((u) => /^https?:\/\//i.test(u));
  const createdIds = [];
  if (urlsToOpen.length > 0) {
    for (let i = 0; i < urlsToOpen.length; i++) {
      const created = await browser.tabs.create({ url: urlsToOpen[i], active: i === 0 });
      createdIds.push(created.id);
    }
  } else {
    const created = await browser.tabs.create({ url: browser.runtime.getURL("newtab.html"), active: true });
    createdIds.push(created.id);
  }

  const oldIds = currentTabs.map((t) => t.id).filter((id) => !createdIds.includes(id));
  if (oldIds.length > 0) {
    await browser.tabs.remove(oldIds);
  }

  state.activeWorkspaceId = targetId;
  await saveState();
  return state;
}

async function broadcastContentConfig() {
  const tabs = await browser.tabs.query({});
  const payload = {
    type: "veloceSyncContent",
    adBlock: state.adBlockEnabled,
    darkMode: state.forcedDarkWeb,
    annoyances: (state.enabledFilterPacks || []).includes("annoyances"),
    customCosmeticSelectors: compiledCosmeticSelectors,
    allowDomains: Array.from(compiledAllowDomains)
  };
  for (const t of tabs) {
    if (t.id >= 0) browser.tabs.sendMessage(t.id, payload).catch(() => {});
  }
}

async function openSplitView() {
  const currentWin = await browser.windows.getCurrent({ populate: true });
  const screenW = Math.max(1024, (window.screen && window.screen.availWidth) || 1440);
  const screenH = Math.max(700, (window.screen && window.screen.availHeight) || 900);
  const halfW = Math.floor(screenW / 2);

  await browser.windows.update(currentWin.id, { state: "normal", left: 0, top: 0, width: halfW, height: screenH });
  await browser.windows.create({ left: halfW, top: 0, width: halfW, height: screenH, url: browser.runtime.getURL("newtab.html") });
}

async function burnAllData() {
  await browser.browsingData.remove(
    {},
    { cache: true, cookies: true, formData: true, history: true, localStorage: true, indexedDB: true, serviceWorkers: true }
  );
  const tabs = await browser.tabs.query({});
  const fresh = await browser.tabs.create({ url: browser.runtime.getURL("newtab.html") });
  const toClose = tabs.filter((t) => t.id !== fresh.id).map((t) => t.id);
  if (toClose.length > 0) await browser.tabs.remove(toClose);
}

async function collectSyncSnapshot() {
  const bookmarks = [];
  const walk = (nodes) => {
    for (const n of nodes) {
      if (n.url && /^https?:\/\//i.test(n.url)) {
        bookmarks.push({ url: n.url, title: n.title || n.url, folder: "General", createdAt: n.dateAdded || Date.now() });
      }
      if (n.children) walk(n.children);
    }
  };
  try { walk(await browser.bookmarks.getTree()); } catch (_e) {}

  let historyItems = [];
  try {
    const rawHist = await browser.history.search({ text: "", maxResults: 120, startTime: 0 });
    historyItems = rawHist
      .filter((h) => h.url && /^https?:\/\//i.test(h.url))
      .map((h) => ({ url: h.url, title: h.title || h.url, visitedAt: Math.floor(h.lastVisitTime || Date.now()) }));
  } catch (_e) {}

  return {
    settings: {
      searchEngine: state.searchEngine,
      adBlockEnabled: state.adBlockEnabled,
      httpsOnlyMode: state.httpsOnlyMode,
      blockPopups: state.blockPopups,
      forcedDarkWeb: state.forcedDarkWeb,
      clearOnExit: state.clearOnExit,
      biometricIncognitoLock: false,
      dynamicColors: true,
      themeMode: state.theme === "veloce_light" ? "light" : "dark",
      enabledFilterPacks: state.enabledFilterPacks,
      defaultTranslateLanguage: state.defaultTranslateLanguage
    },
    bookmarks: bookmarks.slice(0, 200),
    history: historyItems,
    quickAccess: (state.quickAccess || []).map((q, idx) => ({
      title: q.title,
      url: q.url,
      badgeColor: parseInt(String(q.badgeColor || "#38BDF8").replace("#", "0xFF"), 16) || 0xFF38BDF8,
      position: idx
    })),
    filterRules: state.customRules || []
  };
}

async function applyCloudMergedData(merged) {
  if (!merged) return;
  if (merged.account) state.account = { ...merged.account, lastSyncedAt: Date.now() };
  if (merged.settings) {
    const s = merged.settings;
    if (s.searchEngine) state.searchEngine = s.searchEngine;
    if (typeof s.adBlockEnabled === "boolean") state.adBlockEnabled = s.adBlockEnabled;
    if (typeof s.httpsOnlyMode === "boolean") state.httpsOnlyMode = s.httpsOnlyMode;
    if (typeof s.blockPopups === "boolean") state.blockPopups = s.blockPopups;
    if (typeof s.forcedDarkWeb === "boolean") state.forcedDarkWeb = s.forcedDarkWeb;
    if (Array.isArray(s.enabledFilterPacks)) state.enabledFilterPacks = s.enabledFilterPacks;
    if (s.defaultTranslateLanguage) state.defaultTranslateLanguage = s.defaultTranslateLanguage;
  }
  if (Array.isArray(merged.quickAccess) && merged.quickAccess.length > 0) {
    const seen = new Set((state.quickAccess || []).map((q) => q.url));
    for (const q of merged.quickAccess) {
      if (q.url && !seen.has(q.url)) {
        seen.add(q.url);
        const hex = "#" + ((q.badgeColor || 0x38BDF8) & 0xFFFFFF).toString(16).padStart(6, "0");
        state.quickAccess.push({ title: q.title || q.url, url: q.url, badgeColor: hex });
      }
    }
  }
  if (Array.isArray(merged.filterRules)) {
    const seen = new Set((state.customRules || []).map((r) => r.rawRule));
    for (const r of merged.filterRules) {
      if (r.rawRule && !seen.has(r.rawRule)) {
        seen.add(r.rawRule);
        state.customRules.push(r);
      }
    }
  }
  if (Array.isArray(merged.bookmarks)) {
    try {
      const existing = await browser.bookmarks.search({});
      const existingUrls = new Set(existing.map((b) => b.url).filter(Boolean));
      for (const bm of merged.bookmarks) {
        if (bm.url && !existingUrls.has(bm.url)) {
          existingUrls.add(bm.url);
          await browser.bookmarks.create({ title: bm.title || bm.url, url: bm.url });
        }
      }
    } catch (_e) {}
  }
  await saveState();
}

browser.commands.onCommand.addListener(async (command) => {
  if (command === "toggle-split-view") await openSplitView();
  else if (command === "hibernate-tabs") await hibernateInactiveTabs();
  else if (command === "capture-screenshot") {
    try { await captureCurrentTabScreenshot(); } catch (_e) {}
  }
});

browser.runtime.onMessage.addListener(async (msg, sender) => {
  if (!msg || !msg.action) return;

  switch (msg.action) {
    case "getState": {
      const tabId = msg.tabId ?? sender?.tab?.id;
      return {
        state,
        blockedOnTab: tabId != null ? (tabBlockedCounts.get(tabId) || 0) : 0,
        contentConfig: {
          adBlock: state.adBlockEnabled,
          darkMode: state.forcedDarkWeb,
          annoyances: (state.enabledFilterPacks || []).includes("annoyances"),
          customCosmeticSelectors: compiledCosmeticSelectors,
          allowDomains: Array.from(compiledAllowDomains)
        }
      };
    }

    case "setAppearance": {
      let layoutChanged = false;
      if (msg.layout && msg.layout !== state.layout) {
        state.layout = msg.layout;
        layoutChanged = true;
      }
      if (msg.theme) {
        state.theme = msg.theme;
        await applyLiveTheme(state.theme);
      }
      if (typeof msg.httpsOnly === "boolean") state.httpsOnlyMode = msg.httpsOnly;
      await saveState();
      const nativeRes = await sendNative("setAppearance", {
        layout: state.layout,
        theme: state.theme,
        httpsOnly: state.httpsOnlyMode,
        strictPrivacy: true
      });
      return { ok: true, layoutChanged, nativeOk: !!nativeRes.ok, state };
    }

    case "updateSettings": {
      Object.assign(state, msg.patch || {});
      await saveState();
      if (typeof msg.patch?.httpsOnlyMode === "boolean") {
        await sendNative("setAppearance", { httpsOnly: state.httpsOnlyMode });
      }
      return { ok: true, state };
    }

    case "setFocusMode": {
      state.focusModeActive = !!msg.enabled;
      await saveState();
      return { ok: true, state };
    }

    case "switchWorkspace": {
      const next = await switchWorkspace(msg.workspaceId);
      return { ok: true, state: next };
    }

    case "createWorkspace": {
      const name = (msg.name || "").trim();
      if (!name) return { ok: false };
      const colors = ["#38BDF8", "#818CF8", "#34D399", "#FB923C", "#F472B6", "#A78BFA"];
      const id = "ws_" + Date.now();
      state.workspaces.push({ id, name, color: colors[state.workspaces.length % colors.length], urls: [] });
      await saveState();
      return { ok: true, state };
    }

    case "hibernateTabs": {
      const count = await hibernateInactiveTabs();
      return { ok: true, count };
    }

    case "getAudibleTabs": {
      const tabs = await browser.tabs.query({});
      const audible = tabs
        .filter((t) => t.audible || (t.mutedInfo && t.mutedInfo.muted))
        .map((t) => ({ id: t.id, title: t.title || t.url, muted: !!(t.mutedInfo && t.mutedInfo.muted), audible: !!t.audible }));
      return { ok: true, tabs: audible };
    }

    case "toggleMuteTab": {
      const tab = await browser.tabs.get(msg.tabId);
      const nextMuted = !(tab.mutedInfo && tab.mutedInfo.muted);
      await browser.tabs.update(msg.tabId, { muted: nextMuted });
      return { ok: true, muted: nextMuted };
    }

    case "muteAllAudible": {
      const tabs = await browser.tabs.query({ audible: true });
      for (const t of tabs) await browser.tabs.update(t.id, { muted: true });
      return { ok: true, count: tabs.length };
    }

    case "captureScreenshot": {
      try {
        const filename = await captureCurrentTabScreenshot();
        return { ok: true, filename };
      } catch (e) {
        return { ok: false, error: String(e) };
      }
    }

    case "toggleSiteWhitelist": {
      const host = extractHost(msg.url);
      if (!host) return { ok: false };
      const idx = state.customRules.findIndex((r) => r.ruleType === "ALLOW_DOMAIN" && r.value === host);
      if (idx >= 0) state.customRules.splice(idx, 1);
      else state.customRules.unshift({ rawRule: `@@||${host}^`, ruleType: "ALLOW_DOMAIN", value: host, source: "Lista blanca", enabled: true, createdAt: Date.now() });
      await saveState();
      return { ok: true, whitelisted: idx < 0, state };
    }

    case "addFilterRule": {
      const parsed = parseEasyListLine(msg.rawRule);
      if (!parsed) return { ok: false, error: "Formato inválido (ej: ||ads.sitio.com^ o ##.banner)" };
      if (!state.customRules.some((r) => r.rawRule === parsed.rawRule)) {
        state.customRules.unshift(parsed);
        await saveState();
      }
      return { ok: true, rule: parsed, state };
    }

    case "importFilterUrl": {
      const res = await sendNative("fetchFilterList", { url: msg.url });
      if (!res.ok || !res.text) return { ok: false, error: res.error || "No se pudo descargar la lista" };
      let added = 0;
      const seen = new Set(state.customRules.map((r) => r.rawRule));
      for (const line of res.text.split(/\r?\n/)) {
        if (added >= 300) break;
        const parsed = parseEasyListLine(line);
        if (parsed && !seen.has(parsed.rawRule)) {
          parsed.source = extractHost(msg.url) || "Importada";
          seen.add(parsed.rawRule);
          state.customRules.push(parsed);
          added++;
        }
      }
      await saveState();
      return { ok: true, added, state };
    }

    case "deleteFilterRule": {
      state.customRules = state.customRules.filter((r) => r.rawRule !== msg.rawRule);
      await saveState();
      return { ok: true, state };
    }

    case "addQuickAccess": {
      const url = /^https?:\/\//i.test(msg.url) ? msg.url : `https://${msg.url}`;
      const palette = ["#38BDF8", "#818CF8", "#34D399", "#FB923C", "#F472B6", "#A78BFA"];
      const color = palette[state.quickAccess.length % palette.length];
      state.quickAccess.push({ title: (msg.title || extractHost(url)).trim(), url, badgeColor: color });
      await saveState();
      return { ok: true, state };
    }

    case "removeQuickAccess": {
      state.quickAccess = state.quickAccess.filter((q) => q.url !== msg.url);
      await saveState();
      return { ok: true, state };
    }

    case "openSplitView": {
      await openSplitView();
      return { ok: true };
    }

    case "openPrivateWindow": {
      await browser.windows.create({ incognito: true });
      return { ok: true };
    }

    case "burnAllData": {
      await burnAllData();
      return { ok: true };
    }

    case "translateSegments": {
      return await sendNative("translate", { targetLang: msg.targetLang || "es", segments: msg.segments || [] });
    }

    case "openSyncPortal": {
      const snapshot = await collectSyncSnapshot();
      const res = await sendNative("openSyncPortal", { snapshot });
      if (res.ok && res.url) {
        await browser.tabs.create({ url: res.url });
        return { ok: true, url: res.url };
      }
      return { ok: false, error: res.error || "Ejecuta Veloce desde VeloceBrowser.exe para usar Google Sync" };
    }
  }
});

connectNativeHost();
loadState();
