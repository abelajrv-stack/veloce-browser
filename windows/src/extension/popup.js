"use strict";

const LAYOUTS = [
  { id: "vertical_zen", label: "Vertical / Zen" },
  { id: "classic", label: "Clásico" },
  { id: "bottom_bar", label: "Barra Inferior" },
  { id: "minimal_float", label: "Minimalista" },
  { id: "compact_oneline", label: "Compacto 1 Línea" }
];

const THEMES = [
  { id: "veloce_dark", label: "Veloce Oscuro" },
  { id: "veloce_light", label: "Claro" },
  { id: "oled_black", label: "OLED Negro" },
  { id: "nord_arctic", label: "Nord Ártico" },
  { id: "cyber_violet", label: "Violeta Cyber" }
];

let activeTab = null;
let state = null;

function setMsg(text) {
  document.getElementById("popupMsg").textContent = text;
}

document.querySelectorAll(".tab-btn").forEach((btn) => {
  btn.onclick = () => {
    document.querySelectorAll(".tab-btn").forEach((b) => b.classList.remove("active"));
    document.querySelectorAll(".pane").forEach((p) => p.classList.remove("active"));
    btn.classList.add("active");
    document.getElementById("pane-" + btn.dataset.pane).classList.add("active");
  };
});

function renderPopup(st, blockedOnTab) {
  state = st;
  document.body.dataset.theme = st.theme || "veloce_dark";
  document.getElementById("tabBadge").textContent = `${blockedOnTab} bloq.`;
  document.getElementById("chkAdBlock").checked = !!st.adBlockEnabled;
  document.getElementById("chkHttps").checked = !!st.httpsOnlyMode;
  document.getElementById("chkFocusPopup").checked = !!st.focusModeActive;
  document.getElementById("chkAutoHibernate").checked = !!st.autoHibernate;
  document.getElementById("langSelect").value = st.defaultTranslateLanguage || "es";

  const host = activeTab && activeTab.url ? (() => {
    try { return new URL(activeTab.url).hostname.replace(/^www\./, ""); } catch (_e) { return ""; }
  })() : "";
  document.getElementById("hostLabel").textContent = host || "Motor Gecko • 0% Chromium";
  document.getElementById("chkWhitelist").checked = !!(host && (st.customRules || []).some((r) => r.ruleType === "ALLOW_DOMAIN" && r.value === host));

  document.querySelectorAll("[data-pack]").forEach((el) => {
    el.checked = (st.enabledFilterPacks || []).includes(el.dataset.pack);
  });

  const list = document.getElementById("ruleList");
  list.innerHTML = "";
  for (const r of (st.customRules || []).slice(0, 30)) {
    const div = document.createElement("div");
    div.className = "rule-item";
    div.innerHTML = `<span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:280px">${r.rawRule}</span>`;
    const del = document.createElement("button");
    del.textContent = "×";
    del.style.cssText = "border:none;background:transparent;color:var(--danger);cursor:pointer;font-weight:700;";
    del.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "deleteFilterRule", rawRule: r.rawRule });
      if (res && res.state) renderPopup(res.state, blockedOnTab);
    };
    div.appendChild(del);
    list.appendChild(div);
  }

  const layBox = document.getElementById("popupLayouts");
  layBox.innerHTML = "";
  for (const l of LAYOUTS) {
    const b = document.createElement("button");
    b.className = "btn" + (st.layout === l.id ? " primary" : "");
    b.textContent = l.label;
    b.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "setAppearance", layout: l.id });
      if (res && res.state) {
        renderPopup(res.state, blockedOnTab);
        setMsg(`Diseño "${l.label}" guardado. Reinicia Veloce para aplicarlo.`);
      }
    };
    layBox.appendChild(b);
  }

  const thBox = document.getElementById("popupThemes");
  thBox.innerHTML = "";
  for (const t of THEMES) {
    const b = document.createElement("button");
    b.className = "btn" + (st.theme === t.id ? " primary" : "");
    b.textContent = t.label;
    b.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "setAppearance", theme: t.id });
      if (res && res.state) {
        renderPopup(res.state, blockedOnTab);
        setMsg(`Tema "${t.label}" aplicado al instante.`);
      }
    };
    thBox.appendChild(b);
  }

  if (st.account && st.account.isSignedIn) {
    document.getElementById("syncTitle").textContent = st.account.displayName || st.account.email;
    document.getElementById("syncDesc").textContent = `Conectado (${st.account.email}). Toca abajo para sincronizar ahora con Veloce Android.`;
  }
}

document.getElementById("chkAdBlock").onchange = async (e) => {
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { adBlockEnabled: e.target.checked } });
  setMsg(e.target.checked ? "Bloqueador activado" : "Bloqueador pausado");
};

document.getElementById("chkHttps").onchange = async (e) => {
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { httpsOnlyMode: e.target.checked } });
  setMsg(e.target.checked ? "HTTPS-Only activado" : "HTTPS-Only desactivado");
};

document.getElementById("chkFocusPopup").onchange = async (e) => {
  await browser.runtime.sendMessage({ action: "setFocusMode", enabled: e.target.checked });
  setMsg(e.target.checked ? "Modo Concentración activado" : "Modo Concentración desactivado");
};

document.getElementById("chkAutoHibernate").onchange = async (e) => {
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { autoHibernate: e.target.checked } });
  setMsg(e.target.checked ? "Auto-hibernación de RAM activada" : "Auto-hibernación desactivada");
};

