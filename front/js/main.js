function installCsrfFetchProtection() {
  const token = document.querySelector('meta[name="csrf-token"]')?.content;
  if (!token || window.__csrfFetchInstalled) return;

  const originalFetch = window.fetch.bind(window);
  window.fetch = (input, init = {}) => {
    const method = String(init.method || (input instanceof Request ? input.method : "GET")).toUpperCase();
    const mutating = !["GET", "HEAD", "OPTIONS", "TRACE"].includes(method);
    const headers = new Headers(init.headers || (input instanceof Request ? input.headers : undefined));
    if (mutating) headers.set("X-CSRF-Token", token);
    return originalFetch(input, { ...init, headers });
  };
  window.__csrfFetchInstalled = true;
}

window.onPointAjax = function onPointAjax(data) {
  if (data.status !== "success") return;
  const read = id => document.getElementById(id)?.textContent?.trim() ?? "";
  const form = document.getElementById("form-lab1");
  const validationErrors = form
    ? [...form.querySelectorAll(".field-error")].some(node => node.textContent.trim() !== "")
    : false;
  if (validationErrors) return;
  const hitText = read("lastHitValue");
  if (hitText !== "true" && hitText !== "false") return;
  window.dispatchEvent(new CustomEvent("point-checked", {
    detail: {
      hit: hitText === "true",
      offsetX: Number(read("lastOffsetXValue") || 0),
      offsetY: Number(read("lastOffsetYValue") || 0),
      rotation: Number(read("lastRotationValue") || 0),
      version: Number(read("lastAreaVersionValue") || 0),
      x: Number(document.getElementById("field-x")?.value),
      y: Number((document.getElementById("field-y:input") ||
        document.querySelector('[id$="field-y:input"]'))?.value),
      r: Number(document.getElementById("field-r")?.value)
    }
  }));
};

import { lab1, historyLv } from './user/lab1.js';
import { auth } from './editor/auth.js';
import { batch } from './user/file.js';
import { HistoryWebSocket } from './history/history-websocket.js';

document.addEventListener("DOMContentLoaded", () => {
  installCsrfFetchProtection();
  const isEditorPage = Boolean(document.getElementById("areaForm"));
  const isUserPage = Boolean(document.getElementById("form-lab1"));

  if (isEditorPage) auth();
  if (isUserPage) {
    lab1();
    historyLv();
    HistoryWebSocket.connect();
  }

  if (document.getElementById("file")) batch();
});
