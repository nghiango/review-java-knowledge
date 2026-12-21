// Renders ```mermaid fences and adds click-to-zoom (button zoom + drag pan) overlay.

const MERMAID_URL =
  "https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs";
const ANIMATE_URL = "https://esm.sh/animate-mermaid@0.3.0";

let mermaidPromise = null;
function loadMermaid() {
  if (!mermaidPromise) {
    mermaidPromise = import(MERMAID_URL).then((m) => m.default);
  }
  return mermaidPromise;
}

let animatePromise = null;
function loadAnimate() {
  if (!animatePromise) {
    animatePromise = import(ANIMATE_URL).then((m) => m.animate);
  }
  return animatePromise;
}

const ANIMATE_OPTIONS = {
  order: "flow",
  nodeEffect: "pop",
  edgeEffect: "draw",
  edgeMotion: "dash",
  loop: true,
  loopHold: 2000,
};

// Animate a rendered diagram the first time it scrolls into view. Hidden
// diagrams (collapsed admonitions) have no layout to measure, so they wait.
const animateObserver = new IntersectionObserver((entries) => {
  entries.forEach(async (entry) => {
    if (!entry.isIntersecting) return;
    animateObserver.unobserve(entry.target);
    const svg = entry.target.querySelector("svg");
    if (!svg) return;
    try {
      const animate = await loadAnimate();
      addPauseToggle(entry.target, animate(svg, ANIMATE_OPTIONS));
    } catch (err) {
      console.error("Mermaid animation error:", err);
    }
  });
});

// Small floating pause/play button on each animated diagram. Clicking the
// diagram itself still opens the zoom overlay, so the button stops propagation.
function addPauseToggle(node, controller) {
  node.classList.add("mermaid-animated");
  const button = document.createElement("button");
  button.type = "button";
  button.className = "mermaid-anim-toggle";
  let paused = false;
  const render = () => {
    button.textContent = paused ? "▶" : "❚❚";
    button.setAttribute("aria-label", paused ? "Play animation" : "Pause animation");
    button.title = paused ? "Play animation" : "Pause animation";
  };
  button.addEventListener("click", (event) => {
    event.stopPropagation();
    paused = !paused;
    if (paused) controller.pause();
    else controller.play();
    render();
  });
  render();
  node.appendChild(button);
}

function currentTheme() {
  return document.body.getAttribute("data-md-color-scheme") === "slate"
    ? "dark"
    : "default";
}

let overlay = null;
function openZoom(svgMarkup) {
  closeZoom();
  const dialog = document.createElement("dialog");
  dialog.className = "mermaid-zoom-overlay";
  dialog.setAttribute("aria-label", "Diagram viewer");

  const host = document.createElement("div");
  host.innerHTML = svgMarkup;
  const clone = host.firstElementChild;
  if (!clone) return;
  const vb = (clone.getAttribute("viewBox") || "").split(/\s+/).map(Number);
  const width = clone.viewBox?.baseVal?.width || vb[2];
  const height = clone.viewBox?.baseVal?.height || vb[3];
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

  // The overlay clone is a static copy; animate it too so playback controls
  // work in zoom mode. Buttons stay disabled until the module loads.
  let animController = null;
  let animPaused = false;
  const animToggle = addButton("❚❚", "Pause animation", () => {
    if (!animController) return;
    animPaused = !animPaused;
    if (animPaused) animController.pause();
    else animController.play();
    animToggle.textContent = animPaused ? "▶" : "❚❚";
    animToggle.setAttribute("aria-label", animPaused ? "Play animation" : "Pause animation");
  });
  const animShowAll = addButton("⏭", "Show whole diagram", () => {
    if (!animController) return;
    animController.seek(animController.duration);
    animController.pause();
    animPaused = true;
    animToggle.textContent = "▶";
    animToggle.setAttribute("aria-label", "Play animation");
  });
  animToggle.disabled = true;
  animShowAll.disabled = true;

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

  let overlayAnim = null;
  dialog.append(toolbar, stage);
  document.body.appendChild(dialog);
  overlay = dialog;
  dialog.addEventListener("close", () => {
    overlayAnim?.destroy();
    dialog.remove();
    if (overlay === dialog) overlay = null;
  });
  dialog.showModal();
  fit();
  // Animate the clone only after the dialog is open — it needs a measurable
  // layout. If the library fails to load, the static clone still works.
  loadAnimate()
    .then((animate) => {
      if (!dialog.open) return;
      overlayAnim = animate(clone, ANIMATE_OPTIONS);
      animController = overlayAnim;
      animToggle.disabled = false;
      animShowAll.disabled = false;
    })
    .catch((err) => console.error("Mermaid animation error:", err));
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
    // Keep a pristine copy: the animation library mutates the SVG DOM, and a
    // clone made later would carry un-pausable animations from the old style block.
    const rendered = n.querySelector("svg");
    if (rendered) n._pristineSvg = rendered.outerHTML;
    n.classList.add("mermaid-zoomable");
    n.title = "Open diagram viewer";
    n.tabIndex = 0;
    n.setAttribute("role", "button");
    n.setAttribute("aria-haspopup", "dialog");
    const show = () => {
      if (n._pristineSvg) openZoom(n._pristineSvg);
    };
    n.addEventListener("click", show);
    n.addEventListener("keydown", (event) => {
      if (event.target !== n || !["Enter", " "].includes(event.key)) return;
      event.preventDefault();
      show();
    });
    animateObserver.observe(n);
  });
}

// Material for MkDocs instant navigation support
if (window.document$) {
  document$.subscribe(renderMermaid);
} else {
  document.addEventListener("DOMContentLoaded", renderMermaid);
}
