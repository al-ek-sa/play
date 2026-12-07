import { canvas, canvasCoordinates, setCanvasMode } from '../canvas/canvas.js';
import { history } from '../history/history.js';
import { userDraft } from './draft.js';

export function lab1() {
  const initialForm = document.getElementById("form-lab1");
  if (!initialForm) return;

  const hist = history();

  const lv1 = canvas("canvas");
  const canvasElement = document.getElementById("canvas");
  const addPointButton = document.getElementById("mode-add-point");
  const navigationButton = document.getElementById("mode-navigation");
  const info = document.getElementById("server-info");

  const getInput = name =>
    document.getElementById(`field-${name}`) ||
    document.querySelector(`#form-lab1 [id$="field-${name}"]`) ||
    document.querySelector(`#form-lab1 [name$="field-${name}"]`);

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

  const pointQueue = [];
  let pointRequestInFlight = false;

  function runNextPointRequest() {
    if (pointRequestInFlight || pointQueue.length === 0) return;

    const snapshot = pointQueue.shift();
    const xInput = getInput("x");
    const yInput = getInput("y");
    const rInput = getInput("r");
    const ajaxButton = initialForm.querySelector('[id$="checkPoint"]');

    if (!xInput || !yInput || !rInput || !ajaxButton) {
      showStatus("Не найдены поля точки или кнопка проверки.");
      return;
    }

    xInput.value = String(snapshot.x);
    yInput.value = String(snapshot.y);
    rInput.value = String(snapshot.r);

    resetFieldErrors();
    if (!validate({ x: readNumber(xInput), y: readNumber(yInput), r: readNumber(rInput) })) {
      showStatus("Проверьте введённые координаты и радиус.");
      runNextPointRequest();
      return;
    }

    pointRequestInFlight = true;
    window.__activeCanvasPointSnapshot = { ...snapshot };
    showStatus("Проверка точки…");
    ajaxButton.click();
  }

  window.__finishCanvasPointRequest = () => {
    pointRequestInFlight = false;
    window.__activeCanvasPointSnapshot = null;
    runNextPointRequest();
  };

  function submitPoint(snapshot) {
    pointQueue.push({ ...snapshot });
    runNextPointRequest();
  }

  function redrawPreview(x, y, r) {
    if (![x, y, r].every(Number.isFinite) || r <= 0) return;

    let previous = {};
    try {
      previous = JSON.parse(sessionStorage.getItem("LAST_VERSION") || "{}");
    } catch {
      previous = {};
    }

    lv1(
      x, y, r, "pending",
      Number(previous.offsetX ?? 0),
      Number(previous.offsetY ?? 0),
      Number(previous.rotation ?? 0),
      previous.version ?? null,
      false
    );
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
      result.rotation,
      result.version
    );
    showStatus(result.hit ? "Попадание" : "Промах");
    await hist.refresh();
    draft.schedule();
  });

  for (const name of ["x", "y", "r"]) {
    const input = getInput(name);
    input?.addEventListener("input", () => {
      const x = Number(readNumber(getInput("x")));
      const y = Number(readNumber(getInput("y")));
      const r = Number(readNumber(getInput("r")));
      if ([x, y, r].every(Number.isFinite) && r > 0) {
        redrawPreview(x, y, r);
      } else {
        const last = (() => {
          try { return JSON.parse(sessionStorage.getItem("LAST_VERSION") || "{}"); }
          catch { return {}; }
        })();
        lv1(undefined, undefined, Number.isFinite(r) && r > 0 ? r : (last.r ?? 5),
          false, last.offsetX ?? 0, last.offsetY ?? 0,
          last.rotation ?? 0, last.version ?? null, false);
      }
    });
  }

  canvasElement?.addEventListener("click", event => {
    if (canvasElement.dataset.mode !== "add-point") return;
    const coordinates = canvasCoordinates(canvasElement, event);
    if (!coordinates || !Number.isFinite(coordinates.x) || !Number.isFinite(coordinates.y)) return;

    const xInput = getInput("x");
    const yInput = getInput("y");
    const x = Math.round(coordinates.x * 100) / 100;
    const y = Math.round(coordinates.y * 100) / 100;
    const r = Number(readNumber(getInput("r")));
    if (xInput) xInput.value = String(x);
    if (yInput) yInput.value = String(y);
    redrawPreview(x, y, r);
    draft.schedule();
    submitPoint({ x, y, r });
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
      Number(offsetX ?? 0), Number(offsetY ?? 0), Number(rotation ?? 0),
      row.dataset.version || null);
  });
}
