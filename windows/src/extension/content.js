"use strict";

(function () {
  const DARK_STYLE_ID = "veloce-win-forced-dark";
  const COSMETIC_STYLE_ID = "veloce-win-cosmetic-shield";
  const READER_OVERLAY_ID = "veloce-win-reader-overlay";

  let adBlock = true;
  let darkMode = false;
  let annoyances = true;
  let customSelectors = [];
  let allowDomains = new Set();
  let readerFontSize = 19;
  let readerTheme = "dark";
  const translatedNodes = new Map();

  const BASE_ADS = [
    ".adsbygoogle", "ins.adsbygoogle", "[id^='google_ads_iframe']", "[id^='div-gpt-ad']",
    "[data-ad-slot]", ".taboola-container", ".OUTBRAIN", ".mgbox",
    "iframe[src*='doubleclick.net']", "iframe[src*='googlesyndication.com']", ".ad-banner"
  ];
  const COOKIE_NAGS = [
    "#onetrust-banner-sdk", "#onetrust-consent-sdk", "#CybotCookiebotDialog",
    ".qc-cmp2-container", ".fc-consent-root", "[id*='cookie-banner']", "[class*='cookie-banner']"
  ];

  function isWhitelisted() {
    const host = (location.hostname || "").toLowerCase().replace(/^www\./, "");
    if (!host || allowDomains.size === 0) return false;
    if (allowDomains.has(host)) return true;
    const parts = host.split(".");
    for (let i = 1; i < parts.length - 1; i++) {
      if (allowDomains.has(parts.slice(i).join("."))) return true;
    }
    return false;
  }

  function applyCosmetic() {
    const existing = document.getElementById(COSMETIC_STYLE_ID);
    if (!adBlock || isWhitelisted()) {
      if (existing) existing.remove();
      return;
    }
    const selectors = [...BASE_ADS, ...(annoyances ? COOKIE_NAGS : []), ...customSelectors];
    const css = selectors.join(",\n") + " { display: none !important; visibility: hidden !important; }";
    if (existing) {
      existing.textContent = css;
    } else {
      const style = document.createElement("style");
      style.id = COSMETIC_STYLE_ID;
      style.textContent = css;
      (document.head || document.documentElement).appendChild(style);
    }
  }

  function isAlreadyDark() {
    try {
      const cs = document.querySelector('meta[name="color-scheme"]');
      if (cs && cs.content && cs.content.toLowerCase().trim() === "dark") return true;
      if (!document.body) return false;
      const bg = getComputedStyle(document.body).backgroundColor;
      const m = bg && bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
      if (m) {
        const lum = 0.2126 * +m[1] + 0.7152 * +m[2] + 0.0722 * +m[3];
        return lum < 72;
      }
    } catch (_e) {}
    return false;
  }

  function applyDark() {
    const existing = document.getElementById(DARK_STYLE_ID);
    if (!darkMode) {
      if (existing) existing.remove();
      return;
    }
    const inject = () => {
      if (isAlreadyDark() || document.getElementById(DARK_STYLE_ID)) return;
      const style = document.createElement("style");
      style.id = DARK_STYLE_ID;
      style.textContent = `
        html { filter: invert(0.92) hue-rotate(180deg) !important; background: #111318 !important; }
        img, video, picture, canvas, iframe, svg image, [style*="background-image"], #${READER_OVERLAY_ID} {
          filter: invert(1) hue-rotate(180deg) !important;
        }
        #${READER_OVERLAY_ID} img, #${READER_OVERLAY_ID} video { filter: none !important; }
      `;
      (document.head || document.documentElement).appendChild(style);
    };
    if (document.readyState === "loading") window.addEventListener("DOMContentLoaded", inject, { once: true });
    else inject();
  }

  function toggleReader() {
    const existing = document.getElementById(READER_OVERLAY_ID);
    if (existing) {
      existing.remove();
      return { active: false };
    }
    const title = (document.querySelector("h1")?.innerText || document.title || "Modo Lector").trim();
    const candidates = Array.from(document.querySelectorAll("article, main, [role='main'], .post-content, section"));
    let best = document.body;
    let bestScore = 0;
    for (const el of candidates) {
      const score = (el.innerText || "").length + el.querySelectorAll("p").length * 80;
      if (score > bestScore) { bestScore = score; best = el; }
    }
    const blocks = [];
    const seen = new Set();
    for (const n of best.querySelectorAll("h1,h2,h3,p,blockquote,pre,li,img")) {
      if (n.closest("nav,header,footer,aside,form,script,style")) continue;
      if (n.tagName === "IMG") {
        const src = n.currentSrc || n.getAttribute("src");
        if (src && (n.naturalWidth === 0 || n.naturalWidth >= 180)) blocks.push({ tag: "img", src });
        continue;
      }
      const txt = (n.innerText || "").replace(/\s+/g, " ").trim();
      if (txt.length < 24 && !n.tagName.startsWith("H")) continue;
      if (seen.has(txt)) continue;
      seen.add(txt);
      blocks.push({ tag: n.tagName.toLowerCase(), text: txt });
    }

    const overlay = document.createElement("div");
    overlay.id = READER_OVERLAY_ID;
    overlay.style.cssText = "position:fixed;inset:0;z-index:2147483647;overflow-y:auto;padding:28px 24px 80px;font-family:Georgia,serif;line-height:1.75;";

    const applyReaderPalette = () => {
      const pal = {
        dark: { bg: "#0B1120", fg: "#E2E8F0", card: "#1E293B" },
        sepia: { bg: "#F4ECD8", fg: "#3B2F23", card: "#E8DCC2" },
        light: { bg: "#FAFAFA", fg: "#18181B", card: "#E4E4E7" }
      }[readerTheme];
      overlay.style.background = pal.bg;
      overlay.style.color = pal.fg;
      const body = overlay.querySelector(".vr-body");
      if (body) body.style.fontSize = readerFontSize + "px";
      const bar = overlay.querySelector(".vr-bar");
      if (bar) bar.style.background = pal.card;
    };

    const bar = document.createElement("div");
    bar.className = "vr-bar";
    bar.style.cssText = "max-width:740px;margin:0 auto 24px;display:flex;justify-content:space-between;align-items:center;padding:10px 16px;border-radius:14px;font-family:system-ui,sans-serif;";
    const mkBtn = (label, fn) => {
      const b = document.createElement("button");
      b.textContent = label;
      b.style.cssText = "border:none;background:rgba(128,128,128,0.22);color:inherit;padding:6px 12px;border-radius:10px;font-weight:600;cursor:pointer;margin-right:6px;";
      b.onclick = fn;
      return b;
    };
    const left = document.createElement("div");
    left.appendChild(mkBtn("A-", () => { readerFontSize = Math.max(14, readerFontSize - 2); applyReaderPalette(); }));
    left.appendChild(mkBtn("A+", () => { readerFontSize = Math.min(28, readerFontSize + 2); applyReaderPalette(); }));
    left.appendChild(mkBtn("Tema", () => { readerTheme = readerTheme === "dark" ? "sepia" : readerTheme === "sepia" ? "light" : "dark"; applyReaderPalette(); }));
    bar.appendChild(left);
    bar.appendChild(mkBtn("Cerrar Modo Lector", () => overlay.remove()));
    overlay.appendChild(bar);

    const art = document.createElement("article");
    art.style.cssText = "max-width:740px;margin:0 auto;";
    const h1 = document.createElement("h1");
    h1.textContent = title;
    h1.style.cssText = "font-family:system-ui,sans-serif;font-size:32px;line-height:1.25;margin-bottom:20px;";
    art.appendChild(h1);

    const body = document.createElement("div");
    body.className = "vr-body";
    for (const blk of blocks) {
      if (blk.tag === "img") {
        const img = document.createElement("img");
        img.src = blk.src;
        img.style.cssText = "max-width:100%;border-radius:12px;margin:16px 0;display:block;";
        body.appendChild(img);
      } else {
        const el = document.createElement(blk.tag === "li" ? "p" : blk.tag);
        el.textContent = blk.tag === "li" ? "• " + blk.text : blk.text;
        el.style.margin = "0 0 16px 0";
        body.appendChild(el);
      }
    }
    art.appendChild(body);
    overlay.appendChild(art);
    document.documentElement.appendChild(overlay);
    applyReaderPalette();
    return { active: true };
  }

  async function translatePage(targetLang) {
    restoreOriginal();
    const skip = new Set(["SCRIPT", "STYLE", "NOSCRIPT", "CODE", "PRE", "TEXTAREA", "INPUT", "SVG"]);
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        const p = node.parentElement;
        if (!p || skip.has(p.tagName) || p.closest("code,pre,script,style")) return NodeFilter.FILTER_REJECT;
        const txt = (node.nodeValue || "").trim();
        if (txt.length < 3 || /^[\d\s.,:/\-+%$€£]+$/.test(txt)) return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    const segments = [];
    let id = 1;
    let cur;
    while ((cur = walker.nextNode()) && segments.length < 160) {
      const original = cur.nodeValue;
      const trimmed = original.trim();
      if (trimmed.length >= 3) {
        translatedNodes.set(id, { node: cur, original });
        segments.push({ id, text: trimmed.slice(0, 600) });
        id++;
      }
    }
    if (segments.length === 0) return { ok: false, error: "Sin texto traducible" };
    const res = await browser.runtime.sendMessage({ action: "translateSegments", targetLang, segments });
    if (!res || !res.ok || !Array.isArray(res.segments)) return { ok: false, error: "Error de traducción" };
    let count = 0;
    for (const t of res.segments) {
      const rec = translatedNodes.get(t.id);
      if (rec && rec.node && t.text) {
        const lead = /^\s/.test(rec.original) ? " " : "";
        const trail = /\s$/.test(rec.original) ? " " : "";
        rec.node.nodeValue = lead + t.text + trail;
        count++;
      }
    }
    return { ok: true, count };
  }

  function restoreOriginal() {
    for (const [, rec] of translatedNodes.entries()) {
      try { if (rec.node) rec.node.nodeValue = rec.original; } catch (_e) {}
    }
    translatedNodes.clear();
    return { ok: true };
  }

  browser.runtime.onMessage.addListener((msg) => {
    if (!msg) return;
    if (msg.type === "veloceSyncContent") {
      adBlock = msg.adBlock !== false;
      darkMode = !!msg.darkMode;
      annoyances = msg.annoyances !== false;
      customSelectors = msg.customCosmeticSelectors || [];
      allowDomains = new Set((msg.allowDomains || []).map((d) => String(d).toLowerCase()));
      applyCosmetic();
      applyDark();
    } else if (msg.type === "veloceToggleDarkTab") {
      darkMode = !darkMode;
      applyDark();
      return Promise.resolve({ darkMode });
    } else if (msg.type === "veloceToggleReader") {
      return Promise.resolve(toggleReader());
    } else if (msg.type === "veloceTranslate") {
      return translatePage(msg.targetLang || "es");
    } else if (msg.type === "veloceRestoreLang") {
      return Promise.resolve(restoreOriginal());
    }
  });

  browser.runtime.sendMessage({ action: "getState" }).then((res) => {
    if (res && res.contentConfig) {
      adBlock = res.contentConfig.adBlock !== false;
      darkMode = !!res.contentConfig.darkMode;
      annoyances = res.contentConfig.annoyances !== false;
      customSelectors = res.contentConfig.customCosmeticSelectors || [];
      allowDomains = new Set((res.contentConfig.allowDomains || []).map((d) => String(d).toLowerCase()));
      applyCosmetic();
      applyDark();
    }
  }).catch(() => {});
})();
