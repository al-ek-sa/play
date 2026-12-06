import { canvas as drawCanvas, setCanvasMode } from "../canvas/canvas.js";
import { draftApi } from "./draftApi.js";
import { editorDraft } from "./editorDraft.js";
import { editorHistory } from "../history/historyEditor.js";
import { EditorHistoryWebSocket } from "../history/editorHistoryWebSocket.js";

export function auth() {
  const form = document.getElementById("areaForm");
  if (!form) return;

  const drawArea = drawCanvas("areaCanvas");
  if (!drawArea) return;

  const canvasElement = document.getElementById("areaCanvas");
  setCanvasMode(canvasElement, "navigation");

  const offsetXInput = document.getElementById("offsetX");
  const offsetYInput = document.getElementById("offsetY");
  const rotationInput = document.getElementById("rotation");
  const status = document.getElementById("editorStatus");
  const draftChangedDialog = document.getElementById("draftChangedDialog");
  const reloadAfterDraftChange = document.getElementById("reloadAfterDraftChange");
  const closeDraftChangedDialog = document.getElementById("closeDraftChangedDialog");
  const submitButton = form.querySelector('button[type="submit"], input[type="submit"]');
  const tabId = globalThis.crypto?.randomUUID
    ? globalThis.crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(16).slice(2)}`;

  if (!offsetXInput || !offsetYInput || !rotationInput) {
    console.error("Editor form is missing one or more coordinate inputs");
    return;
  }

  const AREA_URL = "/api/admin/area";
  let base = { offsetX: 0, offsetY: 0, rotation: 0 };
  let historyController = null;
  let publishing = false;

  function showStatus(message, type = "info") {
    if (!status) {
      console[type === "error" ? "error" : "info"](`[editor] ${message}`);
      return;
    }
    status.textContent = message;
    status.dataset.state = type;
  }

  function numericInput(input) {
    const value = input.value.trim();
    return value === "" ? 0 : Number(value);
  }

  function updateCanvas() {
    drawArea(
      undefined,
      undefined,
      5,
      false,
      numericInput(offsetXInput),
      numericInput(offsetYInput),
      numericInput(rotationInput)
    );
  }

  const draft = editorDraft({
    offsetXInput,
    offsetYInput,
    rotationInput,
    updateCanvas,
    clientId: tabId,
    onStatus: showStatus
  });

  async function loadArea() {
    const response = await draftApi.get(AREA_URL);

    if (response.status === 404) {
      base = { offsetX: 0, offsetY: 0, rotation: 0 };
      return true;
    }

    if (!response.ok || !response.data) {
      showStatus(
        response.data?.message || `Не удалось загрузить область (HTTP ${response.status || "нет ответа"})`,
        "error"
      );
      return false;
    }

    base = {
      offsetX: Number(response.data.offsetX) || 0,
      offsetY: Number(response.data.offsetY) || 0,
      rotation: Number(response.data.rotation) || 0
    };
    return true;
  }

  function showDraftChangedDialog(message) {
    const versionText = Number.isFinite(Number(message.version))
      ? ` (версия ${message.version})`
      : "";

    showStatus(
      `Черновик изменён в другой вкладке${versionText}.`,
      "warning"
    );

    draft.invalidate("Черновик изменён в другой вкладке. Перезагрузите страницу, чтобы продолжить работу.");

    if (draftChangedDialog instanceof HTMLDialogElement) {
      if (!draftChangedDialog.open) {
        draftChangedDialog.showModal();
      }
      return;
    }

    const shouldReload = window.confirm(
      "В другой вкладке сохранены новые значения черновика. Перезагрузить страницу и загрузить их?"
    );
    if (shouldReload) window.location.reload();
  }

  async function initialize() {
    updateCanvas();

    const loaded = await loadArea();
    if (!loaded) return;
    offsetXInput.value = String(base.offsetX);
    offsetYInput.value = String(base.offsetY);
    rotationInput.value = String(base.rotation);
    updateCanvas();

    const hasDraft = await draft.getDraft();

    const loadedDraft = draft.getData();
    const hasPublishedValues = base.offsetX !== 0 || base.offsetY !== 0 || base.rotation !== 0;
    const isLegacyResetDraft = hasDraft
      && loadedDraft.offsetX === 0
      && loadedDraft.offsetY === 0
      && loadedDraft.rotation === 0
      && hasPublishedValues;
    if (isLegacyResetDraft) {
      offsetXInput.value = String(base.offsetX);
      offsetYInput.value = String(base.offsetY);
      rotationInput.value = String(base.rotation);
      await draft.saveDraft();
    }
    updateCanvas();

    EditorHistoryWebSocket.setDraftUpdatedHandler(message => {
      if (message.sourceTabId === tabId) return;
      showDraftChangedDialog(message);
    });

    reloadAfterDraftChange?.addEventListener("click", () => {
      window.location.reload();
    });

    closeDraftChangedDialog?.addEventListener("click", () => {
      draftChangedDialog?.close();
    });

    historyController = editorHistory();
  }

  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (publishing) return;

    publishing = true;
    if (submitButton) submitButton.disabled = true;

    const coordinateInputs = [offsetXInput, offsetYInput, rotationInput];
    const previousDisabledStates = coordinateInputs.map(input => input.disabled);
    coordinateInputs.forEach(input => { input.disabled = true; });

    try {
      const draftFlushed = await draft.flush();
      if (!draftFlushed) {
        showStatus(
          "Не удалось сохранить текущий черновик. Публикация отменена; проверьте конфликт версий.",
          "error"
        );
        return;
      }

      const data = {
        offsetX: numericInput(offsetXInput),
        offsetY: numericInput(offsetYInput),
        rotation: numericInput(rotationInput)
      };

      if (![data.offsetX, data.offsetY, data.rotation].every(Number.isFinite)) {
        showStatus("Проверьте значения полей", "error");
        return;
      }

      showStatus("Сохранение опубликованной области…", "info");

      const response = await draftApi.post(AREA_URL, data);
      if (!response.ok) {
        const detail = response.data?.message || response.reason || "Неизвестная ошибка";
        showStatus(
          `Не удалось опубликовать область (HTTP ${response.status || "нет ответа"}): ${detail}`,
          "error"
        );
        return;
      }

      base = data;
      updateCanvas();

      const resetSaved = await draft.resetAfterPublish();
      if (resetSaved) {
        showStatus("Область опубликована. Новый черновик сохранён.", "success");
      } else {
        showStatus(
          "Область опубликована, но новый черновик не удалось сохранить. Проверьте соединение и сохраните значения повторно.",
          "error"
        );
      }

      await historyController?.loadHistory();
    } catch (error) {
      console.error("Publishing editor area failed:", error);
      showStatus("Ошибка публикации. Подробности записаны в консоль браузера.", "error");
    } finally {
      coordinateInputs.forEach((input, index) => {
        input.disabled = previousDisabledStates[index];
      });
      publishing = false;
      if (submitButton) submitButton.disabled = false;
    }
  });

  void initialize().catch(error => {
    console.error("Editor initialization failed:", error);
    showStatus("Не удалось инициализировать редактор. Подробности — в консоли.", "error");
  });
}
