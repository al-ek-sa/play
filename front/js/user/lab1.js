import {
  canvas,
  canvasCoordinates,
  setCanvasMode
} from "../canvas/canvas.js";

import { history } from "../history/history.js";
import { HistoryWebSocket } from "../history/history-websocket.js";
import { userDraft } from "./draft.js";

const ALLOWED_X = Object.freeze([
  -2,
  -1.5,
  -1,
  -0.5,
  0,
  0.5,
  1,
  1.5,
  2
]);

export function lab1() {
  const form = document.getElementById("areaForm");
  const canvasElement = document.getElementById("canvas");

  if (!form || !canvasElement) return;

  const historyController = history();

  HistoryWebSocket.setHistoryRefreshHandler(() => {
    void historyController.refresh().catch(error => {
      console.error("Не удалось обновить историю по WebSocket:", error);
    });
  });

  HistoryWebSocket.connect();

  const drawCanvas = canvas("canvas");

  const addPointButton = document.getElementById("mode-add-point");
  const navigationButton = document.getElementById("mode-navigation");
  const info = document.getElementById("server-info");

  if (!drawCanvas) return;

  const getForm = () => document.getElementById("areaForm");

  const getInput = name => {
    const currentForm = getForm();

    return currentForm?.querySelector(`#field-${name}`)
      || currentForm?.querySelector(`[id$="field-${name}"]`)
      || null;
  };

  const getAjaxButton = () =>
    getForm()?.querySelector('[id$="checkPoint"]') ?? null;

  const getLabel = name =>
    document.getElementById(`label-${name}`);

  function showStatus(message) {
    if (info) {
      info.textContent = message;
    }
  }

  function setMode(mode) {
    setCanvasMode(canvasElement, mode);

    addPointButton?.classList.toggle(
      "active",
      mode === "add-point"
    );

    navigationButton?.classList.toggle(
      "active",
      mode === "navigation"
    );

    addPointButton?.setAttribute(
      "aria-pressed",
      String(mode === "add-point")
    );

    navigationButton?.setAttribute(
      "aria-pressed",
      String(mode === "navigation")
    );
  }

  addPointButton?.addEventListener(
    "click",
    () => setMode("add-point")
  );

  navigationButton?.addEventListener(
    "click",
    () => setMode("navigation")
  );

  setMode("add-point");

  const draft = userDraft({
    getInputs: () => ({
      xInput: getInput("x"),
      yInput: getInput("y"),
      rInput: getInput("r")
    }),
    onStatus: showStatus
  });

  function readNumber(input) {
    return input
      ? String(input.value).trim().replace(",", ".")
      : "";
  }

  function validateNumber(
    raw,
    min,
    max,
    minExclusive = false
  ) {
    if (!raw) {
      return "Поле обязательно";
    }

    const value = Number(raw);

    if (!Number.isFinite(value)) {
      return "Введите число";
    }

    if (minExclusive && value <= min) {
      return `Значение должно быть больше ${min}`;
    }

    if (!minExclusive && value < min) {
      return `Значение должно быть не меньше ${min}`;
    }

    if (value > max) {
      return `Значение должно быть не больше ${max}`;
    }

    return "";
  }

  function validateX(raw) {
    const rangeError = validateNumber(raw, -2, 2);

    if (rangeError) {
      return rangeError;
    }

    const value = Number(raw);

    const isAllowed = ALLOWED_X.some(
      allowed => Math.abs(allowed - value) < 1e-9
    );

    return isAllowed
      ? ""
      : "Выберите допустимое значение X";
  }

  function validate(values) {
    const errors = {
      r: validateNumber(values.r, 2, 5),
      x: validateX(values.x),
      y: validateNumber(values.y, -3, 5)
    };

    for (const [field, error] of Object.entries(errors)) {
      const label = getLabel(field);

      if (label) {
        label.textContent = error || field.toUpperCase();
      }

      const input = getInput(field);

      if (input) {
        if (error) {
          input.setAttribute("aria-invalid", "true");
        } else {
          input.removeAttribute("aria-invalid");
        }
      }
    }

    return Object.values(errors).every(
      error => !error
    );
  }

  function validateCurrentForm() {
    const valid = validate({
      x: readNumber(getInput("x")),
      y: readNumber(getInput("y")),
      r: readNumber(getInput("r"))
    });

    if (!valid) {
      showStatus("Проверьте X, Y и R перед отправкой.");
    }

    return valid;
  }

  getAjaxButton()?.addEventListener(
    "click",
    event => {
      if (validateCurrentForm()) return;

      event.preventDefault();
      event.stopImmediatePropagation();
    },
    true
  );

  const pointQueue = [];
  let pointRequestInFlight = false;

  function runNextPointRequest() {
    if (
      pointRequestInFlight ||
      pointQueue.length === 0
    ) {
      return;
    }

    const snapshot = pointQueue.shift();

    const xInput = getInput("x");
    const yInput = getInput("y");
    const rInput = getInput("r");

    const ajaxButton = getAjaxButton();

    if (!xInput || !yInput || !rInput || !ajaxButton) {
      showStatus(
        "Не найдены поля точки или кнопка проверки."
      );

      queueMicrotask(runNextPointRequest);
      return;
    }

    xInput.value = String(snapshot.x);
    yInput.value = String(snapshot.y);
    rInput.value = String(snapshot.r);

    if (!validate({
      x: readNumber(xInput),
      y: readNumber(yInput),
      r: readNumber(rInput)
    })) {
      showStatus(
        "Проверьте введённые координаты и радиус."
      );

      queueMicrotask(runNextPointRequest);
      return;
    }

    pointRequestInFlight = true;

    window.__activeCanvasPointSnapshot = {
      ...snapshot
    };

    showStatus("Проверка точки…");

    try {
      ajaxButton.click();

      requestAnimationFrame(() => {
        if (!pointRequestInFlight) return;

        redrawPreview(
          snapshot.x,
          snapshot.y,
          snapshot.r
        );
      });
    } catch (error) {
      console.error(
        "Не удалось инициировать JSF AJAX:",
        error
      );

      finishPointRequest();

      showStatus(
        "Не удалось отправить точку на сервер."
      );
    }
  }

  function finishPointRequest() {
    if (!pointRequestInFlight) return;

    pointRequestInFlight = false;

    window.__activeCanvasPointSnapshot = null;

    queueMicrotask(runNextPointRequest);
  }

  window.__finishCanvasPointRequest =
    finishPointRequest;

  function submitPoint(snapshot) {
    pointQueue.push({
      ...snapshot
    });

    runNextPointRequest();
  }

  function readLastAreaState() {
    try {
      return JSON.parse(
        sessionStorage.getItem("LAST_VERSION") || "{}"
      );
    } catch {
      return {};
    }
  }

  function redrawPreview(x, y, r) {
    if (
      ![x, y, r].every(Number.isFinite) ||
      r <= 0
    ) {
      return;
    }

    const previous = readLastAreaState();

    drawCanvas(
      x,
      y,
      r,
      "pending",
      Number(previous.offsetX ?? 0),
      Number(previous.offsetY ?? 0),
      Number(previous.rotation ?? 0),
      previous.version ?? null,
      false
    );
  }

  function redrawRestoredDraft(values) {
    const previous = readLastAreaState();

    drawCanvas(
      values.x,
      values.y,
      values.r,
      previous.ans ?? false,
      Number(previous.offsetX ?? 0),
      Number(previous.offsetY ?? 0),
      Number(previous.rotation ?? 0),
      previous.version ?? null
    );
  }

  window.addEventListener(
    "user-draft-restored",
    event => {
      const values = event.detail;

      if (
        [values.x, values.y, values.r].every(
          Number.isFinite
        )
      ) {
        redrawRestoredDraft(values);
      }
    }
  );

  window.addEventListener(
    "point-request-failed",
    event => {
      showStatus(
        event.detail?.message ||
        "Проверка точки не выполнена."
      );
    }
  );

  window.addEventListener(
    "point-checked",
    async event => {
      const result = event.detail;

      if (
        ![
          result.x,
          result.y,
          result.r
        ].every(Number.isFinite)
      ) {
        showStatus(
          "Сервер вернул некорректные координаты."
        );

        return;
      }

      drawCanvas(
        result.x,
        result.y,
        result.r,
        result.hit,
        result.offsetX,
        result.offsetY,
        result.rotation,
        result.version
      );

      showStatus(
        result.hit
          ? "Точка попала в область"
          : "Точка не попала в область"
      );

      try {
        await historyController.refresh();
      } catch (error) {
        console.error(
          "Не удалось обновить историю:",
          error
        );
      }

      draft.schedule();
    }
  );

  document.addEventListener(
    "input",
    event => {
      const target = event.target;

      if (
        !target?.matches?.(
          "#areaForm #field-x, " +
          "#areaForm #field-y, " +
          "#areaForm #field-r"
        )
      ) {
        return;
      }

      const x = Number(
        readNumber(getInput("x"))
      );

      const y = Number(
        readNumber(getInput("y"))
      );

      const r = Number(
        readNumber(getInput("r"))
      );

      if (
        [x, y, r].every(Number.isFinite) &&
        r > 0
      ) {
        redrawPreview(x, y, r);
      } else {
        const previous = readLastAreaState();

        drawCanvas(
          undefined,
          undefined,
          Number.isFinite(r) && r > 0
            ? r
            : Number(previous.r ?? 5),
          false,
          Number(previous.offsetX ?? 0),
          Number(previous.offsetY ?? 0),
          Number(previous.rotation ?? 0),
          previous.version ?? null,
          false
        );
      }
    }
  );

  canvasElement.addEventListener(
    "click",
    event => {
      if (
        canvasElement.dataset.mode !== "add-point"
      ) {
        return;
      }

      const coordinates = canvasCoordinates(
        canvasElement,
        event
      );

      if (
        !coordinates ||
        !Number.isFinite(coordinates.x) ||
        !Number.isFinite(coordinates.y)
      ) {
        return;
      }

      const rRaw = readNumber(getInput("r"));
      const r = Number(rRaw);

      const rError = validateNumber(rRaw, 2, 5);

      if (rError) {
        showStatus(
          `Сначала укажите корректный R: ${rError.toLowerCase()}.`
        );

        return;
      }

      const clamp = (value, min, max) =>
        Math.max(min, Math.min(max, value));

      const rawX = clamp(
        Math.round(coordinates.x * 100) / 100,
        -2,
        2
      );

      const x = ALLOWED_X.reduce(
        (nearest, candidate) => {
          return Math.abs(candidate - rawX) <
          Math.abs(nearest - rawX)
            ? candidate
            : nearest;
        },
        ALLOWED_X[0]
      );

      const y = clamp(
        Math.round(coordinates.y * 100) / 100,
        -3,
        5
      );

      const xInput = getInput("x");
      const yInput = getInput("y");

      if (xInput) {
        xInput.value = String(x);
      }

      if (yInput) {
        yInput.value = String(y);
      }

      redrawPreview(x, y, r);

      draft.schedule();

      submitPoint({
        x,
        y,
        r
      });
    }
  );

  const lastVersion = readLastAreaState();

  if (
    Number.isFinite(lastVersion.x) &&
    Number.isFinite(lastVersion.y) &&
    Number.isFinite(lastVersion.r)
  ) {
    drawCanvas(
      lastVersion.x,
      lastVersion.y,
      lastVersion.r,
      lastVersion.ans ?? false,
      Number(lastVersion.offsetX ?? 0),
      Number(lastVersion.offsetY ?? 0),
      Number(lastVersion.rotation ?? 0),
      lastVersion.version ?? null
    );
  } else {
    drawCanvas(
      undefined,
      undefined,
      15,
      false
    );
  }

  void draft.load();

  document.getElementById("history-next")?.addEventListener(
    "click",
    () => historyController.next()
  );

  document.getElementById("history-prev")?.addEventListener(
    "click",
    () => historyController.prev()
  );
}

export function historyLv() {
  const table = document.getElementById("history");

  if (
    !table ||
    table.dataset.listener === "true"
  ) {
    return;
  }

  table.dataset.listener = "true";

  table.addEventListener(
    "click",
    event => {
      const row = event.target.closest("tr");

      if (!row || !table.contains(row)) {
        return;
      }

      const {
        x,
        y,
        r,
        ans,
        offsetX,
        offsetY,
        rotation,
        version
      } = row.dataset;

      if (
        x === undefined ||
        y === undefined ||
        r === undefined
      ) {
        return;
      }

      const drawCanvas = canvas("canvas");

      if (!drawCanvas) return;

      drawCanvas(
        Number(x),
        Number(y),
        Number(r),
        ans === "true",
        Number(offsetX ?? 0),
        Number(offsetY ?? 0),
        Number(rotation ?? 0),
        version || null
      );
    }
  );
}
