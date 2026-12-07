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

  const form = document.getElementById("form-lab1");
  const bySuffix = suffix =>
    form?.querySelector(`[id$="${suffix}"]`) ||
    document.querySelector(`[id$="${suffix}"]`);
  const read = suffix => bySuffix(suffix)?.textContent?.trim() ?? "";
  const readInput = suffix => {
    const element = bySuffix(suffix);
    return element ? Number(element.value) : NaN;
  };

  const validationErrors = form
    ? [...form.querySelectorAll(".field-error")].some(node => node.textContent.trim() !== "")
    : false;

  if (!validationErrors) {
    const hitText = read("lastHitValue");
    if (hitText === "true" || hitText === "false") {
      const queued = window.__activeCanvasPointSnapshot;
      const point = queued || {
        x: readInput("field-x"),
        y: readInput("field-y"),
        r: readInput("field-r")
      };

      if ([point.x, point.y, point.r].every(Number.isFinite)) {
        window.dispatchEvent(new CustomEvent("point-checked", {
          detail: {
            x: point.x,
            y: point.y,
            r: point.r,
            hit: hitText === "true",
            offsetX: Number(read("lastOffsetXValue") || 0),
            offsetY: Number(read("lastOffsetYValue") || 0),
            rotation: Number(read("lastRotationValue") || 0),
            version: Number(read("lastAreaVersionValue") || 0)
          }
        }));
      }
    }
  }

  window.__finishCanvasPointRequest?.();
};

import { lab1, historyLv } from './user/lab1.js';
import { auth } from './editor/auth.js';
import { batch } from './user/file.js';

document.addEventListener("DOMContentLoaded", () => {
  installCsrfFetchProtection();
  const isEditorPage = Boolean(document.getElementById("areaForm"));
  const isUserPage = Boolean(document.getElementById("form-lab1"));

  if (isEditorPage) auth();
  if (isUserPage) {
    lab1();
    historyLv();
  }

  if (document.getElementById("file")) batch();
});
