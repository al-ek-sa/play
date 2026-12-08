const canvasTransforms = new WeakMap();

const VISIBLE_COORDINATE_RANGE = 200;
const GRID_INTERVAL = 1;

function storageKey(canvasElement, key) {
  return canvasElement.id === "canvas" ? key : `${canvasElement.id}:${key}`;
}

function getTransform(canvasElement) {
  let transform = canvasTransforms.get(canvasElement);
  if (transform) return transform;

  transform = { scale: 1, panX: 0, panY: 0 };
  try {
    const savedScale = Number(sessionStorage.getItem(storageKey(canvasElement, "SCALE")));
    if (Number.isFinite(savedScale) && savedScale > 0) transform.scale = savedScale;

    const savedPan = JSON.parse(sessionStorage.getItem(storageKey(canvasElement, "OFFSET")));
    if (savedPan && Number.isFinite(savedPan.x) && Number.isFinite(savedPan.y)) {
      transform.panX = savedPan.x;
      transform.panY = savedPan.y;
    }
  } catch {
    transform = { scale: 1, panX: 0, panY: 0 };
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
    return JSON.parse(sessionStorage.getItem(storageKey(canvasElement, "LAST_VERSION")));
  } catch {
    return null;
  }
}

export function setCanvasMode(canvasElement, mode) {
  if (!canvasElement || !["add-point", "navigation"].includes(mode)) return;
  canvasElement.dataset.mode = mode;
  canvasElement.style.cursor = mode === "navigation" ? "grab" : "crosshair";
}

export function canvasCoordinates(canvasElement, event) {
  if (!canvasElement || !event) return null;

  const rect = canvasElement.getBoundingClientRect();
  if (!rect.width || !rect.height) return null;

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
  const contentWidth = rect.width
    - borderLeft - borderRight - paddingLeft - paddingRight;
  const contentHeight = rect.height
    - borderTop - borderBottom - paddingTop - paddingBottom;

  if (contentWidth <= 0 || contentHeight <= 0) return null;

  const pixelX = (event.clientX - contentLeft)
    * (canvasElement.width / contentWidth);
  const pixelY = (event.clientY - contentTop)
    * (canvasElement.height / contentHeight);

  const transform = getTransform(canvasElement);
  const step = (canvasElement.width / (VISIBLE_COORDINATE_RANGE * 2))
    * transform.scale;

  if (!Number.isFinite(step) || step <= 0) return null;

  const centerX = canvasElement.width / 2 + transform.panX;
  const centerY = canvasElement.height / 2 + transform.panY;

  return {
    x: (pixelX - centerX) / step,
    y: (centerY - pixelY) / step
  };
}

