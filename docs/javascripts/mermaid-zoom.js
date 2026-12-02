// Renders ```mermaid fences and adds click-to-zoom (button zoom + drag pan) overlay.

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
  const dialog = document.createElement("dialog");
  dialog.className = "mermaid-zoom-overlay";
  dialog.setAttribute("aria-label", "Diagram viewer");

  const clone = svg.cloneNode(true);
  const bounds = svg.getBoundingClientRect();
  const width = svg.viewBox.baseVal.width || bounds.width;
  const height = svg.viewBox.baseVal.height || bounds.height;
  if (!width || !height) return;
  clone.style.width = `${width}px`;
  clone.style.height = `${height}px`;
  clone.style.maxWidth = "none";

  const stage = document.createElement("div");
  stage.className = "mermaid-zoom-stage";
  stage.appendChild(clone);
  const toolbar = document.createElement("div");
  toolbar.className = "mermaid-zoom-toolbar";

  let scale = 1;
  let tx = 0;
  let ty = 0;
  let minScale = 0.01;
  const maxScale = 20;
  const step = 1.25;
  const apply = () => {
    clone.style.transform = `translate(${tx}px, ${ty}px) scale(${scale})`;
    zoomOut.disabled = scale <= minScale;
    zoomIn.disabled = scale >= maxScale;
  };
  const fit = () => {
    scale = Math.min((stage.clientWidth * 0.9) / width, (stage.clientHeight * 0.9) / height, 2);
    minScale = Math.min(scale, 0.01);
    tx = 0;
    ty = 0;
    apply();
  };
  const zoom = (factor) => {
    const next = Math.min(Math.max(scale * factor, minScale), maxScale);
    tx *= next / scale;
    ty *= next / scale;
    scale = next;
    apply();
  };

  const addButton = (text, label, action) => {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = text;
    button.setAttribute("aria-label", label);
    button.addEventListener("click", action);
    toolbar.appendChild(button);
    return button;
  };
  const zoomOut = addButton("−", "Zoom out", () => zoom(1 / step));
  const zoomIn = addButton("+", "Zoom in", () => zoom(step));
  addButton("Fit", "Fit diagram", fit);
  addButton("Close", "Close diagram", closeZoom);

  dialog.addEventListener("keydown", (event) => {
    if (event.ctrlKey || event.metaKey || event.altKey) return;
    if (event.key === "+" || event.key === "=") zoom(step);
    else if (event.key === "-") zoom(1 / step);
    else if (event.key === "0") fit();
    else return;
    event.preventDefault();
  });

  let drag = null;
  stage.addEventListener("pointerdown", (event) => {
    if (drag || event.button !== 0) return;
    drag = {
      id: event.pointerId,
      x: event.clientX - tx,
      y: event.clientY - ty,
      outside: event.target === stage,
      moved: false,
    };
    stage.setPointerCapture(event.pointerId);
  });
  stage.addEventListener("pointermove", (event) => {
    if (drag?.id !== event.pointerId) return;
    tx = event.clientX - drag.x;
    ty = event.clientY - drag.y;
    drag.moved = true;
    apply();
  });
  stage.addEventListener("pointerup", (event) => {
    if (drag?.id !== event.pointerId) return;
    const clickedOutside = drag.outside && !drag.moved;
    drag = null;
    if (clickedOutside) closeZoom();
  });
  stage.addEventListener("lostpointercapture", () => {
    drag = null;
  });

  dialog.append(toolbar, stage);
  document.body.appendChild(dialog);
  overlay = dialog;
  dialog.addEventListener("close", () => {
    dialog.remove();
    if (overlay === dialog) overlay = null;
  });
  dialog.showModal();
  fit();
}

function closeZoom() {
  overlay?.close();
}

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
    n.title = "Open diagram viewer";
    n.tabIndex = 0;
    n.setAttribute("role", "button");
    n.setAttribute("aria-haspopup", "dialog");
    const show = () => {
      const svg = n.querySelector("svg");
      if (svg) openZoom(svg);
    };
    n.addEventListener("click", show);
    n.addEventListener("keydown", (event) => {
      if (event.target !== n || !["Enter", " "].includes(event.key)) return;
      event.preventDefault();
      show();
    });
  });
}

// Material for MkDocs instant navigation support
if (window.document$) {
  document$.subscribe(renderMermaid);
} else {
  document.addEventListener("DOMContentLoaded", renderMermaid);
}
