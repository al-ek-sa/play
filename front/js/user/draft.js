const DRAFT_URL = "/api/user/draft";

export function userDraft({ xInput, yInput, rInput, onStatus = () => {} }) {
  let version = null;
  let timer = null;
  let restoring = false;
  let saving = false;
  let queued = false;
  let conflicted = false;
  let lastSaved = null;

  function values() {
    const number = input => {
      const raw = String(input.value).trim().replace(",", ".");
      return raw === "" ? null : Number(raw);
    };
    return { x: number(xInput), y: number(yInput), r: number(rInput) };
  }

  async function load() {
    restoring = true;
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

      
      xInput.value = data.x ?? "";
      yInput.value = data.y ?? "";
      rInput.value = data.r ?? "";
      restoring = false;
      version = Number(data.version);
      lastSaved = values();
      conflicted = false;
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
    if (saving) { queued = true; return; }
    const snapshot = values();
    if (![snapshot.x, snapshot.y, snapshot.r].every(value => value !== null && Number.isFinite(value))) return;
    if (lastSaved && JSON.stringify(snapshot) === JSON.stringify(lastSaved)) return;

    saving = true;
    queued = false;
    let succeeded = false;
    try {
      const payload = { ...snapshot };
      if (version !== null) payload.version = version;
      const response = await fetch(DRAFT_URL, {
        method: "POST",
        credentials: "same-origin",
        cache: "no-store",
        headers: { "Content-Type": "application/json", Accept: "application/json" },
        body: JSON.stringify(payload)
      });
      const data = await response.json().catch(() => null);
      if (response.status === 409) {
        conflicted = true;
        onStatus("Черновик изменён в другой вкладке. Перезагрузите страницу.", "error");
        return;
      }
      if (!response.ok) {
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
      if (succeeded && (queued || JSON.stringify(values()) !== JSON.stringify(lastSaved))) schedule();
    }
  }

  function schedule() {
    if (restoring || conflicted) return;
    clearTimeout(timer);
    timer = setTimeout(() => { void save(); }, 800);
  }

  for (const input of [xInput, yInput, rInput]) {
    input.addEventListener("input", schedule);
    input.addEventListener("change", schedule);
  }

  return { load, save, schedule };
}
