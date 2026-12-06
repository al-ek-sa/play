import { draftApi } from "../editor/draftApi.js";
import { EditorHistoryWebSocket } from "./editorHistoryWebSocket.js";

export function editorHistory() {
  const tableBody = document.getElementById("admin-area-history-body");
  if (!tableBody) return null;

  const HISTORY_URL = "/api/admin/history";
  const PAGE_SIZE = 5;
  const pagination = document.getElementById("admin-area-history-pagination");
  const previousButton = document.getElementById("admin-area-history-prev");
  const nextButton = document.getElementById("admin-area-history-next");
  const pageStatus = document.getElementById("admin-area-history-page");
  let allRecords = [];
  let currentPage = 1;
  let loading = false;
  let refreshRequested = false;

  function renderPagination() {
    const pageCount = Math.max(1, Math.ceil(allRecords.length / PAGE_SIZE));
    currentPage = Math.min(Math.max(1, currentPage), pageCount);
    if (pagination) pagination.hidden = allRecords.length <= PAGE_SIZE;
    if (previousButton) previousButton.disabled = currentPage <= 1;
    if (nextButton) nextButton.disabled = currentPage >= pageCount;
    if (pageStatus) pageStatus.textContent = `Страница ${currentPage} из ${pageCount}`;
  }

  function formatDate(value) {
    if (!value) return "—";
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString("ru-RU");
  }

  function renderMessage(message) {
    tableBody.replaceChildren();
    const row = tableBody.insertRow();
    row.className = "history__empty";
    const cell = row.insertCell();
    cell.colSpan = 6;
    cell.textContent = message;
  }

  function render(records) {
    allRecords = Array.isArray(records) ? records : [];
    tableBody.replaceChildren();
    if (allRecords.length === 0) {
      renderMessage("Опубликованных версий пока нет");
      renderPagination();
      return;
    }

    const pageCount = Math.max(1, Math.ceil(allRecords.length / PAGE_SIZE));
    currentPage = Math.min(Math.max(1, currentPage), pageCount);
    const firstVersion = Math.min(...allRecords.map(record => Number(record.version)));
    const displayVersion = record => Number(record.version) - firstVersion + 1;
    const start = (currentPage - 1) * PAGE_SIZE;
    const visibleRecords = allRecords.slice(start, start + PAGE_SIZE);

    for (const record of visibleRecords) {
      const row = tableBody.insertRow();
      row.dataset.version = String(record.version);

      const values = [
        displayVersion(record),
        record.offsetX,
        record.offsetY,
        record.rotation,
        formatDate(record.createdAt)
      ];

      for (const value of values) {
        const cell = row.insertCell();
        cell.textContent = value ?? "—";
      }

      const actionCell = row.insertCell();
      const deleteButton = document.createElement("button");
      deleteButton.type = "button";
      deleteButton.className = "history__delete-button";
      deleteButton.textContent = "Удалить";
      deleteButton.addEventListener("click", () => void deleteVersion(record.version, deleteButton));
      actionCell.appendChild(deleteButton);

      if (record.active) row.classList.add("history__row--active");
    }
    renderPagination();
  }

  async function loadHistory() {
    if (loading) {
      refreshRequested = true;
      return;
    }

    loading = true;
    try {
      const response = await draftApi.get(HISTORY_URL);
      if (!response.ok) {
        renderMessage(
          response.data?.message
            ? `${response.data.message} (HTTP ${response.status})`
            : `Не удалось загрузить историю версий (HTTP ${response.status || "нет ответа"})`
        );
        return;
      }
      render(response.data);
    } catch (error) {
      console.error("Loading area version history failed:", error);
      renderMessage("Ошибка загрузки истории версий");
    } finally {
      loading = false;
      if (refreshRequested) {
        refreshRequested = false;
        void loadHistory();
      }
    }
  }

  async function deleteVersion(version, button) {
    if (!window.confirm(`Удалить версию области №${version}?`)) return;

    button.disabled = true;
    try {
      const response = await draftApi.delete(
        `${HISTORY_URL}?version=${encodeURIComponent(version)}`
      );
      if (!response.ok) {
        window.alert(
          response.data?.message ||
          `Не удалось удалить версию (HTTP ${response.status || "нет ответа"})`
        );
        return;
      }
      await loadHistory();
    } finally {
      button.disabled = false;
    }
  }

  previousButton?.addEventListener("click", () => {
    if (currentPage > 1) {
      currentPage -= 1;
      render(allRecords);
    }
  });

  nextButton?.addEventListener("click", () => {
    const pageCount = Math.ceil(allRecords.length / PAGE_SIZE);
    if (currentPage < pageCount) {
      currentPage += 1;
      render(allRecords);
    }
  });

  EditorHistoryWebSocket.setHistoryRefreshHandler(loadHistory);
  EditorHistoryWebSocket.connect();
  void loadHistory();

  return {
    loadHistory,
    disconnect: EditorHistoryWebSocket.disconnect
  };
}