document.getElementById("chkWhitelist").onchange = async () => {
  if (!activeTab || !activeTab.url) return;
  const res = await browser.runtime.sendMessage({ action: "toggleSiteWhitelist", url: activeTab.url });
  if (res && res.state) {
    renderPopup(res.state, 0);
    setMsg(res.whitelisted ? "Sitio añadido a lista blanca" : "Escudo reactivado en este sitio");
  }
};

document.querySelectorAll("[data-pack]").forEach((el) => {
  el.onchange = async () => {
    const packs = Array.from(document.querySelectorAll("[data-pack]:checked")).map((c) => c.dataset.pack);
    await browser.runtime.sendMessage({ action: "updateSettings", patch: { enabledFilterPacks: packs } });
    setMsg("Paquetes de filtro actualizados");
  };
});

document.getElementById("btnAddRule").onclick = async () => {
  const inp = document.getElementById("ruleInput");
  if (!inp.value.trim()) return;
  const res = await browser.runtime.sendMessage({ action: "addFilterRule", rawRule: inp.value.trim() });
  if (res && res.ok) { inp.value = ""; renderPopup(res.state, 0); setMsg("Regla añadida"); }
  else setMsg(res?.error || "Regla no válida");
};

document.getElementById("btnImportUrl").onclick = async () => {
  const inp = document.getElementById("urlImportInput");
  if (!inp.value.trim()) return;
  setMsg("Importando lista...");
  const res = await browser.runtime.sendMessage({ action: "importFilterUrl", url: inp.value.trim() });
  if (res && res.ok) { inp.value = ""; renderPopup(res.state, 0); setMsg(`Importadas ${res.added} reglas`); }
  else setMsg(res?.error || "Error al importar");
};

document.getElementById("btnDarkTab").onclick = async () => {
  if (!activeTab) return;
  const res = await browser.tabs.sendMessage(activeTab.id, { type: "veloceToggleDarkTab" }).catch(() => null);
  setMsg(res?.darkMode ? "Modo oscuro activado en esta pestaña" : "Modo oscuro desactivado");
};

document.getElementById("btnReaderTab").onclick = async () => {
  if (!activeTab) return;
  await browser.tabs.sendMessage(activeTab.id, { type: "veloceToggleReader" }).catch(() => null);
  window.close();
};

document.getElementById("btnScreenshot").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "captureScreenshot" });
  setMsg(res?.ok ? `Guardada en Descargas/${res.filename}` : "No se pudo capturar esta pestaña");
};

document.getElementById("btnShowQr").onclick = () => {
  const box = document.getElementById("qrBox");
  if (!activeTab || !activeTab.url || !/^https?:\/\//i.test(activeTab.url)) {
    setMsg("Abre una página web primero para generar su código QR");
    return;
  }
  box.classList.toggle("show");
  if (box.classList.contains("show")) {
    window.VeloceQR.renderToCanvas(document.getElementById("qrCanvas"), activeTab.url, 180);
    setMsg("QR generado 100% offline");
  }
};

document.getElementById("btnHibernatePopup").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "hibernateTabs" });
  setMsg(res?.count > 0 ? `${res.count} pestañas hibernadas (RAM liberada)` : "Sin pestañas inactivas para hibernar");
};

document.getElementById("btnOpenSidebar").onclick = async () => {
  try { await browser.sidebarAction.open(); window.close(); } catch (_e) { setMsg("Pulsa Alt+Shift+V para abrir la barra lateral"); }
};

document.getElementById("btnTranslate").onclick = async () => {
  if (!activeTab) return;
  const lang = document.getElementById("langSelect").value;
  setMsg("Traduciendo página...");
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { defaultTranslateLanguage: lang } });
  const res = await browser.tabs.sendMessage(activeTab.id, { type: "veloceTranslate", targetLang: lang }).catch(() => null);
  setMsg(res?.ok ? `Traducidos ${res.count} bloques` : (res?.error || "Abre una página web primero"));
};

document.getElementById("btnRestoreLang").onclick = async () => {
  if (!activeTab) return;
  await browser.tabs.sendMessage(activeTab.id, { type: "veloceRestoreLang" }).catch(() => null);
  setMsg("Idioma original restaurado");
};

document.getElementById("btnSplitPopup").onclick = async () => {
  await browser.runtime.sendMessage({ action: "openSplitView" });
  window.close();
};

document.getElementById("btnIncogPopup").onclick = async () => {
  await browser.runtime.sendMessage({ action: "openPrivateWindow" });
  window.close();
};

document.getElementById("btnBurnPopup").onclick = async () => {
  if (confirm("¿Incinerar cookies, caché, historial y pestañas?")) {
    await browser.runtime.sendMessage({ action: "burnAllData" });
    window.close();
  }
};

document.getElementById("btnOpenSync").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "openSyncPortal" });
  if (res && res.ok) window.close();
  else setMsg(res?.error || "Abre Veloce desde VeloceBrowser.exe");
};

(async () => {
  const tabs = await browser.tabs.query({ active: true, currentWindow: true });
  activeTab = tabs[0] || null;
  const res = await browser.runtime.sendMessage({ action: "getState", tabId: activeTab?.id });
  if (res && res.state) renderPopup(res.state, res.blockedOnTab || 0);
})();
