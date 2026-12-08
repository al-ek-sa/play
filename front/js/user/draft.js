const DRAFT_URL = "/api/user/draft";

export function userDraft({ getInputs, onStatus = () => {} }) {
  let version = null;
  let timer = null;
  let restoring = false;
  let saving = false;
  let queued = false;
  let conflicted = false;
  let lastSaved = null;
  let interactionRevision = 0;

  if (!document.documentElement.dataset.userDraftInteractionListener) {
    document.addEventListener("input", event => {
      if (["field-x", "field-y", "field-r"].includes(event.target?.id)) {
        interactionRevision++;
      }
    });

    document.addEventListener("click", event => {
      if (event.target?.closest?.("#canvas")) {
        interactionRevision++;
      }
    });

    document.documentElement.dataset.userDraftInteractionListener = "true";
  }

  function inputs() {
    return getInputs();
  }

  function values() {
    const current = inputs();
    const number = input => {
      const raw = String(input?.value ?? "").trim().replace(",", ".");
      return raw === "" ? null : Number(raw);
    };
    return {
      x: number(current.xInput),
      y: number(current.yInput),
      r: number(current.rInput)
    };
  }

  async function load() {
    restoring = true;
    const revisionAtLoadStart = interactionRevision;

    try {
      const response = await fetch(DRAFT_URL, {
        credentials: "same-origin",
        headers: { Accept: "application/json" },
        cache: "no-store"
      });

      if (response.status === 404) {
        restoring = false;
        return false;
      }

      const data = await response.json().catch(() => null);
      if (!response.ok || !data) {
        restoring = false;
        onStatus(data?.message || "Не удалось восстановить черновик", "error");
        return false;
      }

      if (interactionRevision !== revisionAtLoadStart) {
        restoring = false;
        schedule();
        return false;
      }

      const current = inputs();
      if (!current.xInput || !current.yInput || !current.rInput) {
        restoring = false;
        onStatus("Поля черновика не найдены на странице", "error");
        return false;
      }

      current.xInput.value = data.x ?? "";
      current.yInput.value = data.y ?? "";
      current.rInput.value = data.r ?? "";
      version = Number(data.version);
      restoring = false;
      lastSaved = values();
      conflicted = false;

      window.dispatchEvent(new CustomEvent("user-draft-restored", {
        detail: { ...lastSaved }
      }));
      onStatus("Черновик восстановлен", "success");
      return true;
    } catch {
      restoring = false;
      onStatus("Не удалось связаться с сервером черновиков", "error");
      return false;
    }
  }

  async function save() {
    if (restoring || conflicted) return;
    if (saving) {
      queued = true;
      return;
    }

    const snapshot = values();
    if (![snapshot.x, snapshot.y, snapshot.r].every(
      value => value !== null && Number.isFinite(value)
    )) return;

    if (lastSaved && JSON.stringify(snapshot) === JSON.stringify(lastSaved)) return;

    saving = true;
    queued = false;
    let succeeded = false;

    try {
      const payload = { ...snapshot };
      if (version !== null && Number.isFinite(version)) payload.version = version;

      const response = await fetch(DRAFT_URL, {
        method: "POST",
        credentials: "same-origin",
        cache: "no-store",
        headers: {
          "Content-Type": "application/json",
          Accept: "application/json"
        },
        body: JSON.stringify(payload)
      });

      const data = await response.json().catch(() => null);

      if (response.status === 409) {
        conflicted = true;
        onStatus("Черновик изменён в другой вкладке. Перезагрузите страницу.", "error");
        return;
      }

      if (!response.ok || !data) {
        onStatus(data?.message || "Не удалось сохранить черновик", "error");
        return;
      }

      version = Number(data.version);
      lastSaved = snapshot;
      succeeded = true;
      onStatus("Черновик сохранён", "success");
    } catch {
      onStatus("Не удалось связаться с сервером черновиков", "error");
    } finally {
      saving = false;
      if (succeeded && (queued || JSON.stringify(values()) !== JSON.stringify(lastSaved))) {
        schedule();
      }
    }
  }

  function schedule() {
    if (restoring || conflicted) return;
    clearTimeout(timer);
    timer = setTimeout(() => { void save(); }, 800);
  }

  if (!document.documentElement.dataset.userDraftListeners) {
    document.addEventListener("input", event => {
      if (["field-x", "field-y", "field-r"].includes(event.target?.id)) {
        window.__userDraftSchedule?.();
      }
    });
    document.addEventListener("change", event => {
      if (["field-x", "field-y", "field-r"].includes(event.target?.id)) {
        window.__userDraftSchedule?.();
      }
    });
    document.documentElement.dataset.userDraftListeners = "true";
  }

  window.__userDraftSchedule = schedule;

  return { load, save, schedule };
}
