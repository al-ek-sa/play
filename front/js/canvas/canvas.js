const canvasTransforms = new WeakMap();
const canvasInstances = new WeakMap();

const X_MIN = -4;
const X_MAX = 4;
const Y_MIN = -3;
const Y_MAX = 5;
const PLOT_PADDING = 30;
const GRID_INTERVAL = 1;

function storageKey(canvasElement, key) {
  return canvasElement.id === "canvas"
    ? key
    : `${canvasElement.id}:${key}`;
}

function getTransform(canvasElement) {
  let transform = canvasTransforms.get(canvasElement);

  if (transform) {
    return transform;
  }

  transform = {
    scale: 1,
    panX: 0,
    panY: 0
  };

  try {
    const savedScale = Number(
      sessionStorage.getItem(storageKey(canvasElement, "SCALE"))
    );

    if (Number.isFinite(savedScale) && savedScale > 0) {
      transform.scale = Math.max(0.25, Math.min(8, savedScale));
    }

    const savedPan = JSON.parse(
      sessionStorage.getItem(storageKey(canvasElement, "OFFSET"))
    );

    if (
      savedPan &&
      Number.isFinite(savedPan.x) &&
      Number.isFinite(savedPan.y)
    ) {
      transform.panX = savedPan.x;
      transform.panY = savedPan.y;
    }
  } catch {
    transform = {
      scale: 1,
      panX: 0,
      panY: 0
    };
  }

  canvasTransforms.set(canvasElement, transform);

  return transform;
}

function color(name) {
  return getComputedStyle(document.body)
    .getPropertyValue(name)
    .trim();
}

function lastVersion(canvasElement) {
  try {
    return JSON.parse(
      sessionStorage.getItem(
        storageKey(canvasElement, "LAST_VERSION")
      )
    );
  } catch {
    return null;
  }
}

function getGeometry(canvasElement, transform) {
  const width = canvasElement.width;
  const height = canvasElement.height;

  const availableWidth = Math.max(
    1,
    width - PLOT_PADDING * 2
  );

  const availableHeight = Math.max(
    1,
    height - PLOT_PADDING * 2
  );

  const baseStep = Math.min(
    availableWidth / (X_MAX - X_MIN),
    availableHeight / (Y_MAX - Y_MIN)
  );

  const step = baseStep * transform.scale;

  return {
    width,
    height,
    step,
    cx: width / 2 + transform.panX,
    cy: PLOT_PADDING + Y_MAX * step + transform.panY,
    baseStep
  };
}

export function setCanvasMode(canvasElement, mode) {
  if (
    !canvasElement ||
    !["add-point", "navigation"].includes(mode)
  ) {
    return;
  }

  canvasElement.dataset.mode = mode;

  canvasElement.style.cursor =
    mode === "navigation" ? "grab" : "crosshair";
}

export function canvasCoordinates(canvasElement, event) {
  if (!canvasElement || !event) {
    return null;
  }

  const rect = canvasElement.getBoundingClientRect();

  if (!rect.width || !rect.height) {
    return null;
  }

  const style = getComputedStyle(canvasElement);

  const borderLeft = Number.parseFloat(style.borderLeftWidth) || 0;
  const borderRight = Number.parseFloat(style.borderRightWidth) || 0;
  const borderTop = Number.parseFloat(style.borderTopWidth) || 0;
  const borderBottom = Number.parseFloat(style.borderBottomWidth) || 0;

  const paddingLeft = Number.parseFloat(style.paddingLeft) || 0;
  const paddingRight = Number.parseFloat(style.paddingRight) || 0;
  const paddingTop = Number.parseFloat(style.paddingTop) || 0;
  const paddingBottom = Number.parseFloat(style.paddingBottom) || 0;

  const contentLeft = rect.left + borderLeft + paddingLeft;
  const contentTop = rect.top + borderTop + paddingTop;

  const contentWidth =
    rect.width -
    borderLeft -
    borderRight -
    paddingLeft -
    paddingRight;

  const contentHeight =
    rect.height -
    borderTop -
    borderBottom -
    paddingTop -
    paddingBottom;

  if (contentWidth <= 0 || contentHeight <= 0) {
    return null;
  }

  const pixelX =
    (event.clientX - contentLeft) *
    (canvasElement.width / contentWidth);

  const pixelY =
    (event.clientY - contentTop) *
    (canvasElement.height / contentHeight);

  const transform = getTransform(canvasElement);
  const geometry = getGeometry(canvasElement, transform);

  if (!Number.isFinite(geometry.step) || geometry.step <= 0) {
    return null;
  }

  return {
    x: (pixelX - geometry.cx) / geometry.step,
    y: (geometry.cy - pixelY) / geometry.step
  };
}

