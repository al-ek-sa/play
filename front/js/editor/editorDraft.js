import { draftApi } from "./draftApi.js";

const DRAFT_URL = "/api/admin/draft";

export function editorDraft({ offsetXInput, offsetYInput, rotationInput, updateCanvas, onStatus = () => {} }) {
  let saveTimer = null;
  let restoring = false;
  let saving = false;
  let queued = false;
  let version = null;
  let lastSavedData = null;
  let pendingSave = Promise.resolve();
  let conflicted = false;

  function getData() {
    return {
      offsetX: Number(offsetXInput.value || 0),
      offsetY: Number(offsetYInput.value || 0),
      rotation: Number(rotationInput.value || 0)
    };
  }

  function setData(data) {
    restoring = true;
    offsetXInput.value = data.offsetX ?? 0;
    offsetYInput.value = data.offsetY ?? 0;
    rotationInput.value = data.rotation ?? 0;
    restoring = false;
    updateCanvas();
  }

  async function getDraft() {
    restoring = true;
    const response = await draftApi.get(DRAFT_URL);
    restoring = false;

    if (response.status === 404) {
      version = null;
      lastSavedData = null;
      return false;
    }

    if (!response.ok || !response.data) {
      onStatus(response.data?.message || "Не удалось загрузить черновик", "error");
      return false;
    }

    version = Number(response.data.version);
    setData(response.data);
    lastSavedData = getData();
    conflicted = false;
    onStatus("Черновик восстановлен", "success");
    return true;
  }

  async function performSave(snapshot) {
    const payload = { ...snapshot };
    if (version !== null) payload.version = version;

    const response = await draftApi.post(DRAFT_URL, payload);
    if (!response.ok) {
      if (response.status === 409) {
        conflicted = true;
        onStatus("Черновик изменён в другой вкладке. Перезагрузите страницу, чтобы получить актуальную версию.", "error");
      } else {
        onStatus(response.data?.message || "Не удалось сохранить черновик", "error");
      }
      return false;
    }

    version = Number(response.data.version);
    lastSavedData = snapshot;
    conflicted = false;
    onStatus("Черновик сохранён", "success");
    return true;
  }

  async function saveDraft() {
    if (restoring || conflicted) return false;
    if (saving) {
      queued = true;
      return pendingSave;
    }

    const snapshot = getData();
    if (lastSavedData && JSON.stringify(snapshot) === JSON.stringify(lastSavedData)) return true;

    saving = true;
    queued = false;
    pendingSave = (async () => {
      let succeeded = false;
      try {
        succeeded = await performSave(snapshot);
        return succeeded;
      } finally {
        saving = false;
        const changedDuringRequest = JSON.stringify(getData()) !== JSON.stringify(lastSavedData);
        if (succeeded && (queued || changedDuringRequest) && !conflicted) {
          queued = false;
          await saveDraft();
        }
      }
    })();

    return pendingSave;
  }

  function scheduleSave() {
    if (restoring || conflicted) return;
    updateCanvas();
    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => {
      saveTimer = null;
      void saveDraft();
    }, 900);
  }

  async function flush() {
    const hadPendingChange = saveTimer !== null;
    clearTimeout(saveTimer);
    if (saving) await pendingSave;

    const changed = lastSavedData
      ? JSON.stringify(getData()) !== JSON.stringify(lastSavedData)
      : hadPendingChange;

    if (!conflicted && changed) await saveDraft();
    clearTimeout(saveTimer);
  }

  function resetAfterPublish() {
    clearTimeout(saveTimer);
    version = null;
    lastSavedData = getData();
    conflicted = false;
    queued = false;
    onStatus("Область опубликована. Черновик очищен.", "success");
  }

  offsetXInput.addEventListener("input", scheduleSave);
  offsetYInput.addEventListener("input", scheduleSave);
  rotationInput.addEventListener("input", scheduleSave);

  return { getDraft, saveDraft, scheduleSave, flush, resetAfterPublish, getData };
}
