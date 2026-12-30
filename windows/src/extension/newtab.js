"use strict";

const LAYOUTS = [
  {
    id: "vertical_zen",
    name: "Vertical / Zen",
    desc: "Pestañas laterales modernas (estilo Arc/Zen)",
    wf: '<div class="wf-bar wf-side"></div><div class="wf-bar wf-top" style="left:28%"></div>'
  },
  {
    id: "classic",
    name: "Clásico",
    desc: "Pestañas arriba + barra de direcciones",
    wf: '<div class="wf-bar wf-top"></div><div class="wf-bar wf-top2"></div>'
  },
  {
    id: "bottom_bar",
    name: "Barra Inferior",
    desc: "Controles y barra abajo (como Veloce Android)",
    wf: '<div class="wf-bar wf-bot"></div>'
  },
  {
    id: "minimal_float",
    name: "Minimalista Flotante",
    desc: "Auto-ocultable para máxima lectura",
    wf: '<div class="wf-bar wf-thin"></div>'
  },
  {
    id: "compact_oneline",
    name: "Compacto (1 Línea)",
    desc: "URL y pestañas juntas en una sola fila",
    wf: '<div class="wf-bar wf-one-l"></div><div class="wf-bar wf-one-r"></div>'
  }
];

const THEMES = [
  { id: "veloce_dark", name: "Veloce Oscuro", color: "#0F172A" },
  { id: "veloce_light", name: "Claro", color: "#F8FAFC" },
  { id: "oled_black", name: "OLED Negro", color: "#000000" },
  { id: "nord_arctic", name: "Nord Ártico", color: "#3B4252" },
  { id: "cyber_violet", name: "Violeta Cyber", color: "#2B1F44" }
];

const ENGINES = {
  duckduckgo: "https://duckduckgo.com/?q=%s",
  brave: "https://search.brave.com/search?q=%s",
  startpage: "https://www.startpage.com/sp/search?query=%s",
  google: "https://www.google.com/search?q=%s",
  wikipedia: "https://es.wikipedia.org/w/index.php?search=%s"
};

let currentState = null;

function showNotice(msg) {
  const el = document.getElementById("layoutNotice");
  el.textContent = msg;
  el.classList.add("show");
}

function render(st) {
  currentState = st;
  document.body.dataset.theme = st.theme || "veloce_dark";
  document.getElementById("statBlocked").textContent = `${st.totalBlocked || 0} bloqueados`;
  document.getElementById("statHttps").textContent = st.httpsOnlyMode ? "HTTPS-Only activo" : "HTTPS opcional";
  document.getElementById("searchEngine").value = st.searchEngine || "duckduckgo";

  const syncBtn = document.getElementById("btnGoogleSync");
  if (st.account && st.account.isSignedIn) {
    syncBtn.textContent = `Sincronizado (${st.account.displayName || st.account.email})`;
  } else {
    syncBtn.textContent = "Sincronizar con Google";
  }

  // Render 5 Layouts
  const layoutGrid = document.getElementById("layoutGrid");
  layoutGrid.innerHTML = "";
  for (const item of LAYOUTS) {
    const btn = document.createElement("button");
    btn.className = "layout-card" + (st.layout === item.id ? " active" : "");
    btn.innerHTML = `<div class="wireframe">${item.wf}</div><strong>${item.name}</strong><span>${item.desc}</span>`;
    btn.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "setAppearance", layout: item.id });
      if (res && res.state) {
        render(res.state);
        showNotice(`Diseño "${item.name}" guardado. Cierra y vuelve a abrir VeloceBrowser.exe para aplicar la estructura de ventana.`);
      }
    };
    layoutGrid.appendChild(btn);
  }

  // Render 5 Themes (instant live switch!)
  const themeRow = document.getElementById("themeRow");
  themeRow.innerHTML = "";
  for (const th of THEMES) {
    const chip = document.createElement("button");
    chip.className = "theme-chip" + (st.theme === th.id ? " active" : "");
    chip.innerHTML = `<span class="dot" style="background:${th.color}"></span>${th.name}`;
    chip.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "setAppearance", theme: th.id });
      if (res && res.state) {
        render(res.state);
        showNotice(`Tema "${th.name}" aplicado al instante.`);
      }
    };
    themeRow.appendChild(chip);
  }

  // Render Workspaces
  const wsRow = document.getElementById("workspaceRow");
  if (wsRow) {
    wsRow.innerHTML = "";
    for (const ws of (st.workspaces || [])) {
      const chip = document.createElement("button");
      chip.className = "theme-chip" + (ws.id === st.activeWorkspaceId ? " active" : "");
      chip.innerHTML = `<span class="dot" style="background:${ws.color || '#38BDF8'}"></span>${ws.name}`;
      chip.onclick = async () => {
        const res = await browser.runtime.sendMessage({ action: "switchWorkspace", workspaceId: ws.id });
        if (res && res.state) {
          render(res.state);
          showNotice(`Espacio de trabajo "${ws.name}" activado.`);
        }
      };
      wsRow.appendChild(chip);
    }
  }

  // Render Speed Dial
  const speedGrid = document.getElementById("speedGrid");
  speedGrid.innerHTML = "";
  for (const qa of (st.quickAccess || [])) {
    const a = document.createElement("a");
    a.className = "tile";
    a.href = qa.url;
    const color = qa.badgeColor || "#38BDF8";
    a.innerHTML = `
      <div class="tile-badge" style="background:${color}33;color:${color}">${(qa.title || "V").slice(0, 1).toUpperCase()}</div>
      <div class="tile-title">${qa.title}</div>
    `;
    const del = document.createElement("button");
    del.className = "tile-del";
    del.textContent = "×";
    del.title = "Quitar acceso rápido";
    del.onclick = async (e) => {
      e.preventDefault();
      e.stopPropagation();
      const res = await browser.runtime.sendMessage({ action: "removeQuickAccess", url: qa.url });
      if (res && res.state) render(res.state);
    };
    a.appendChild(del);
    speedGrid.appendChild(a);
  }
}

