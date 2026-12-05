import { draftApi } from "../editor/draftApi.js";
import { EditorHistoryWebSocket } from "./editorHistoryWebSocket.js";

export function editorHistory() {
    const URL_GET = "/api/admin/history";
    const URL_DELETE = "/api/admin/history";

    const tableBody = document.getElementById("history-body");

    if (!tableBody) {
        return;
    }

    let loading = false;

    function formatDate(value) {
        if (!value) {
            return "—";
        }

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) {
            return "—";
        }

        return date.toLocaleString("ru-RU");
    }

    function renderHistory(records) {
        tableBody.replaceChildren();

        if (!records || records.length === 0) {
            const row = document.createElement("tr");
            row.className = "history__empty";

            const cell = document.createElement("td");
            cell.colSpan = 4;
            cell.textContent = "Пока нет изменений";

            row.appendChild(cell);
            tableBody.appendChild(row);

            return;
        }

        for (const record of records) {
            const row = document.createElement("tr");
            row.dataset.id = record.id;

            const values = [
                record.offsetX,
                record.offsetY,
                record.rotation,
                formatDate(record.createdAt)
            ];

            for (const value of values) {
                const cell = document.createElement("td");
                cell.textContent = value ?? "—";
                row.appendChild(cell);
            }

            tableBody.appendChild(row);
        }
    }

    async function loadHistory() {
        if (loading) {
            return;
        }

        loading = true;

        try {
            const response = await draftApi.get(URL_GET);

            renderHistory(response.data ?? []);

        } finally {
            loading = false;
        }
    }

    async function deleteRecord(id) {
        const confirmed = confirm(
            "Удалить выбранную запись из истории?"
        );

        if (!confirmed) {
            return;
        }

        const response = await draftApi.delete(
            `${URL_DELETE}/${encodeURIComponent(id)}`
);

await loadHistory();
}

tableBody.addEventListener("contextmenu", event => {
  const cell = event.target.closest("td");

  if (!cell || !tableBody.contains(cell)) {
    return;
  }

  event.preventDefault();

  const row = cell.closest("tr");

  if (!row || row.classList.contains("history__empty")) {
    return;
  }

  const id = row.dataset.id;

  if (id) {
    deleteRecord(id);
  }
});

EditorHistoryWebSocket.setHistoryRefreshHandler(loadHistory);
EditorHistoryWebSocket.connect();

loadHistory();

return {
  loadHistory,
  disconnect: EditorHistoryWebSocket.disconnect
};
}
