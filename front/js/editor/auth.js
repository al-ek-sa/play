import { canvas as drawCanvas } from "../canvas/canvas.js";
import { draftApi } from "./draftApi.js";
import { editorDraft } from "./editorDraft.js";
import { editorHistory } from "../history/historyEditor.js";

export function auth() {
  const form = document.getElementById("areaForm");
  if (!form) return;

  const drawArea = drawCanvas("areaCanvas");
  if (!drawArea) return;

  const offsetXInput = document.getElementById("offsetX");
  const offsetYInput = document.getElementById("offsetY");
  const rotationInput = document.getElementById("rotation");
  const status = document.getElementById("editorStatus");
  const submitButton = form.querySelector('button[type="submit"], input[type="submit"]');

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
      base.offsetX + numericInput(offsetXInput),
      base.offsetY + numericInput(offsetYInput),
      base.rotation + numericInput(rotationInput)
    );
  }

  const draft = editorDraft({
    offsetXInput,
    offsetYInput,
    rotationInput,
    updateCanvas,
    onStatus: (message, type) => {
      if (type === "error") console.warn("Editor draft operation failed:", message);
    }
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

  async function initialize() {
    updateCanvas();

    const loaded = await loadArea();
    if (!loaded) return;

    updateCanvas();
    await draft.getDraft();
    updateCanvas();

    historyController = editorHistory();
  }

  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (publishing) return;

    const data = {
      offsetX: base.offsetX + numericInput(offsetXInput),
      offsetY: base.offsetY + numericInput(offsetYInput),
      rotation: base.rotation + numericInput(rotationInput)
    };

    if (![data.offsetX, data.offsetY, data.rotation].every(Number.isFinite)) {
      showStatus("Проверьте значения полей", "error");
      return;
    }

    publishing = true;
    if (submitButton) submitButton.disabled = true;

    try {
      showStatus("Сохранение опубликованной области…", "info");

      const response = await draftApi.post(AREA_URL, data);
      if (!response.ok) {
        const detail = response.data?.message || response.reason || "Неизвестная ошибка";
        showStatus(`Не удалось опубликовать область (HTTP ${response.status || "нет ответа"}): ${detail}`, "error");
        return;
      }

      base = data;
      offsetXInput.value = "0";
      offsetYInput.value = "0";
      rotationInput.value = "0";
      draft.resetAfterPublish();
      updateCanvas();

      showStatus("Область опубликована.", "success");
      await historyController?.loadHistory();
    } catch (error) {
      console.error("Publishing editor area failed:", error);
      showStatus("Ошибка публикации. Подробности записаны в консоль браузера.", "error");
    } finally {
      publishing = false;
      if (submitButton) submitButton.disabled = false;
    }
  });

  void initialize().catch(error => {
    console.error("Editor initialization failed:", error);
    showStatus("Не удалось инициализировать редактор. Подробности — в консоли.", "error");
  });
}