document.getElementById("searchForm").addEventListener("submit", (e) => {
  e.preventDefault();
  const q = document.getElementById("searchInput").value.trim();
  if (!q) return;
  const eng = document.getElementById("searchEngine").value;
  if (/^[a-z]+:\/\/.+/i.test(q)) {
    location.href = q;
  } else if (!q.includes(" ") && /^([a-z0-9-]+\.)+[a-z]{2,}(\/.*)?$/i.test(q)) {
    location.href = "https://" + q;
  } else {
    location.href = (ENGINES[eng] || ENGINES.duckduckgo).replace("%s", encodeURIComponent(q));
  }
});

document.getElementById("searchEngine").addEventListener("change", async (e) => {
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { searchEngine: e.target.value } });
});

document.getElementById("btnIncognito").onclick = () => browser.runtime.sendMessage({ action: "openPrivateWindow" });
document.getElementById("btnSplitView").onclick = () => browser.runtime.sendMessage({ action: "openSplitView" });
document.getElementById("btnSidebar").onclick = async () => {
  try { await browser.sidebarAction.open(); } catch (_e) { showNotice("Pulsa Alt+Shift+V para abrir el Panel de Productividad."); }
};
document.getElementById("btnHibernateHome").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "hibernateTabs" });
  showNotice(res?.count > 0 ? `${res.count} pestañas inactivas hibernadas (RAM liberada).` : "No hay pestañas inactivas para hibernar.");
};
document.getElementById("btnGoogleSync").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "openSyncPortal" });
  if (!res || !res.ok) {
    showNotice(res?.error || "Abre Veloce desde VeloceBrowser.exe para conectar Google Sync.");
  }
};
document.getElementById("btnAddShortcut").onclick = async () => {
  const title = prompt("Nombre del acceso rápido:");
  if (!title) return;
  const url = prompt("Dirección web (ej. github.com):");
  if (!url) return;
  const res = await browser.runtime.sendMessage({ action: "addQuickAccess", title, url });
  if (res && res.state) render(res.state);
};
document.getElementById("btnBurn").onclick = async () => {
  if (confirm("¿Incinerar historial, cookies, caché y cerrar todas las pestañas?")) {
    await browser.runtime.sendMessage({ action: "burnAllData" });
  }
};

browser.runtime.sendMessage({ action: "getState" }).then((res) => {
  if (res && res.state) render(res.state);
});
