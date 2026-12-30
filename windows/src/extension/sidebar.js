"use strict";

let state = null;
let pomoSeconds = 25 * 60;
let pomoIsBreak = false;
let pomoTimer = null;

function setSideMsg(text) {
  document.getElementById("sideMsg").textContent = text;
}

function fmtTime(sec) {
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

function renderPomodoro() {
  document.getElementById("pomoDisplay").textContent = fmtTime(pomoSeconds);
  document.getElementById("pomoPhase").textContent = pomoIsBreak ? "Descanso 5m" : "Trabajo 25m";
  document.getElementById("btnPomoStart").textContent = pomoTimer ? "Pausar" : "Iniciar";
}

function renderSidebar(st) {
  state = st;
  document.body.dataset.theme = st.theme || "veloce_dark";
  document.getElementById("chkFocus").checked = !!st.focusModeActive;

  const notesEl = document.getElementById("notesArea");
  if (document.activeElement !== notesEl) {
    notesEl.value = st.notes || "";
  }

  // Workspaces
  const wsGrid = document.getElementById("wsGrid");
  wsGrid.innerHTML = "";
  for (const ws of (st.workspaces || [])) {
    const b = document.createElement("button");
    b.className = "ws-btn" + (ws.id === st.activeWorkspaceId ? " active" : "");
    b.innerHTML = `<span class="ws-dot" style="background:${ws.color || '#38BDF8'}"></span><span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${ws.name}</span>`;
    b.onclick = async () => {
      const res = await browser.runtime.sendMessage({ action: "switchWorkspace", workspaceId: ws.id });
      if (res && res.state) {
        renderSidebar(res.state);
        setSideMsg(`Espacio "${ws.name}" activado`);
      }
    };
    wsGrid.appendChild(b);
  }

  // To-Dos
  const todoList = document.getElementById("todoList");
  todoList.innerHTML = "";
  for (const item of (st.todos || [])) {
    const row = document.createElement("div");
    row.className = "todo-item" + (item.done ? " done" : "");
    const chk = document.createElement("input");
    chk.type = "checkbox";
    chk.checked = !!item.done;
    chk.onchange = async () => {
      item.done = chk.checked;
      await browser.runtime.sendMessage({ action: "updateSettings", patch: { todos: state.todos } });
      renderSidebar(state);
    };
    const span = document.createElement("span");
    span.textContent = item.text;
    const del = document.createElement("button");
    del.textContent = "×";
    del.style.cssText = "border:none;background:transparent;color:var(--danger);cursor:pointer;font-weight:700;";
    del.onclick = async () => {
      state.todos = state.todos.filter((t) => t.id !== item.id);
      await browser.runtime.sendMessage({ action: "updateSettings", patch: { todos: state.todos } });
      renderSidebar(state);
    };
    row.appendChild(chk);
    row.appendChild(span);
    row.appendChild(del);
    todoList.appendChild(row);
  }
}

async function refreshAudio() {
  const res = await browser.runtime.sendMessage({ action: "getAudibleTabs" });
  const box = document.getElementById("audioList");
  box.innerHTML = "";
  const tabs = (res && res.tabs) || [];
  if (tabs.length === 0) {
    box.innerHTML = '<div style="font-size:11px;color:var(--muted)">Ninguna pestaña reproduciendo audio</div>';
    return;
  }
  for (const t of tabs) {
    const div = document.createElement("div");
    div.className = "audio-item";
    div.innerHTML = `<span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:170px">${t.title}</span>`;
    const btn = document.createElement("button");
    btn.className = "btn mini";
    btn.textContent = t.muted ? "Activar" : "Silenciar";
    btn.onclick = async () => {
      await browser.runtime.sendMessage({ action: "toggleMuteTab", tabId: t.id });
      refreshAudio();
    };
    div.appendChild(btn);
    box.appendChild(div);
  }
}

document.getElementById("btnNewWs").onclick = async () => {
  const name = prompt("Nombre del nuevo espacio de trabajo:");
  if (!name) return;
  const res = await browser.runtime.sendMessage({ action: "createWorkspace", name });
  if (res && res.state) { renderSidebar(res.state); setSideMsg(`Espacio "${name}" creado`); }
};

document.getElementById("btnPomoStart").onclick = async () => {
  if (pomoTimer) {
    clearInterval(pomoTimer);
    pomoTimer = null;
    renderPomodoro();
    return;
  }
  if (!pomoIsBreak && state && !state.focusModeActive) {
    await browser.runtime.sendMessage({ action: "setFocusMode", enabled: true });
    document.getElementById("chkFocus").checked = true;
  }
  pomoTimer = setInterval(async () => {
    pomoSeconds--;
    if (pomoSeconds <= 0) {
      clearInterval(pomoTimer);
      pomoTimer = null;
      pomoIsBreak = !pomoIsBreak;
      pomoSeconds = pomoIsBreak ? 5 * 60 : 25 * 60;
      await browser.runtime.sendMessage({ action: "setFocusMode", enabled: !pomoIsBreak });
      document.getElementById("chkFocus").checked = !pomoIsBreak;
      setSideMsg(pomoIsBreak ? "¡Sesión terminada! 5 min de descanso." : "¡Descanso terminado! Hora de enfocarse.");
    }
    renderPomodoro();
  }, 1000);
  renderPomodoro();
};

document.getElementById("btnPomoReset").onclick = () => {
  if (pomoTimer) { clearInterval(pomoTimer); pomoTimer = null; }
  pomoSeconds = pomoIsBreak ? 5 * 60 : 25 * 60;
  renderPomodoro();
};

document.getElementById("btnPomoMode").onclick = () => {
  if (pomoTimer) { clearInterval(pomoTimer); pomoTimer = null; }
  pomoIsBreak = !pomoIsBreak;
  pomoSeconds = pomoIsBreak ? 5 * 60 : 25 * 60;
  renderPomodoro();
};

document.getElementById("chkFocus").onchange = async (e) => {
  const res = await browser.runtime.sendMessage({ action: "setFocusMode", enabled: e.target.checked });
  if (res && res.state) state = res.state;
  setSideMsg(e.target.checked ? "Modo Concentración activado" : "Modo Concentración desactivado");
};

let noteSaveTimer = null;
document.getElementById("notesArea").addEventListener("input", (e) => {
  clearTimeout(noteSaveTimer);
  const val = e.target.value;
  noteSaveTimer = setTimeout(() => {
    browser.runtime.sendMessage({ action: "updateSettings", patch: { notes: val } });
  }, 350);
});

document.getElementById("btnInsertUrl").onclick = async () => {
  const tabs = await browser.tabs.query({ active: true, currentWindow: true });
  if (!tabs[0] || !tabs[0].url) return;
  const el = document.getElementById("notesArea");
  el.value = (el.value ? el.value + "\n" : "") + `- [${tabs[0].title || tabs[0].url}](${tabs[0].url})`;
  browser.runtime.sendMessage({ action: "updateSettings", patch: { notes: el.value } });
  setSideMsg("Enlace añadido a tus notas");
};

document.getElementById("btnExportNotes").onclick = async () => {
  const text = document.getElementById("notesArea").value || "# Notas Veloce\n";
  const blob = new Blob([text], { type: "text/markdown;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  await browser.downloads.download({ url, filename: "Veloce-Notas.md", saveAs: false });
  setSideMsg("Notas exportadas a Descargas/Veloce-Notas.md");
};

const addTodo = async () => {
  const inp = document.getElementById("todoInput");
  const txt = inp.value.trim();
  if (!txt || !state) return;
  state.todos = [{ id: Date.now(), text: txt, done: false }, ...(state.todos || [])];
  inp.value = "";
  await browser.runtime.sendMessage({ action: "updateSettings", patch: { todos: state.todos } });
  renderSidebar(state);
};
document.getElementById("btnAddTodo").onclick = addTodo;
document.getElementById("todoInput").addEventListener("keydown", (e) => { if (e.key === "Enter") addTodo(); });

document.getElementById("btnHibernate").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "hibernateTabs" });
  setSideMsg(res.count > 0 ? `${res.count} pestañas hibernadas (RAM liberada)` : "No había pestañas inactivas para hibernar");
};

document.getElementById("btnMuteAll").onclick = async () => {
  const res = await browser.runtime.sendMessage({ action: "muteAllAudible" });
  setSideMsg(`${res.count || 0} pestañas silenciadas`);
  refreshAudio();
};

document.getElementById("btnRefreshAudio").onclick = refreshAudio;

renderPomodoro();
refreshAudio();
browser.runtime.sendMessage({ action: "getState" }).then((res) => {
  if (res && res.state) renderSidebar(res.state);
});