export function canvas(name) {
  const canvasElement = document.getElementById(name);

  if (!canvasElement) {
    return null;
  }

  // Не создаём повторные обработчики для одного canvas.
  const existing = canvasInstances.get(canvasElement);

  if (existing) {
    return existing;
  }

  const ctx = canvasElement.getContext("2d");

  if (!ctx) {
    return null;
  }

  const transform = getTransform(canvasElement);

  let currentState = {
    x: undefined,
    y: undefined,
    r: 5,
    isCorrect: false,
    areaOffsetX: 0,
    areaOffsetY: 0,
    rotation: 0,
    areaVersion: null
  };

  function redraw() {
    draw(currentState);
  }

  if (canvasElement.dataset.zoom !== "true") {
    canvasElement.dataset.zoom = "true";

    canvasElement.dataset.mode =
      canvasElement.dataset.mode || "add-point";

    canvasElement.style.touchAction = "none";

    // Масштабирование доступно независимо от режима canvas.
    canvasElement.addEventListener(
      "wheel",
      event => {
        event.preventDefault();

        transform.scale *=
          event.deltaY < 0 ? 1.1 : 1 / 1.1;

        transform.scale = Math.max(
          0.25,
          Math.min(8, transform.scale)
        );

        try {
          sessionStorage.setItem(
            storageKey(canvasElement, "SCALE"),
            String(transform.scale)
          );
        } catch {
          console.warn("Не удалось сохранить масштаб");
        }

        redraw();
      },
      { passive: false }
    );

    let dragging = false;

    let lastMouseX = 0;
    let lastMouseY = 0;

    canvasElement.addEventListener("pointerdown", event => {
      if (canvasElement.dataset.mode !== "navigation") {
        return;
      }

      dragging = true;

      lastMouseX = event.clientX;
      lastMouseY = event.clientY;

      canvasElement.setPointerCapture(event.pointerId);
      canvasElement.style.cursor = "grabbing";
    });

    canvasElement.addEventListener("pointermove", event => {
      if (!dragging) {
        return;
      }

      const rect = canvasElement.getBoundingClientRect();

      if (!rect.width || !rect.height) {
        return;
      }

      transform.panX +=
        (event.clientX - lastMouseX) *
        canvasElement.width / rect.width;

      transform.panY +=
        (event.clientY - lastMouseY) *
        canvasElement.height / rect.height;

      lastMouseX = event.clientX;
      lastMouseY = event.clientY;

      redraw();
    });

    function stopDragging() {
      if (!dragging) {
        return;
      }

      dragging = false;

      canvasElement.style.cursor =
        canvasElement.dataset.mode === "navigation"
          ? "grab"
          : "crosshair";

      try {
        sessionStorage.setItem(
          storageKey(canvasElement, "OFFSET"),
          JSON.stringify({
            x: transform.panX,
            y: transform.panY
          })
        );
      } catch {
        console.warn(
          "Не удалось сохранить положение плоскости"
        );
      }
    }

    canvasElement.addEventListener("pointerup", stopDragging);
    canvasElement.addEventListener("pointercancel", stopDragging);
    canvasElement.addEventListener(
      "lostpointercapture",
      stopDragging
    );
  }

  function draw(state) {
    const {
      x,
      y,
      r,
      isCorrect,
      areaOffsetX,
      areaOffsetY,
      rotation,
      areaVersion
    } = state;

    const geometry = getGeometry(canvasElement, transform);

    const {
      width,
      height,
      step,
      cx,
      cy
    } = geometry;

    const safeR =
      Number.isFinite(r) && r > 0 ? r : 5;

    const full = safeR * step;
    const half = safeR / 2 * step;

    ctx.clearRect(0, 0, width, height);

    ctx.lineWidth = 1;
    ctx.globalAlpha = 1;
    ctx.setLineDash([]);

    // Сетка.
    ctx.strokeStyle =
      color("--grid") || "rgba(160, 0, 0, 0.15)";

    const gridStep = step * GRID_INTERVAL;

    if (gridStep > 2) {
      const startX =
        ((cx % gridStep) + gridStep) % gridStep;

      const startY =
        ((cy % gridStep) + gridStep) % gridStep;

      ctx.beginPath();

      for (
        let gx = startX;
        gx <= width;
        gx += gridStep
      ) {
        ctx.moveTo(gx, 0);
        ctx.lineTo(gx, height);
      }

      for (
        let gy = startY;
        gy <= height;
        gy += gridStep
      ) {
        ctx.moveTo(0, gy);
        ctx.lineTo(width, gy);
      }

      ctx.stroke();
    }

    // Координатные оси.
    ctx.strokeStyle = color("#A00000") || "#a00000";
    ctx.fillStyle = ctx.strokeStyle;

    ctx.beginPath();

    ctx.moveTo(0, cy);
    ctx.lineTo(width, cy);

    ctx.moveTo(width - 8, cy - 5);
    ctx.lineTo(width, cy);
    ctx.lineTo(width - 8, cy + 5);

    ctx.moveTo(cx, height);
    ctx.lineTo(cx, 0);

    ctx.moveTo(cx - 5, 8);
    ctx.lineTo(cx, 0);
    ctx.lineTo(cx + 5, 8);

    ctx.stroke();

    ctx.font = "13px Arial";

    ctx.textAlign = "right";
    ctx.fillText("x", width - 6, cy + 18);

    ctx.textAlign = "left";
    ctx.fillText("y", cx + 9, 14);

    // Область.
    ctx.save();

    ctx.translate(
      cx + (Number(areaOffsetX) || 0) * step,
      cy - (Number(areaOffsetY) || 0) * step
    );

    ctx.rotate(
      -(Number(rotation) || 0) * Math.PI / 180
    );

    function fillArea(drawShape) {
      drawShape();

      ctx.globalAlpha = 0.2;
      ctx.fill();

      ctx.globalAlpha = 1;
      ctx.setLineDash([]);

      ctx.stroke();
    }

    // Квадрат.
    fillArea(() => {
      ctx.beginPath();
      ctx.rect(0, 0, full, full);
    });

    // Треугольник.
    fillArea(() => {
      ctx.beginPath();

      ctx.moveTo(0, 0);
      ctx.lineTo(-full, 0);
      ctx.lineTo(0, full);

      ctx.closePath();
    });

    // Четверть круга.
    fillArea(() => {
      ctx.beginPath();

      ctx.moveTo(0, 0);

      ctx.arc(
        0,
        0,
        half,
        0,
        -Math.PI / 2,
        true
      );

      ctx.closePath();
    });

    // Деления.
    const marks = [
      { value: safeR, text: "R" },
      { value: safeR / 2, text: "R/2" },
      { value: -safeR / 2, text: "-R/2" },
      { value: -safeR, text: "-R" }
    ];

    ctx.lineWidth = 2;
    ctx.beginPath();

    marks.forEach(mark => {
      const shift = mark.value * step;

      ctx.moveTo(shift, -6);
      ctx.lineTo(shift, 6);

      ctx.moveTo(-6, -shift);
      ctx.lineTo(6, -shift);
    });

    ctx.stroke();

    ctx.lineWidth = 1;
    ctx.font = "12px Arial";

    marks.forEach(mark => {
      const shift = mark.value * step;

      ctx.textAlign = "center";
      ctx.fillText(mark.text, shift, 19);

      ctx.textAlign = "right";
      ctx.fillText(mark.text, -9, -shift + 4);
    });

    ctx.restore();

    // Номер версии области.
    if (
      areaVersion !== null &&
      areaVersion !== undefined &&
      areaVersion !== ""
    ) {
      ctx.save();

      ctx.globalAlpha = 0.75;
      ctx.fillStyle =
        color("#A00000") || "#a00000";

      ctx.font = "12px Arial";
      ctx.textAlign = "right";

      ctx.fillText(
        `Версия области: ${areaVersion}`,
        width - 12,
        18
      );

      ctx.restore();
    }

    // Точка.
    if (
      Number.isFinite(x) &&
      Number.isFinite(y)
    ) {
      ctx.fillStyle =
        isCorrect === "pending"
          ? color("--muted") || "#888"
          : isCorrect
            ? color("--ok") || "#16803c"
            : color("--miss") || "#a00000";

      ctx.beginPath();

      ctx.arc(
        cx + x * step,
        cy - y * step,
        4.5,
        0,
        Math.PI * 2
      );

      ctx.fill();
    }

    ctx.globalAlpha = 1;
    ctx.setLineDash([]);
    ctx.lineWidth = 1;
  }

  function drawCanvas(
    x,
    y,
    r,
    isCorrect,
    areaOffsetX = 0,
    areaOffsetY = 0,
    rotation = 0,
    areaVersion = null,
    persist = true
  ) {
    currentState = {
      x,
      y,
      r,
      isCorrect,
      areaOffsetX,
      areaOffsetY,
      rotation,
      areaVersion
    };

    if (persist) {
      try {
        sessionStorage.setItem(
          storageKey(canvasElement, "LAST_VERSION"),
          JSON.stringify({
            x,
            y,
            r,
            ans: isCorrect,
            offsetX: areaOffsetX,
            offsetY: areaOffsetY,
            rotation,
            version: areaVersion
          })
        );
      } catch {
        console.warn(
          "Не удалось сохранить состояние плоскости"
        );
      }
    }

    draw(currentState);
  }

  const saved = lastVersion(canvasElement);

  if (saved) {
    drawCanvas(
      saved.x,
      saved.y,
      saved.r,
      saved.ans,
      saved.offsetX ?? 0,
      saved.offsetY ?? 0,
      saved.rotation ?? 0,
      saved.version ?? null,
      false
    );
  } else {
    drawCanvas(
      undefined,
      undefined,
      5,
      false,
      0,
      0,
      0,
      null,
      false
    );
  }

  if ("ResizeObserver" in window) {
    const observer = new ResizeObserver(() => {
      redraw();
    });

    observer.observe(canvasElement);
  }

  canvasInstances.set(canvasElement, drawCanvas);

  return drawCanvas;
}
