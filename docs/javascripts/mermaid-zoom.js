// Renders ```mermaid fences and adds click-to-zoom (wheel zoom + drag pan) overlay.

const MERMAID_URL =
  "https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs";

let mermaidPromise = null;
function loadMermaid() {
  if (!mermaidPromise) {
    mermaidPromise = import(MERMAID_URL).then((m) => m.default);
  }
  return mermaidPromise;
}

function currentTheme() {
  return document.body.getAttribute("data-md-color-scheme") === "slate"
    ? "dark"
    : "default";
}

let overlay = null;
function openZoom(svg) {
  closeZoom();
  overlay = document.createElement("div");
  overlay.className = "mermaid-zoom-overlay";
  const clone = svg.cloneNode(true);
  clone.removeAttribute("width");
  clone.removeAttribute("height");
  clone.style.maxWidth = "none";
  clone.style.maxHeight = "none";
  const stage = document.createElement("div");
  stage.className = "mermaid-zoom-stage";
  stage.appendChild(clone);
  const hint = document.createElement("div");
  hint.className = "mermaid-zoom-hint";
  hint.textContent = "Scroll to zoom · drag to pan · Esc or click outside to close";
  overlay.appendChild(stage);
  overlay.appendChild(hint);
  document.body.appendChild(overlay);
  document.body.style.overflow = "hidden";

  let scale = 1, tx = 0, ty = 0;
  const apply = () => {
    clone.style.transform = `translate(${tx}px, ${ty}px) scale(${scale})`;
  };
  // fit initially
  const fit = () => {
    const r = clone.getBoundingClientRect();
    const w = clone.viewBox?.baseVal?.width || r.width || 800;
    const h = clone.viewBox?.baseVal?.height || r.height || 600;
    scale = Math.min(
      (window.innerWidth * 0.9) / w,
      (window.innerHeight * 0.85) / h,
      2
    );
    scale = Math.max(scale, 0.1);
    apply();
  };
  requestAnimationFrame(fit);

  stage.addEventListener(
    "wheel",
    (e) => {
      e.preventDefault();
      const delta = e.deltaY < 0 ? 1.15 : 1 / 1.15;
      const ns = Math.min(Math.max(scale * delta, 0.1), 20);
      // zoom toward cursor
      const rect = clone.getBoundingClientRect();
      const cx = e.clientX - rect.left - rect.width / 2;
      const cy = e.clientY - rect.top - rect.height / 2;
      tx -= (cx / rect.width) * clone.getBBox().width * (ns - scale);
      ty -= (cy / rect.height) * clone.getBBox().height * (ns - scale);
      scale = ns;
      apply();
    },
    { passive: false }
  );

  let drag = null, moved = false;
  stage.addEventListener("pointerdown", (e) => {
    drag = { x: e.clientX - tx, y: e.clientY - ty };
    moved = false;
    stage.setPointerCapture(e.pointerId);
  });
  stage.addEventListener("pointermove", (e) => {
    if (!drag) return;
    tx = e.clientX - drag.x;
    ty = e.clientY - drag.y;
    moved = true;
    apply();
  });
  stage.addEventListener("pointerup", (e) => {
    drag = null;
    // click (no drag) on empty stage area closes; clicks on the diagram don't
    if (!moved && e.target === stage) closeZoom();
  });
}

function closeZoom() {
  if (overlay) {
    overlay.remove();
    overlay = null;
    document.body.style.overflow = "";
  }
}

document.addEventListener("keydown", (e) => {
  if (e.key === "Escape") closeZoom();
});

async function renderMermaid() {
  const nodes = document.querySelectorAll("div.mermaid, pre.mermaid");
  if (!nodes.length) return;
  const mermaid = await loadMermaid();
  mermaid.initialize({
    startOnLoad: false,
    theme: currentTheme(),
    securityLevel: "loose",
  });
  const targets = [...nodes].filter((n) => !n.dataset.processed);
  if (!targets.length) return;
  await mermaid.run({ nodes: targets });
  targets.forEach((n) => {
    n.classList.add("mermaid-zoomable");
    n.title = "Click to zoom";
    n.addEventListener("click", () => {
      const svg = n.querySelector("svg");
      if (svg) openZoom(svg);
    });
  });
}

// Material for MkDocs instant navigation support
if (window.document$) {
  document$.subscribe(renderMermaid);
} else {
  document.addEventListener("DOMContentLoaded", renderMermaid);
}