export function canvas(name) {
  const canvasElement = document.getElementById(name);

  if (!canvasElement) {
    console.error(`Canvas "${name}" не найден`);
    return null;
  }

  const ctx = canvasElement.getContext("2d");
  const transform = getTransform(canvasElement);

  if (!ctx) {
    console.error("Не удалось получить Canvas context");
    return null;
  }

  function redraw() {
    const last = lastVersion(canvasElement);

    if (last) {
      lv1(
        last.x,
        last.y,
        last.r,
        last.ans,
        last.offsetX,
        last.offsetY,
        last.rotation,
        last.version ?? null
      );
    } else {
      lv1(undefined, undefined, 5, false, 0, 0, 0);
    }
  }

  if (!canvasElement.dataset.zoom) {
    canvasElement.dataset.zoom = "true";

    canvasElement.dataset.mode = canvasElement.dataset.mode || "add-point";

    canvasElement.addEventListener("wheel", event => {
      if (canvasElement.dataset.mode !== "navigation") return;
      event.preventDefault();

      transform.scale *= event.deltaY < 0 ? 1.1 : 1 / 1.1;
      transform.scale = Math.max(0.25, Math.min(8, transform.scale));

      try {
        sessionStorage.setItem(storageKey(canvasElement, "SCALE"), String(transform.scale));
      } catch {
        console.warn("Не удалось сохранить масштаб");
      }
      redraw();
    }, { passive: false });

    let dragging = false;

    let lastMouseX = 0;
    let lastMouseY = 0;

    canvasElement.style.cursor = "crosshair";
    canvasElement.style.touchAction = "none";

    canvasElement.addEventListener("pointerdown", event => {
      if (canvasElement.dataset.mode !== "navigation") return;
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

      const kx = canvasElement.width / rect.width;
      const ky = canvasElement.height / rect.height;

      transform.panX += (event.clientX - lastMouseX) * kx;
      transform.panY += (event.clientY - lastMouseY) * ky;

      lastMouseX = event.clientX;
      lastMouseY = event.clientY;

      redraw();
    });


    function stopDragging() {
      if (!dragging) {
        return;
      }

      dragging = false;

      canvasElement.style.cursor = canvasElement.dataset.mode === "navigation"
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
        console.warn("sessionStorage недоступен");
      }
    }

    canvasElement.addEventListener("pointerup", stopDragging);
    canvasElement.addEventListener("pointercancel", stopDragging);
  }


  function lv1(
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
    const width = canvasElement.width;
    const height = canvasElement.height;

    const step = (width / (VISIBLE_COORDINATE_RANGE * 2)) * transform.scale;

    const cx = width / 2 + transform.panX;
    const cy = height / 2 + transform.panY;

    const full = r * step;
    const half = (r / 2) * step;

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
        console.warn("sessionStorage недоступен");
      }
    }

    ctx.clearRect(0, 0, width, height);

    ctx.lineWidth = 1;
    ctx.globalAlpha = 1;
    ctx.setLineDash([]);

    ctx.strokeStyle = color("--text");
    ctx.fillStyle = color("--text");
    ctx.globalAlpha = 0.1;

    ctx.beginPath();

    const gridStep = step * GRID_INTERVAL;
    const startX = cx - Math.floor(cx / gridStep) * gridStep;
    const startY = cy - Math.floor(cy / gridStep) * gridStep;

    for (let gx = startX; gx <= width; gx += gridStep) {
      ctx.moveTo(gx, 0);
      ctx.lineTo(gx, height);
    }

    for (let gy = startY; gy <= height; gy += gridStep) {
      ctx.moveTo(0, gy);
      ctx.lineTo(width, gy);
    }
    ctx.stroke();
    ctx.globalAlpha = 1;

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

    ctx.font = "14px Arial";

    ctx.textAlign = "right";
    ctx.fillText("x", width - 5, cy + 20);

    ctx.textAlign = "left";
    ctx.fillText("y", cx + 10, 15);

    const radians = rotation * Math.PI / 180;

    const dx = areaOffsetX * step;
    const dy = -areaOffsetY * step;

    const areaCx = cx + dx;
    const areaCy = cy + dy;

    ctx.save();

    ctx.translate(areaCx, areaCy);
    ctx.rotate(-radians);

    function fillArea(draw) {
      draw();

      ctx.globalAlpha = 0.2;
      ctx.fill();

      ctx.globalAlpha = 1;
      ctx.setLineDash([]);

      ctx.stroke();
    }

    function rectangle() {
      ctx.beginPath();

      ctx.rect(
        0,
        -full,
        full,
        full
      );
    }

    function triangle() {
      ctx.beginPath();

      ctx.moveTo(0, 0);
      ctx.lineTo(half, 0);
      ctx.lineTo(0, half);

      ctx.closePath();
    }

    function quarterCircle() {
      ctx.beginPath();

      ctx.moveTo(0, 0);

      ctx.arc(
        0,
        0,
        full,
        Math.PI / 2,
        Math.PI,
        false
      );

      ctx.closePath();
    }


    fillArea(rectangle);
    fillArea(triangle);
    fillArea(quarterCircle);

    function ticks() {
      const marks = [
        { value: r, text: "R" },
        { value: r / 2, text: "R/2" },
        { value: -r / 2, text: "-R/2" },
        { value: -r, text: "-R" }
      ];

      ctx.lineWidth = 2;
      ctx.beginPath();

      for (const mark of marks) {
        const shift = mark.value * step;

        ctx.moveTo(shift, -6);
        ctx.lineTo(shift, 6);

        ctx.moveTo(-6, -shift);
        ctx.lineTo(6, -shift);
      }
      ctx.stroke();
      ctx.lineWidth = 1;

      ctx.font = "14px Arial";

      for (const mark of marks) {
        const shift = mark.value * step;
        ctx.textAlign = "center";

        ctx.fillText(
          mark.text,
          shift,
          20
        );

        ctx.textAlign = "right";

        ctx.fillText(
          mark.text,
          -10,
          -shift + 5
        );
      }
    }

    ticks();

    ctx.restore();

    if (areaVersion !== null && areaVersion !== undefined && areaVersion !== "") {
      ctx.save();
      ctx.globalAlpha = 0.75;
      ctx.fillStyle = color("--text");
      ctx.font = "12px Arial";
      ctx.textAlign = "right";
      ctx.fillText(`Версия области: ${areaVersion}`, width - 12, 18);
      ctx.restore();
    }

    if (
      x !== undefined &&
      y !== undefined &&
      Number.isFinite(x) &&
      Number.isFinite(y)
    ) {
      ctx.fillStyle = isCorrect === "pending"
        ? color("--muted")
        : isCorrect
          ? color("--ok")
          : color("--miss");

      ctx.beginPath();

      ctx.arc(
        cx + x * step,
        cy - y * step,
        4,
        0,
        Math.PI * 2
      );

      ctx.fill();
    }

    ctx.globalAlpha = 1;
    ctx.setLineDash([]);
    ctx.lineWidth = 1;
  }

  lv1(undefined, undefined, 5, false, 0, 0, 0);

  return lv1;
}
