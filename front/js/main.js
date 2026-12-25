function installCsrfFetchProtection() {
  const token = document.querySelector('meta[name="csrf-token"]')?.content;
  if (!token || window.__csrfFetchInstalled) return;

  const originalFetch = window.fetch.bind(window);

  window.fetch = (input, init = {}) => {
    const method = String(
      init.method || (input instanceof Request ? input.method : "GET")
    ).toUpperCase();

    const mutating = !["GET", "HEAD", "OPTIONS", "TRACE"].includes(method);

    const headers = new Headers(
      init.headers || (input instanceof Request ? input.headers : undefined)
    );

    if (mutating) {
      headers.set("X-CSRF-Token", token);
    }

    return originalFetch(input, { ...init, headers });
  };

  window.__csrfFetchInstalled = true;
}

/**
 * Фиксирует ширину фонового изображения шапки
 * при первоначальной загрузке страницы.
 */
function setInitialHeaderBackgroundWidth() {
  const header = document.querySelector(".main_line");
  if (!header) return;

  const initialWidth = window.innerWidth;

  header.style.setProperty(
    "--header-bg-width",
    `${initialWidth}px`
  );
}

function findInForm(form, suffix) {
  return form?.querySelector(`[id$="${suffix}"]`) ?? null;
}

function readInputNumber(form, suffix) {
  const element = findInForm(form, suffix);
  if (!element) return null;

  const raw = String(element.value ?? "").trim().replace(",", ".");
  if (!raw) return null;

  const value = Number(raw);
  return Number.isFinite(value) ? value : null;
}

function readOutputText(form, suffix) {
  return findInForm(form, suffix)?.textContent?.trim() ?? "";
}

window.onPointAjax = function onPointAjax(data) {
  if (data.status !== "success") return;

  try {
    const form = document.getElementById("form-lab1");

    if (!form) {
      throw new Error("После AJAX не найдена форма form-lab1.");
    }

    const validationErrors = [
      ...form.querySelectorAll(".field-error")
    ].filter(node => node.textContent.trim() !== "");

    if (validationErrors.length > 0) {
      window.dispatchEvent(new CustomEvent("point-request-failed", {
        detail: {
          message: validationErrors[0].textContent.trim()
        }
      }));
      return;
    }

    const hitText = readOutputText(form, "lastHitValue").toLowerCase();

    if (hitText !== "true" && hitText !== "false") {
      const globalMessages = form.querySelector(".point-messages");
      const message = globalMessages?.textContent?.trim();

      throw new Error(
        message || "Сервер не вернул результат проверки точки."
      );
    }

    const snapshot = window.__activeCanvasPointSnapshot;

    const point = snapshot && [snapshot.x, snapshot.y, snapshot.r]
      .every(Number.isFinite)
      ? snapshot
      : {
        x: readInputNumber(form, "field-x"),
        y: readInputNumber(form, "field-y"),
        r: readInputNumber(form, "field-r")
      };

    if (![point.x, point.y, point.r].every(Number.isFinite)) {
      throw new Error(
        `Не удалось прочитать координаты из формы: ` +
        `X=${point.x}, Y=${point.y}, R=${point.r}.`
      );
    }

    const readOptionalNumber = suffix => {
      const raw = readOutputText(form, suffix);

      if (!raw) return 0;

      const value = Number(raw.replace(",", "."));
      return Number.isFinite(value) ? value : 0;
    };

    window.dispatchEvent(new CustomEvent("point-checked", {
      detail: {
        x: point.x,
        y: point.y,
        r: point.r,
        hit: hitText === "true",
        offsetX: readOptionalNumber("lastOffsetXValue"),
        offsetY: readOptionalNumber("lastOffsetYValue"),
        rotation: readOptionalNumber("lastRotationValue"),
        version: readOptionalNumber("lastAreaVersionValue")
      }
    }));
  } catch (error) {
    console.error("Ошибка обработки ответа проверки точки:", error);

    window.dispatchEvent(new CustomEvent("point-request-failed", {
      detail: {
        message: error.message || "Ошибка обработки ответа сервера."
      }
    }));
  } finally {
    window.__finishCanvasPointRequest?.();
  }
};

window.onPointAjaxError = function onPointAjaxError(data) {
  console.error("JSF AJAX request failed:", data);

  window.dispatchEvent(new CustomEvent("point-request-failed", {
    detail: {
      message: "AJAX-запрос не выполнен. Проверьте соединение и сервер."
    }
  }));

  window.__finishCanvasPointRequest?.();
};

import { lab1, historyLv } from "./user/lab1.js";
import { auth } from "./editor/auth.js";
import { batch } from "./user/file.js";

document.addEventListener("DOMContentLoaded", () => {
  installCsrfFetchProtection();

  setInitialHeaderBackgroundWidth();

  const isEditorPage = Boolean(document.getElementById("areaForm"));
  const isUserPage = Boolean(document.getElementById("form-lab1"));

  if (isEditorPage) {
    auth();
  }

  if (isUserPage) {
    lab1();
    historyLv();
  }

  if (document.getElementById("file")) {
    batch();
  }
});
