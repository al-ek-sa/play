import { canvas as drawCanvas } from "../canvas/canvas.js";
import { draftApi } from "./draftApi.js";
import { editorDraft } from "./editorDraft.js";

export function auth() {
  const form = document.getElementById("areaForm");

  if (!form) {
    return;
  }

  const canvas = drawCanvas("areaCanvas");

  if (!canvas) {
    return;
  }

  const offsetYInput = document.getElementById("offsetY");
  const offsetXInput = document.getElementById("offsetX");
  const rotationInput = document.getElementById("rotation");

  if (!offsetYInput || !offsetXInput || !rotationInput) {
    return;
  }

  const URL_AREA = "/api/admin/area";

  let baseOffsetX = 0;
  let baseOffsetY = 0;
  let baseRotation = 0;

  function updateCanvas() {
    const draftOffsetX = Number(offsetXInput.value) || 0;
    const draftOffsetY = Number(offsetYInput.value) || 0;
    const draftRotation = Number(rotationInput.value) || 0;

    const finalOffsetX = baseOffsetX + draftOffsetX;
    const finalOffsetY = baseOffsetY + draftOffsetY;
    const finalRotation = baseRotation + draftRotation;

    canvas(
      undefined,
      undefined,
      5,
      false,
      finalOffsetX,
      finalOffsetY,
      finalRotation
    );
  }

  const draft = editorDraft({
    offsetXInput,
    offsetYInput,
    rotationInput,
    updateCanvas
  });

  async function loadArea() {
    const response = await draftApi.get(URL_AREA);

    if (!response.ok) {
      console.error("Ошибка загрузки области:", response);
      return false;
    }

    const area = response.data;

    baseOffsetX = Number(area.offsetX) || 0;
    baseOffsetY = Number(area.offsetY) || 0;
    baseRotation = Number(area.rotation) || 0;

    return true;
  }

  async function initialize() {
    const loaded = await loadArea();

    if (!loaded) {
      return;
    }

    updateCanvas();

    await draft.getDraft();
  }

  form.addEventListener("submit", async event => {
    event.preventDefault();

    const data = {
      offsetX: baseOffsetX + (Number(offsetXInput.value) || 0),
      offsetY: baseOffsetY + (Number(offsetYInput.value) || 0),
      rotation: baseRotation + (Number(rotationInput.value) || 0)
    };

    const response = await draftApi.post(URL_AREA, data);

    if (!response.ok) {
      const error = response.data?.error ?? "Не удалось сохранить область";
      alert(error);
      return;
    }

    const deleted = await draft.deleteDraft();

    if (!deleted) {
      console.error(
        "Область сохранена, но черновик не удалось удалить"
      );
    }

    baseOffsetX = data.offsetX;
    baseOffsetY = data.offsetY;
    baseRotation = data.rotation;

    offsetXInput.value = 0;
    offsetYInput.value = 0;
    rotationInput.value = 0;

    updateCanvas();
  });

  initialize();
}
