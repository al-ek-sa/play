import { canvas as drawCanvas } from "../canvas/canvas.js";
import { draftApi } from "./draftApi.js";
import { editorDraft } from "./editorDraft.js";
import { editorHistory } from "../history/historyEditor.js";

export function auth() {
  const form = document.getElementById("areaForm");
  if (!form) return;

  const canvas = drawCanvas("areaCanvas");
  if (!canvas) return;

  const offsetXInput = document.getElementById("offsetX");
  const offsetYInput = document.getElementById("offsetY");
  const rotationInput = document.getElementById("rotation");
  const status = document.getElementById("editorStatus");
  const submitButton = form.querySelector('button[type="submit"], input[type="submit"]');

  if (!offsetXInput || !offsetYInput || !rotationInput) return;

  const AREA_URL = "/api/admin/area";
  let base = { offsetX: 0, offsetY: 0, rotation: 0 };

  function showStatus(message, type = "info") {
    if (!status) return;
    status.textContent = message;
    status.dataset.state = type;
  }

  function updateCanvas() {
    canvas(
      undefined,
      undefined,
      5,
      false,
      base.offsetX + Number(offsetXInput.value || 0),
      base.offsetY + Number(offsetYInput.value || 0),
      base.rotation + Number(rotationInput.value || 0)
    );
  }

  const draft = editorDraft({
    offsetXInput,
    offsetYInput,
    rotationInput,
    updateCanvas,
    onStatus: showStatus
  });

  async function loadArea() {
    const response = await draftApi.get(AREA_URL);

    if (response.status === 404) {
      base = { offsetX: 0, offsetY: 0, rotation: 0 };
      return true;
    }

    if (!response.ok || !response.data) {
      showStatus(response.data?.message || "Не удалось загрузить опубликованную область", "error");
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
    if (!(await loadArea())) return;
    updateCanvas();
    await draft.getDraft();
    updateCanvas();
    editorHistory();
  }

  form.addEventListener("submit", async event => {
    event.preventDefault();

    const data = {
      offsetX: base.offsetX + Number(offsetXInput.value || 0),
      offsetY: base.offsetY + Number(offsetYInput.value || 0),
      rotation: base.rotation + Number(rotationInput.value || 0)
    };

    if (![data.offsetX, data.offsetY, data.rotation].every(Number.isFinite)) {
      showStatus("Проверьте значения полей", "error");
      return;
    }

    if (submitButton) submitButton.disabled = true;

    try {
      await draft.flush();
      const response = await draftApi.post(AREA_URL, data);
      if (!response.ok) {
        showStatus(response.data?.message || "Не удалось опубликовать область", "error");
        return;
      }

      base = data;
      offsetXInput.value = "0";
      offsetYInput.value = "0";
      rotationInput.value = "0";
      draft.resetAfterPublish();
      updateCanvas();
      showStatus(`Область опубликована. Версия ${response.data.version}.`, "success");
    } finally {
      if (submitButton) submitButton.disabled = false;
    }
  });

  void initialize();
}
