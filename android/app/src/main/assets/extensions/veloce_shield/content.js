"use strict";

(function () {
  const DARK_STYLE_ID = "veloce-forced-dark-style";
  const COSMETIC_STYLE_ID = "veloce-cosmetic-adblock-style";
  const READER_OVERLAY_ID = "veloce-reader-overlay";

  let port = null;
  let darkModeEnabled = false;
  let adBlockEnabled = true;
  let annoyancesEnabled = true;
  let customCosmeticSelectors = [];
  let allowDomains = new Set();
  let readerActive = false;
  let readerFontSize = 18;
  let readerTheme = "dark";

  // Live DOM translation state
  const translatedNodes = new Map(); // id -> { node, originalText }

  const BASE_AD_SELECTORS = [
    ".adsbygoogle",
    "ins.adsbygoogle",
    "[id^='google_ads_iframe']",
    "[id^='div-gpt-ad']",
    "[data-ad-slot]",
    "[data-ad-unit]",
    "[data-testid='ad-container']",
    ".taboola-container",
    ".OUTBRAIN",
    ".mgbox",
    "iframe[src*='doubleclick.net']",
    "iframe[src*='googlesyndication.com']",
    ".sponsored-content",
    ".ad-banner",
    ".sticky-ad"
  ];

  const COOKIE_ANNOYANCE_SELECTORS = [
    "#onetrust-banner-sdk",
    "#onetrust-consent-sdk",
    "#CybotCookiebotDialog",
    ".qc-cmp2-container",
    ".fc-consent-root",
    "[id*='cookie-banner']",
    "[class*='cookie-banner']",
    "[id*='cookie-consent']",
    "[class*='cookie-consent']",
    "[aria-label*='cookie' i][role='dialog']"
  ];

  function isCurrentSiteWhitelisted() {
    const host = (location.hostname || "").toLowerCase().replace(/^www\./, "");
    if (!host || allowDomains.size === 0) return false;
    if (allowDomains.has(host)) return true;
    const parts = host.split(".");
    for (let i = 1; i < parts.length - 1; i++) {
      if (allowDomains.has(parts.slice(i).join("."))) return true;
    }
    return false;
  }

  function connectToAndroid() {
    try {
      port = browser.runtime.connectNative("veloce_shield");
      port.onMessage.addListener((msg) => {
        if (!msg) return;
        switch (msg.type) {
          case "syncState":
            darkModeEnabled = !!msg.darkMode;
            adBlockEnabled = msg.adBlock !== false;
            annoyancesEnabled = msg.annoyances !== false;
            if (Array.isArray(msg.customCosmeticSelectors)) {
              customCosmeticSelectors = msg.customCosmeticSelectors;
            }
            if (Array.isArray(msg.allowDomains)) {
              allowDomains = new Set(msg.allowDomains.map((d) => String(d).toLowerCase()));
            }
            applyCosmeticShield(adBlockEnabled);
            applyForcedDark(darkModeEnabled);
            break;
          case "setDarkMode":
            darkModeEnabled = !!msg.enabled;
            applyForcedDark(darkModeEnabled);
            break;
          case "setAdBlock":
            adBlockEnabled = !!msg.enabled;
            applyCosmeticShield(adBlockEnabled);
            break;
          case "setReaderMode":
            if (msg.enabled) openReaderMode();
            else closeReaderMode();
            break;
          case "collectTranslatableText":
            collectAndSendTranslatableText(msg.targetLang || "es");
            break;
          case "applyTranslations":
            applyTranslatedSegments(msg.translations || []);
            break;
          case "restoreOriginalText":
            restoreOriginalPageText();
            break;
          case "extractArticleForTts":
            sendArticleTextForTts();
            break;
        }
      });
      port.postMessage({ type: "contentReady" });
    } catch (_e) {}
  }

  function ensureHead() {
    return document.head || document.documentElement;
  }

  function getActiveCosmeticSelectors() {
    const combined = [...BASE_AD_SELECTORS];
    if (annoyancesEnabled) combined.push(...COOKIE_ANNOYANCE_SELECTORS);
    for (const sel of customCosmeticSelectors) {
      if (sel && typeof sel === "string") combined.push(sel);
    }
    return combined;
  }

  function applyCosmeticShield(enabled) {
    const existing = document.getElementById(COSMETIC_STYLE_ID);
    if (!enabled || isCurrentSiteWhitelisted()) {
      if (existing) existing.remove();
      return;
    }

    const selectors = getActiveCosmeticSelectors();
    const cssText =
      selectors.join(",\n") +
      " { display: none !important; visibility: hidden !important; max-height: 0 !important; overflow: hidden !important; }";

    if (existing) {
      existing.textContent = cssText;
    } else {
      const style = document.createElement("style");
      style.id = COSMETIC_STYLE_ID;
      style.textContent = cssText;
      const target = ensureHead();
      if (target) target.appendChild(style);
    }

    if (document.readyState !== "loading") {
      reportHiddenCosmetics(selectors);
    } else {
      window.addEventListener("DOMContentLoaded", () => reportHiddenCosmetics(selectors), { once: true });
    }
  }

  function reportHiddenCosmetics(selectors) {
    try {
      const count = document.querySelectorAll(selectors.join(",")).length;
      if (count > 0 && port) {
        port.postMessage({ type: "cosmeticHidden", count });
      }
    } catch (_e) {}
  }

  function isAlreadyDarkPage() {
    try {
      const cs = document.querySelector('meta[name="color-scheme"]');
      if (cs && cs.content && cs.content.toLowerCase().trim() === "dark") return true;
      const body = document.body;
      if (!body) return false;
      const bg = getComputedStyle(body).backgroundColor;
      const match = bg && bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/);
      if (match) {
        const alpha = match[4] !== undefined ? parseFloat(match[4]) : 1;
        if (alpha > 0.5) {
          const lum = 0.2126 * +match[1] + 0.7152 * +match[2] + 0.0722 * +match[3];
          return lum < 72;
        }
      }
    } catch (_e) {}
    return false;
  }

  function applyForcedDark(enabled) {
    const existing = document.getElementById(DARK_STYLE_ID);
    if (!enabled) {
      if (existing) existing.remove();
      return;
    }
    const inject = () => {
      if (isAlreadyDarkPage()) return;
      if (document.getElementById(DARK_STYLE_ID)) return;
      const style = document.createElement("style");
      style.id = DARK_STYLE_ID;
      style.textContent = `
        html {
          filter: invert(0.92) hue-rotate(180deg) !important;
          background-color: #111318 !important;
        }
        img, video, picture, canvas, iframe, svg image,
        [style*="background-image"], #${READER_OVERLAY_ID} {
          filter: invert(1) hue-rotate(180deg) !important;
        }
        #${READER_OVERLAY_ID} img, #${READER_OVERLAY_ID} video {
          filter: none !important;
        }
      `;
      const target = ensureHead();
      if (target) target.appendChild(style);
    };

    if (document.readyState === "loading") {
      window.addEventListener("DOMContentLoaded", inject, { once: true });
    } else {
      inject();
    }
  }

  // --- Live In-Page Translation ---
  function collectAndSendTranslatableText(targetLang) {
    if (!document.body || !port) return;
    // Restore previous translation first if switching languages
    if (translatedNodes.size > 0) {
      restoreOriginalPageText(false);
    }

    const skipTags = new Set(["SCRIPT", "STYLE", "NOSCRIPT", "CODE", "PRE", "TEXTAREA", "INPUT", "SVG"]);
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        const parent = node.parentElement;
        if (!parent || skipTags.has(parent.tagName)) return NodeFilter.FILTER_REJECT;
        if (parent.closest("code, pre, script, style, noscript")) return NodeFilter.FILTER_REJECT;
        const text = (node.nodeValue || "").trim();
        if (text.length < 3 || /^[\d\s.,:/\-+%$€£]+$/.test(text)) return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });

    const segments = [];
    let nextId = 1;
    let current;
    while ((current = walker.nextNode()) && segments.length < 150) {
      const original = current.nodeValue;
      const trimmed = original.trim();
      if (trimmed.length >= 3) {
        translatedNodes.set(nextId, { node: current, originalText: original });
        segments.push({ id: nextId, text: trimmed.slice(0, 600) });
        nextId++;
      }
    }

    port.postMessage({
      type: "translatableSegments",
      targetLang,
      segments
    });
  }

  function applyTranslatedSegments(translations) {
    let applied = 0;
    for (const item of translations) {
      const record = translatedNodes.get(item.id);
      if (record && record.node && item.text) {
        const leadingSpace = /^\s/.test(record.originalText) ? " " : "";
        const trailingSpace = /\s$/.test(record.originalText) ? " " : "";
        record.node.nodeValue = leadingSpace + item.text + trailingSpace;
        applied++;
      }
    }
    if (port) {
      port.postMessage({ type: "translationApplied", count: applied });
    }
  }

  function restoreOriginalPageText(notify = true) {
    for (const [, record] of translatedNodes.entries()) {
      try {
        if (record.node) record.node.nodeValue = record.originalText;
      } catch (_e) {}
    }
    translatedNodes.clear();
    if (notify && port) {
      port.postMessage({ type: "translationRestored" });
    }
  }

  // --- Distraction-Free Reader Mode ---
  function extractReadableArticle() {
    const title =
      (document.querySelector("h1") && document.querySelector("h1").innerText.trim()) ||
      document.title ||
      "Modo Lector";

    const candidates = Array.from(
      document.querySelectorAll("article, main, [role='main'], .post-content, .article-body, .entry-content, section")
    );

    let bestNode = null;
    let bestScore = 0;

    for (const el of candidates) {
      const textLen = (el.innerText || "").trim().length;
      const pCount = el.querySelectorAll("p").length;
      const score = textLen + pCount * 80;
      if (score > bestScore) {
        bestScore = score;
        bestNode = el;
      }
    }

    if (!bestNode || bestScore < 200) {
      bestNode = document.body;
    }

    const blocks = [];
    const nodes = bestNode.querySelectorAll("h1, h2, h3, h4, p, blockquote, pre, li, img");
    const seen = new Set();

    for (const node of nodes) {
      if (node.closest("nav, header, footer, aside, form, script, style, .adsbygoogle")) continue;
      if (node.tagName === "IMG") {
        const src = node.currentSrc || node.getAttribute("src");
        if (src && (node.naturalWidth === 0 || node.naturalWidth >= 180)) {
          blocks.push({ tag: "img", src, alt: node.getAttribute("alt") || "" });
        }
        continue;
      }
      const txt = (node.innerText || "").replace(/\s+/g, " ").trim();
      if (txt.length < 24 && !node.tagName.startsWith("H")) continue;
      if (seen.has(txt)) continue;
      seen.add(txt);
      blocks.push({ tag: node.tagName.toLowerCase(), text: txt });
    }

    if (blocks.length === 0) {
      const fallback = (document.body.innerText || "").trim().slice(0, 8000);
      blocks.push({ tag: "p", text: fallback || "No se detectó texto de artículo en esta página." });
    }

    return {
      title,
      host: location.hostname.replace(/^www\./, ""),
      blocks
    };
  }

  function renderReaderTheme(overlay) {
    const palette = {
      dark: { bg: "#0F141B", fg: "#E2E8F0", muted: "#94A3B8", card: "#1E293B" },
      sepia: { bg: "#F4ECD8", fg: "#3B2F23", muted: "#6F5E4D", card: "#E8DCC2" },
      light: { bg: "#FAFAFA", fg: "#18181B", muted: "#52525B", card: "#E4E4E7" }
    }[readerTheme];

    overlay.style.background = palette.bg;
    overlay.style.color = palette.fg;
    const content = overlay.querySelector(".veloce-reader-body");
    if (content) content.style.fontSize = readerFontSize + "px";
    const bar = overlay.querySelector(".veloce-reader-bar");
    if (bar) {
      bar.style.background = palette.card;
      bar.style.color = palette.fg;
    }
    overlay.querySelectorAll(".veloce-reader-meta").forEach((el) => {
      el.style.color = palette.muted;
    });
  }

  function openReaderMode() {
    closeReaderMode(false);
    const article = extractReadableArticle();
    const overlay = document.createElement("div");
    overlay.id = READER_OVERLAY_ID;
    overlay.style.cssText =
      "position:fixed;inset:0;z-index:2147483647;overflow-y:auto;-webkit-overflow-scrolling:touch;" +
      "font-family:Georgia,'Times New Roman',serif;line-height:1.72;padding:20px 20px 96px 20px;";

    const bar = document.createElement("div");
    bar.className = "veloce-reader-bar";
    bar.style.cssText =
      "position:sticky;top:0;display:flex;align-items:center;justify-content:space-between;" +
      "gap:8px;padding:10px 14px;border-radius:16px;margin-bottom:22px;" +
      "font-family:system-ui,-apple-system,sans-serif;font-size:13px;box-shadow:0 4px 16px rgba(0,0,0,0.2);";

    const mkBtn = (label, onClick) => {
      const b = document.createElement("button");
      b.textContent = label;
      b.style.cssText =
        "border:none;background:rgba(128,128,128,0.22);color:inherit;padding:6px 11px;" +
        "border-radius:10px;font-weight:600;font-size:13px;cursor:pointer;";
      b.addEventListener("click", onClick);
      return b;
    };

    const leftControls = document.createElement("div");
    leftControls.style.cssText = "display:flex;gap:6px;align-items:center;";
    leftControls.appendChild(mkBtn("A-", () => {
      readerFontSize = Math.max(14, readerFontSize - 2);
      renderReaderTheme(overlay);
    }));
    leftControls.appendChild(mkBtn("A+", () => {
      readerFontSize = Math.min(28, readerFontSize + 2);
      renderReaderTheme(overlay);
    }));
    leftControls.appendChild(mkBtn("Tema", () => {
      readerTheme = readerTheme === "dark" ? "sepia" : readerTheme === "sepia" ? "light" : "dark";
      renderReaderTheme(overlay);
    }));

    const closeBtn = mkBtn("Cerrar", () => closeReaderMode(true));

    bar.appendChild(leftControls);
    bar.appendChild(closeBtn);
    overlay.appendChild(bar);

    const container = document.createElement("article");
    container.style.cssText = "max-width:680px;margin:0 auto;";

    const h1 = document.createElement("h1");
    h1.textContent = article.title;
    h1.style.cssText =
      "font-family:system-ui,-apple-system,sans-serif;font-size:26px;line-height:1.25;margin:0 0 8px 0;font-weight:700;";
    container.appendChild(h1);

    const meta = document.createElement("div");
    meta.className = "veloce-reader-meta";
    meta.textContent = "Modo Lector • " + article.host;
    meta.style.cssText = "font-family:system-ui,sans-serif;font-size:13px;margin-bottom:24px;";
    container.appendChild(meta);

    const body = document.createElement("div");
    body.className = "veloce-reader-body";

    for (const blk of article.blocks) {
      if (blk.tag === "img") {
        const img = document.createElement("img");
        img.src = blk.src;
        img.alt = blk.alt;
        img.style.cssText = "max-width:100%;height:auto;border-radius:12px;margin:16px 0;display:block;";
        body.appendChild(img);
      } else {
        const el = document.createElement(blk.tag === "li" ? "p" : blk.tag);
        el.textContent = blk.tag === "li" ? "• " + blk.text : blk.text;
        if (blk.tag === "blockquote") {
          el.style.cssText = "border-left:3px solid #38BDF8;padding-left:14px;margin:16px 0;opacity:0.9;font-style:italic;";
        } else if (blk.tag === "pre") {
          el.style.cssText = "overflow-x:auto;padding:12px;border-radius:10px;background:rgba(128,128,128,0.16);font-family:monospace;font-size:14px;";
        } else {
          el.style.margin = "0 0 16px 0";
        }
        body.appendChild(el);
      }
    }

    container.appendChild(body);
    overlay.appendChild(container);
    document.documentElement.appendChild(overlay);
    renderReaderTheme(overlay);

    readerActive = true;
    if (port) {
      try {
        port.postMessage({ type: "readerState", active: true });
      } catch (_e) {}
    }
  }

  function closeReaderMode(notify = true) {
    const existing = document.getElementById(READER_OVERLAY_ID);
    if (existing) existing.remove();
    readerActive = false;
    if (notify && port) {
      try {
        port.postMessage({ type: "readerState", active: false });
      } catch (_e) {}
    }
  }

  function sendArticleTextForTts() {
    if (!port) return;
    try {
      const article = extractReadableArticle();
      const parts = [];
      if (article.title) parts.push(article.title + ".");
      for (const blk of article.blocks) {
        if (blk.text && blk.tag !== "pre") {
          parts.push(blk.text);
        }
      }
      const joined = parts.join(" ").replace(/\s+/g, " ").trim().slice(0, 7500);
      port.postMessage({
        type: "articleTextForTts",
        title: article.title || document.title || "Página actual",
        text: joined
      });
    } catch (_e) {
      port.postMessage({
        type: "articleTextForTts",
        title: document.title || "Página actual",
        text: (document.body && document.body.innerText ? document.body.innerText : "").trim().slice(0, 5000)
      });
    }
  }

  applyCosmeticShield(adBlockEnabled);
  connectToAndroid();
})();
