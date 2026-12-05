import { draftApi } from "./draftApi.js";

export function editorDraft({
                              offsetXInput,
                              offsetYInput,
                              rotationInput,
                              updateCanvas
                            }) {
  const URL_GET = "/api/admin/area/draft";
  const URL_PUT = "/api/admin/area/draft";
  const URL_DELETE = "/api/admin/area/draft";

  let saveTimer = null;
  let isRestoring = false;
  let lastSavedData = null;

  function getData() {
    return {
      offsetX: Number(offsetXInput.value),
      offsetY: Number(offsetYInput.value),
      rotation: Number(rotationInput.value)
    };
  }

  async function getDraft() {
    const response = await draftApi.get(URL_GET);

    if (!response.ok) {
      console.error("Ошибка загрузки черновика:", response);
      return;
    }

    const data = response.data;

    if (!data) {
      return;
    }

    isRestoring = true;

    offsetXInput.value = data.offsetX ?? 0;
    offsetYInput.value = data.offsetY ?? 0;
    rotationInput.value = data.rotation ?? 0;

    isRestoring = false;

    lastSavedData = getData();

    updateCanvas();
  }

  async function putDraft() {
    const data = getData();

    if (
      lastSavedData &&
      JSON.stringify(data) === JSON.stringify(lastSavedData)
    ) {
      return;
    }

    const response = await draftApi.put(URL_PUT, data);

    if (!response.ok) {
      console.error("Ошибка сохранения черновика:", response);
      return;
    }

    lastSavedData = data;
  }

  function scheduleSave() {
    if (isRestoring) {
      return;
    }

    clearTimeout(saveTimer);

    saveTimer = setTimeout(() => {
      putDraft();
    }, 1500);
  }

  async function deleteDraft() {
    clearTimeout(saveTimer);

    const response = await draftApi.delete(URL_DELETE);

    if (!response.ok) {
      console.error("Ошибка удаления черновика:", response);
      return false;
    }

    lastSavedData = null;

    return true;
  }

  offsetXInput.addEventListener("input", scheduleSave);
  offsetYInput.addEventListener("input", scheduleSave);
  rotationInput.addEventListener("input", scheduleSave);

  return {
    getDraft,
    putDraft,
    deleteDraft,
    getData
  };
}
