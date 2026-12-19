function setupReportsDialog() {
  const dialog = document.getElementById("clearReportsDialog");
  const openButton = document.getElementById("openClearDialog");
  const cancelButton = document.getElementById("cancelClearDialog");

  if (!dialog || !openButton || !cancelButton) return;

  openButton.addEventListener("click", () => {
    if (!dialog.open) dialog.showModal();
  });

  cancelButton.addEventListener("click", () => dialog.close());

  dialog.addEventListener("click", event => {
    if (event.target === dialog) dialog.close();
  });

  dialog.addEventListener("cancel", event => {
    event.preventDefault();
    dialog.close();
  });

  const clearForm = dialog.querySelector("form");
  const confirmButton = clearForm?.querySelector('button[type="submit"]');

  clearForm?.addEventListener("submit", () => {
    if (confirmButton) {
      confirmButton.disabled = true;
      confirmButton.textContent = "Очистка";
    }
  });
}

function setupComparisonPointHighlight() {
  const rows = document.querySelectorAll(".comparison-point-row[data-point-index]");
  const svg = document.getElementById("comparisonSvg");

  if (!rows.length) return;

  rows.forEach(row => {
    row.addEventListener("click", () => {
      const index = row.dataset.pointIndex;

      document.querySelectorAll(".comparison-point-row.is-selected")
        .forEach(selected => selected.classList.remove("is-selected"));

      svg?.querySelectorAll("[data-point-index].is-selected")
        .forEach(selected => selected.classList.remove("is-selected"));

      row.classList.add("is-selected");

      const graphPoint = svg?.querySelector(`[data-point-index="${CSS.escape(index)}"]`);
      graphPoint?.classList.add("is-selected");

      graphPoint?.scrollIntoView({
        behavior: "smooth",
        block: "nearest",
        inline: "nearest"
      });
    });
  });
}

document.addEventListener("DOMContentLoaded", () => {
  setupReportsDialog();
  setupComparisonPointHighlight();
});
