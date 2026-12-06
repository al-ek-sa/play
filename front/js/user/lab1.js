import { canvas, canvasCoordinates, setCanvasMode } from '../canvas/canvas.js';
import { history } from '../history/history.js';
import { HistoryWebSocket } from '../history/history-websocket.js';
import { userDraft } from './draft.js';

export function lab1() {
  const form = document.getElementById("form-lab1");
  const hist = history();

  HistoryWebSocket.setHistoryRefreshHandler(() => hist.refresh());

  const clearButton = document.getElementById("history-clear");
  const nextPage = document.getElementById("history-next");
  const prevPage = document.getElementById("history-prev");
  const info = document.getElementById("server-info");
  const submitButton = form?.querySelector('button[type="submit"], input[type="submit"]');
  const labels = {
    r: document.getElementById("label-r"),
    x: document.getElementById("label-x"),
    y: document.getElementById("label-y")
  };

  if(!form){
    return;
  }

  const lv1 = canvas("canvas");
  const canvasElement = document.getElementById("canvas");
  const addPointButton = document.getElementById("mode-add-point");
  const navigationButton = document.getElementById("mode-navigation");

  function setMode(mode) {
    setCanvasMode(canvasElement, mode);
    addPointButton?.classList.toggle("active", mode === "add-point");
    navigationButton?.classList.toggle("active", mode === "navigation");
    addPointButton?.setAttribute("aria-pressed", String(mode === "add-point"));
    navigationButton?.setAttribute("aria-pressed", String(mode === "navigation"));
  }

  addPointButton?.addEventListener("click", () => setMode("add-point"));
  navigationButton?.addEventListener("click", () => setMode("navigation"));
  setMode("add-point");

  const xInput = form.querySelector('[name="x"]') || document.getElementById("field-x");
  const yInput = form.querySelector('[name="y"]') || document.getElementById("field-y");
  const rInput = form.querySelector('[name="r"]') || document.getElementById("field-r");

  const COORDINATE_MIN = -100;
  const COORDINATE_MAX = 100;
  const COORDINATE_PRECISION = 2;

  function snapToAllowedY(value) {
    const clamped = Math.min(COORDINATE_MAX, Math.max(COORDINATE_MIN, value));
    const factor = 10 ** COORDINATE_PRECISION;
    return Math.round((clamped + Number.EPSILON) * factor) / factor;
  }

  canvasElement?.addEventListener("click", event => {
    if (canvasElement.dataset.mode !== "add-point") return;
    const coordinates = canvasCoordinates(canvasElement, event);
    if (!coordinates || !Number.isFinite(coordinates.x) || !Number.isFinite(coordinates.y)) return;

    const x = Math.round(coordinates.x * 100) / 100;
    const y = snapToAllowedY(coordinates.y);
    if (xInput) xInput.value = String(x);
    if (yInput) yInput.value = String(y);
    draft?.schedule();
    submitButton?.click();
  });
  const draft = xInput && yInput && rInput
    ? userDraft({
      xInput,
      yInput,
      rInput,
      onStatus: message => {
        if (info) info.textContent = message;
      }
    })
    : null;
  if (draft) void draft.load();

  const lastVersion = sessionStorage.getItem("LAST_VERSION");

  if (lastVersion) {
    try {
      const last = JSON.parse(lastVersion);

      lv1(
        last.x,
        last.y,
        last.r,
        last.ans,
        last.offsetX ?? 0,
        last.offsetY ?? 0,
        last.rotation ?? 0
      );
    } catch {
      lv1(undefined, undefined, 15, true);
    }
  } else {
    lv1(undefined, undefined, 15, true);
  }


  function showError(message) {
    if (info) {
      info.textContent = message;
    }
  }

  function showFieldError(field, error) {
    const label = labels[field];

    if (label) {
      label.textContent = error;
    }

    showError("Неверно введенные данные");
  }

  function resetFieldErrors() {
    if (labels.r) labels.r.textContent = "R";
    if (labels.x) labels.x.textContent = "X";
    if (labels.y) labels.y.textContent = "Y";
  }

  function validateNumber(raw, min, max, minExclusive = false) {
    if (raw === undefined || raw === null || raw.trim() === "") {
      return "Поле обязательно";
    }

    const number = Number(raw.replace(",", "."));

    if (!Number.isFinite(number)) {
      return "Введите число";
    }

    if (number > max) {
      return `Значение должно быть не больше ${max}`;
    }

    if (minExclusive && number <= min) {
      return `Значение должно быть больше ${min}`;
    }

    if (number < min) {
      return `Значение должно быть не меньше ${min}`;
    }

    return "";
  }

  let requestInFlight = false;
  let lastRenderedSequence = 0;

  function readNumber(input) {
    return input ? String(input.value).trim().replace(",", ".") : "";
  }

  submitButton?.addEventListener("click", event => {
    resetFieldErrors();

    if (requestInFlight) {
      event.preventDefault();
      event.stopImmediatePropagation();
      return;
    }

    const values = {
      r: readNumber(rInput),
      x: readNumber(xInput),
      y: readNumber(yInput)
    };

    const errors = {
      r: validateNumber(values.r, 0, 100, true),
      x: validateNumber(values.x, -100, 100),
      y: validateNumber(values.y, -100, 100)
    };

    if (errors.r || errors.x || errors.y) {
      event.preventDefault();
      event.stopImmediatePropagation();
      for (const [field, error] of Object.entries(errors)) {
        if (error) showFieldError(field, error);
      }
      return;
    }

    requestInFlight = true;
    if (info) info.textContent = "Проверка точки…";
  }, true);

  window.handlePointAjaxError = () => {
    requestInFlight = false;
    if (submitButton) submitButton.disabled = false;
    showError("Не удалось выполнить AJAX-запрос. Проверьте соединение и повторите попытку.");
  };

  window.handlePointAjax = data => {
    if (data.status === "begin") {
      if (submitButton) submitButton.disabled = true;
      return;
    }

    if (data.status === "success") {
      const resultNode = document.getElementById("resultJson");
      if (resultNode?.textContent?.trim()) {
        try {
          const payload = JSON.parse(resultNode.textContent);
          if (payload.sequence > lastRenderedSequence && payload.result) {
            const result = payload.result;
            lastRenderedSequence = payload.sequence;

            lv1(
              Number(result.x),
              Number(result.y),
              Number(result.r),
              result.hit,
              Number(result.offsetX ?? 0),
              Number(result.offsetY ?? 0),
              Number(result.rotation ?? 0)
            );

            if (info) info.textContent = result.hit ? "Попадание" : "Промах";
            void hist.refresh();
          }
        } catch {
          showError("Не удалось обработать результат проверки");
        }
      }
    }

    if (data.status === "complete") {
      requestInFlight = false;
      if (submitButton) submitButton.disabled = false;
    }
  };

  if (clearButton) {
    clearButton.addEventListener("click", async () => {
      if (!window.confirm("Очистить всю историю проверок?")) return;
      try {
        const response = await fetch("/api/history", {
          method: "DELETE",
          credentials: "same-origin",
          headers: { Accept: "application/json" }
        });
        const data = await response.json().catch(() => null);
        if (!response.ok) {
          showError(data?.message || data?.error || "Не удалось очистить историю");
          return;
        }
        await hist.refresh();
        if (info) info.textContent = "История очищена";
      } catch {
        showError("Сервер недоступен");
      }
    });
  }

  if (nextPage) {
    nextPage.addEventListener("click", () => {
      hist.next();
    });
  }

  if (prevPage) {
    prevPage.addEventListener("click", () => {
      hist.prev();
    });
  }
}

export function historyLv() {
  const table = document.getElementById("history");

  if (!table || table.dataset.listener === "true") {
    return;
  }

  table.dataset.listener = "true";

  table.addEventListener("click", (event) => {
    const row = event.target.closest("tr");

    if (!row || !table.contains(row)) {
      return;
    }

    const x = row.dataset.x;
    const y = row.dataset.y;
    const r = row.dataset.r;
    const hit = row.dataset.ans;

    if (x === undefined || y === undefined || r === undefined) {
      return;
    }

    let saved = {};
    try {
      saved = JSON.parse(sessionStorage.getItem("LAST_VERSION") || "{}");
    } catch {
      saved = {};
    }

    const lv1 = canvas("canvas");

    lv1(
      Number(x),
      Number(y),
      Number(r),
      hit === "true",
      Number(saved.offsetX ?? 0),
      Number(saved.offsetY ?? 0),
      Number(saved.rotation ?? 0)
    );
  });
}
