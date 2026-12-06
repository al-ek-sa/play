import { canvas, canvasCoordinates, setCanvasMode } from '../canvas/canvas.js';
import { history } from '../history/history.js';
import { HistoryWebSocket } from '../history/history-websocket.js';
import { userDraft } from './draft.js';

const POINTS_ENDPOINT = "/api/points/check";

export function lab1() {
  const form = document.getElementById("form-lab1");
  if (!form) return;

  const hist = history();
  HistoryWebSocket.setHistoryRefreshHandler(() => hist.refresh());

  const lv1 = canvas("canvas");
  const canvasElement = document.getElementById("canvas");
  const addPointButton = document.getElementById("mode-add-point");
  const navigationButton = document.getElementById("mode-navigation");
  const info = document.getElementById("server-info");
  const submitButton = form.querySelector('button[type="submit"], input[type="submit"]');

  const xInput = form.querySelector('[name="x"]') || document.getElementById("field-x");
  const yInput = form.querySelector('[name="y"]') || document.getElementById("field-y");
  const rInput = form.querySelector('[name="r"]') || document.getElementById("field-r");

  const labels = {
    r: document.getElementById("label-r"),
    x: document.getElementById("label-x"),
    y: document.getElementById("label-y")
  };

  function showStatus(message) {
    if (info) info.textContent = message;
  }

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

  const draft = xInput && yInput && rInput
    ? userDraft({ xInput, yInput, rInput, onStatus: showStatus })
    : null;

  if (draft) void draft.load();

  function resetFieldErrors() {
    if (labels.r) labels.r.textContent = "R";
    if (labels.x) labels.x.textContent = "X";
    if (labels.y) labels.y.textContent = "Y";
  }

  function readNumber(input) {
    return input ? String(input.value).trim().replace(",", ".") : "";
  }

  function validateNumber(raw, min, max, minExclusive = false) {
    if (!raw) return "Поле обязательно";
    const value = Number(raw);
    if (!Number.isFinite(value)) return "Введите число";
    if (minExclusive && value <= min) return `Значение должно быть больше ${min}`;
    if (!minExclusive && value < min) return `Значение должно быть не меньше ${min}`;
    if (value > max) return `Значение должно быть не больше ${max}`;
    return "";
  }

  function validate(values) {
    const errors = {
      r: validateNumber(values.r, 0, 100, true),
      x: validateNumber(values.x, -100, 100),
      y: validateNumber(values.y, -100, 100)
    };

    for (const [field, error] of Object.entries(errors)) {
      if (error && labels[field]) labels[field].textContent = error;
    }
    return Object.values(errors).every(error => !error);
  }

  let requestInFlight = false;

  async function submitPoint() {
    if (requestInFlight) return;

    resetFieldErrors();

    const values = {
      r: readNumber(rInput),
      x: readNumber(xInput),
      y: readNumber(yInput)
    };

    if (!validate(values)) {
      showStatus("Проверьте введённые координаты и радиус.");
      return;
    }

    requestInFlight = true;
    if (submitButton) submitButton.disabled = true;
    showStatus("Проверка точки…");

    try {
      const response = await fetch(POINTS_ENDPOINT, {
        method: "POST",
        credentials: "same-origin",
        cache: "no-store",
        headers: {
          "Content-Type": "application/json",
          "Accept": "application/json",
          "Idempotency-Key": crypto.randomUUID()
        },
        body: JSON.stringify({
          x: Number(values.x),
          y: Number(values.y),
          r: Number(values.r)
        })
      });

      const body = await response.json().catch(() => null);

      if (!response.ok) {
        showStatus(body?.error || body?.message || `Ошибка сервера: HTTP ${response.status}`);
        return;
      }

      if (!body || typeof body.hit !== "boolean") {
        console.error("Unexpected point-check response:", body);
        showStatus("Сервер вернул ответ в неожиданном формате.");
        return;
      }

      lv1(
        Number(body.x),
        Number(body.y),
        Number(body.r),
        body.hit,
        Number(body.offsetX ?? 0),
        Number(body.offsetY ?? 0),
        Number(body.rotation ?? 0)
      );

      showStatus(body.hit ? "Попадание" : "Промах");
      await hist.refresh();
      draft?.schedule();
    } catch (error) {
      console.error("Point check failed:", error);
      showStatus("Не удалось связаться с сервером проверки точки.");
    } finally {
      requestInFlight = false;
      if (submitButton) submitButton.disabled = false;
    }
  }

  form.addEventListener("submit", event => {
    event.preventDefault();
    void submitPoint();
  });

  canvasElement?.addEventListener("click", event => {
    if (canvasElement.dataset.mode !== "add-point") return;
    const coordinates = canvasCoordinates(canvasElement, event);
    if (!coordinates || !Number.isFinite(coordinates.x) || !Number.isFinite(coordinates.y)) return;

    if (xInput) xInput.value = String(Math.round(coordinates.x * 100) / 100);
    if (yInput) yInput.value = String(Math.round(coordinates.y * 100) / 100);
    draft?.schedule();
    void submitPoint();
  });

  const lastVersion = sessionStorage.getItem("LAST_VERSION");
  if (lastVersion) {
    try {
      const last = JSON.parse(lastVersion);
      lv1(last.x, last.y, last.r, last.ans,
        last.offsetX ?? 0, last.offsetY ?? 0, last.rotation ?? 0);
    } catch {
      lv1(undefined, undefined, 15, true);
    }
  } else {
    lv1(undefined, undefined, 15, true);
  }

  document.getElementById("history-clear")?.addEventListener("click", async () => {
    if (!window.confirm("Очистить всю историю проверок?")) return;
    try {
      const response = await fetch("/api/history", {
        method: "DELETE",
        credentials: "same-origin",
        headers: { Accept: "application/json" }
      });
      const body = await response.json().catch(() => null);
      if (!response.ok) {
        showStatus(body?.error || body?.message || `Не удалось очистить историю: HTTP ${response.status}`);
        return;
      }
      await hist.refresh();
      showStatus("История очищена");
    } catch (error) {
      console.error("History clear failed:", error);
      showStatus("Сервер недоступен");
    }
  });

  document.getElementById("history-next")?.addEventListener("click", () => hist.next());
  document.getElementById("history-prev")?.addEventListener("click", () => hist.prev());
}

export function historyLv() {
  const table = document.getElementById("history");
  if (!table || table.dataset.listener === "true") return;
  table.dataset.listener = "true";

  table.addEventListener("click", event => {
    const row = event.target.closest("tr");
    if (!row || !table.contains(row)) return;

    const { x, y, r, ans, offsetX, offsetY, rotation } = row.dataset;
    if (x === undefined || y === undefined || r === undefined) return;

    const lv1 = canvas("canvas");
    lv1(Number(x), Number(y), Number(r), ans === "true",
      Number(offsetX ?? 0), Number(offsetY ?? 0), Number(rotation ?? 0));
  });
}
