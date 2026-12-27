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
}

function setupComparisonPagination() {
  const table = document.getElementById("changedPointsTable");
  const pagination = document.getElementById("comparisonPagination");
  const pageInfo = document.getElementById("pointsPageInfo");
  const previousButton = document.getElementById("pointsPrevPage");
  const nextButton = document.getElementById("pointsNextPage");

  if (!table || !pagination || !pageInfo ||
    !previousButton || !nextButton) {
    return;
  }

  const rows = Array.from(
    table.querySelectorAll("tbody tr.comparison-point-row")
  );

  const pageSize = 10;
  const pageCount = Math.max(1, Math.ceil(rows.length / pageSize));

  let currentPage = 1;

  if (rows.length === 0) {
    pagination.hidden = true;
    return;
  }

  pagination.hidden = false;

  function renderPage() {
    const firstIndex = (currentPage - 1) * pageSize;
    const lastIndex = firstIndex + pageSize;

    rows.forEach((row, index) => {
      row.hidden = index < firstIndex || index >= lastIndex;
    });

    pageInfo.textContent =
      `Страница ${currentPage} из ${pageCount}`;

    previousButton.disabled = currentPage === 1;
    nextButton.disabled = currentPage === pageCount;

    const selectedRow = table.querySelector(
      ".comparison-point-row.is-selected"
    );

    if (selectedRow && selectedRow.hidden) {
      selectedRow.classList.remove("is-selected");
      clearSelectedGraphPoints();
    }
  }

  previousButton.addEventListener("click", () => {
    if (currentPage > 1) {
      currentPage--;
      renderPage();
    }
  });

  nextButton.addEventListener("click", () => {
    if (currentPage < pageCount) {
      currentPage++;
      renderPage();
    }
  });

  renderPage();
}

function setupReportsPagination() {
  const table = document.getElementById("reportsTable");
  const pagination = document.getElementById("reportsPagination");
  const pageInfo = document.getElementById("reportsPageInfo");
  const previousButton = document.getElementById("reportsPrevPage");
  const nextButton = document.getElementById("reportsNextPage");

  if (!table || !pagination || !pageInfo ||
    !previousButton || !nextButton) {
    return;
  }

  const rows = Array.from(
    table.querySelectorAll("tbody tr")
  );

  const pageSize = 10;
  const pageCount = Math.max(1, Math.ceil(rows.length / pageSize));

  let currentPage = 1;

  if (rows.length <= pageSize) {
    pagination.hidden = true;
    return;
  }

  pagination.hidden = false;

  function renderPage() {
    const firstIndex = (currentPage - 1) * pageSize;
    const lastIndex = firstIndex + pageSize;

    rows.forEach((row, index) => {
      row.hidden = index < firstIndex || index >= lastIndex;
    });

    pageInfo.textContent =
      `Страница ${currentPage} из ${pageCount}`;

    previousButton.disabled = currentPage === 1;
    nextButton.disabled = currentPage === pageCount;
  }

  previousButton.addEventListener("click", () => {
    if (currentPage > 1) {
      currentPage--;
      renderPage();
    }
  });

  nextButton.addEventListener("click", () => {
    if (currentPage < pageCount) {
      currentPage++;
      renderPage();
    }
  });

  renderPage();
}

function setupVersionsCarousel() {
  const viewport = document.getElementById("versionsViewport");
  const previousButton = document.getElementById("versionsPrev");
  const nextButton = document.getElementById("versionsNext");

  if (!viewport || !previousButton || !nextButton) return;

  function updateButtons() {
    const maxScroll = Math.max(
      0,
      viewport.scrollWidth - viewport.clientWidth
    );

    const canScroll = maxScroll > 1;

    previousButton.disabled =
      !canScroll || viewport.scrollLeft <= 1;

    nextButton.disabled =
      !canScroll || viewport.scrollLeft >= maxScroll - 1;
  }

  previousButton.addEventListener("click", () => {
    viewport.scrollBy({
      left: -viewport.clientWidth * 0.72,
      behavior: "smooth"
    });
  });

  nextButton.addEventListener("click", () => {
    viewport.scrollBy({
      left: viewport.clientWidth * 0.72,
      behavior: "smooth"
    });
  });

  viewport.addEventListener("scroll", updateButtons, {
    passive: true
  });

  window.addEventListener("resize", updateButtons);

  updateButtons();
}

function clearSelectedGraphPoints() {
  document.querySelectorAll(
    "#comparisonSvg [data-point-index].is-selected, " +
    "#areaOneSvg [data-point-index].is-selected, " +
    "#areaTwoSvg [data-point-index].is-selected"
  ).forEach(point => {
    point.classList.remove("is-selected");
  });
}

function setupComparisonPointHighlight() {
  const rows = document.querySelectorAll(
    ".comparison-point-row[data-point-index]"
  );

  if (!rows.length) return;

  rows.forEach(row => {
    row.addEventListener("click", () => {
      const index = row.dataset.pointIndex;

      document.querySelectorAll(
        ".comparison-point-row.is-selected"
      ).forEach(selected => {
        selected.classList.remove("is-selected");
      });

      clearSelectedGraphPoints();

      row.classList.add("is-selected");

      const selectors = [
        "#comparisonSvg",
        "#areaOneSvg",
        "#areaTwoSvg"
      ];

      let firstSelectedPoint = null;

      selectors.forEach(selector => {
        const graphPoint = document.querySelector(
          `${selector} [data-point-index="${CSS.escape(index)}"]`
        );

        if (graphPoint) {
          graphPoint.classList.add("is-selected");
          firstSelectedPoint ??= graphPoint;
        }
      });

      firstSelectedPoint?.scrollIntoView({
        behavior: "smooth",
        block: "nearest",
        inline: "nearest"
      });
    });
  });
}

document.addEventListener("DOMContentLoaded", () => {
  setupReportsDialog();
  setupComparisonPagination();
  setupReportsPagination();
  setupVersionsCarousel();
  setupComparisonPointHighlight();
});
