import { draftApi } from "./draftApi.js";

const DRAFT_URL = "/api/admin/draft";

export function editorDraft({
                              offsetXInput,
                              offsetYInput,
                              rotationInput,
                              updateCanvas,
                              clientId,
                              onStatus = () => {}
                            }) {
  let saveTimer = null;
  let restoring = false;
  let saving = false;
  let queued = false;
  let version = null;
  let lastSavedData = null;
  let pendingSave = Promise.resolve(true);
  let conflicted = false;

  function getData() {
    const number = input => input.value.trim() === "" ? 0 : Number(input.value);
    return {
      offsetX: number(offsetXInput),
      offsetY: number(offsetYInput),
      rotation: number(rotationInput)
    };
  }

  function sameData(left, right) {
    return left !== null && right !== null
      && left.offsetX === right.offsetX
      && left.offsetY === right.offsetY
      && left.rotation === right.rotation;
  }

  function setData(data) {
    restoring = true;
    try {
      offsetXInput.value = data.offsetX ?? 0;
      offsetYInput.value = data.offsetY ?? 0;
      rotationInput.value = data.rotation ?? 0;
    } finally {
      restoring = false;
    }
    updateCanvas();
  }

  async function getDraft() {
    restoring = true;
    let response;
    try {
      response = await draftApi.get(DRAFT_URL);
    } finally {
      restoring = false;
    }

    if (response.status === 404 && response.data?.code === "DRAFT_NOT_FOUND") {
      version = null;
      lastSavedData = null;
      return false;
    }

    if (!response.ok || !response.data) {
      onStatus(
        response.data?.message || `Не удалось загрузить черновик (HTTP ${response.status || "нет ответа"})`,
        "error"
      );
      return false;
    }

    version = Number(response.data.version);
    setData(response.data);
    lastSavedData = getData();
    conflicted = false;

    return true;
  }

  async function performSave(snapshot) {
    const payload = { ...snapshot };
    if (version !== null) payload.version = version;
    if (typeof clientId === "string" && clientId.length > 0) {
      payload.clientId = clientId;
    }

    const response = await draftApi.post(DRAFT_URL, payload);
    if (!response.ok) {
      if (response.status === 409) {
        conflicted = true;
        onStatus(
          response.data?.message || "Черновик изменён в другой вкладке. Перезагрузите страницу, чтобы получить актуальную версию.",
          "error"
        );
      } else {
        const detail = response.data?.message || response.reason || "Неизвестная ошибка";
        onStatus(`Не удалось сохранить черновик (HTTP ${response.status || "нет ответа"}): ${detail}`, "error");
      }
      return false;
    }

    version = Number(response.data.version);
    lastSavedData = { ...snapshot };
    conflicted = false;

    return true;
  }

  async function saveDraft() {
    if (restoring || conflicted) return false;
    if (saving) {
      queued = true;
      return pendingSave;
    }

    const snapshot = getData();
    if (![snapshot.offsetX, snapshot.offsetY, snapshot.rotation].every(Number.isFinite)) {
      onStatus("Введите корректные числовые значения", "error");
      return false;
    }
    if (sameData(snapshot, lastSavedData)) return true;

    saving = true;
    queued = false;
    pendingSave = (async () => {
      let succeeded = false;
      try {
        succeeded = await performSave(snapshot);
        return succeeded;
      } finally {
        saving = false;
        const changedDuringRequest = !sameData(getData(), lastSavedData);
        if (succeeded && (queued || changedDuringRequest) && !conflicted) {
          queued = false;
          await saveDraft();
        }
      }
    })();

    return pendingSave;
  }

  function scheduleSave() {
    if (restoring) return;

    updateCanvas();
    if (conflicted) return;

    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => {
      saveTimer = null;
      void saveDraft();
    }, 500);
  }

  async function flush() {
    clearTimeout(saveTimer);
    saveTimer = null;

    if (saving) {
      const completed = await pendingSave;
      if (!completed) return false;
    }

    if (conflicted) return false;
    const current = getData();
    if (![current.offsetX, current.offsetY, current.rotation].every(Number.isFinite)) {
      onStatus("Введите корректные числовые значения", "error");
      return false;
    }

    if (sameData(current, lastSavedData)) return true;
    return saveDraft();
  }

  function invalidate(message = "Черновик изменён в другой вкладке. Перезагрузите страницу.") {
    clearTimeout(saveTimer);
    saveTimer = null;
    conflicted = true;
    queued = false;
    onStatus(message, "error");
  }

  async function resetAfterPublish() {
    clearTimeout(saveTimer);
    saveTimer = null;
    conflicted = false;
    queued = false;

    version = null;
    lastSavedData = null;
    return saveDraft();
  }

  offsetXInput.addEventListener("input", scheduleSave);
  offsetYInput.addEventListener("input", scheduleSave);
  rotationInput.addEventListener("input", scheduleSave);

  return { getDraft, saveDraft, scheduleSave, flush, resetAfterPublish, invalidate, getData };
}
