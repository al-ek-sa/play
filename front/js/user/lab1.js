import { canvas, canvasCoordinates, setCanvasMode } from '../canvas/canvas.js';
import { history } from '../history/history.js';
import { HistoryWebSocket } from '../history/history-websocket.js';
import { userDraft } from './draft.js';

export function lab1() {
  const initialForm = document.getElementById("form-lab1");
  if (!initialForm) return;

  const hist = history();
  HistoryWebSocket.setHistoryRefreshHandler(() => hist.refresh());

  const lv1 = canvas("canvas");
  const canvasElement = document.getElementById("canvas");
  const addPointButton = document.getElementById("mode-add-point");
  const navigationButton = document.getElementById("mode-navigation");
  const info = document.getElementById("server-info");

  const getInput = name =>
    document.getElementById(`field-${name}`) ||
    document.querySelector(`#form-lab1 [name="${name}"]`);

  const getLabel = name => document.getElementById(`label-${name}`);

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

  const draft = userDraft({
    getInputs: () => ({
      xInput: getInput("x"),
      yInput: getInput("y"),
      rInput: getInput("r")
    }),
    onStatus: showStatus
  });

  function resetFieldErrors() {
    for (const name of ["r", "x", "y"]) {
      const label = getLabel(name);
      if (label) label.textContent = name.toUpperCase();
    }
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
      const label = getLabel(field);
      if (error && label) label.textContent = error;
    }
    return Object.values(errors).every(error => !error);
  }

  function submitPoint() {
    resetFieldErrors();
    const values = {
      r: readNumber(getInput("r")),
      x: readNumber(getInput("x")),
      y: readNumber(getInput("y"))
    };

    if (!validate(values)) {
      showStatus("Проверьте введённые координаты и радиус.");
      return;
    }

    const ajaxButton = document.getElementById("checkPoint");
    if (!ajaxButton) {
      showStatus("Кнопка JSF AJAX-проверки не найдена.");
      return;
    }
    showStatus("Проверка точки…");
    ajaxButton.click();
  }

  function redrawRestoredDraft(values) {
    let previous = {};
    try {
      previous = JSON.parse(sessionStorage.getItem("LAST_VERSION") || "{}");
    } catch {
      previous = {};
    }

    lv1(
      values.x,
      values.y,
      values.r,
      previous.ans ?? false,
      previous.offsetX ?? 0,
      previous.offsetY ?? 0,
      previous.rotation ?? 0
    );
  }

  window.addEventListener("user-draft-restored", event => {
    const values = event.detail;
    if ([values.x, values.y, values.r].every(Number.isFinite)) {
      redrawRestoredDraft(values);
    }
  });

  window.addEventListener("point-checked", async event => {
    const result = event.detail;
    if (![result.x, result.y, result.r].every(Number.isFinite)) return;

    lv1(
      result.x,
      result.y,
      result.r,
      result.hit,
      result.offsetX,
      result.offsetY,
      result.rotation
    );
    showStatus(result.hit ? "Попадание" : "Промах");
    await hist.refresh();
    draft.schedule();
  });

  canvasElement?.addEventListener("click", event => {
    if (canvasElement.dataset.mode !== "add-point") return;
    const coordinates = canvasCoordinates(canvasElement, event);
    if (!coordinates || !Number.isFinite(coordinates.x) || !Number.isFinite(coordinates.y)) return;

    const xInput = getInput("x");
    const yInput = getInput("y");
    if (xInput) xInput.value = String(Math.round(coordinates.x * 100) / 100);
    if (yInput) yInput.value = String(Math.round(coordinates.y * 100) / 100);
    draft.schedule();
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

  void draft.load();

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
