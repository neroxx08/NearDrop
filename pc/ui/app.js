/* NearDrop PC app UI: vanilla JS, no dependencies. */
(() => {
  "use strict";

  const $ = (id) => document.getElementById(id);
  const RING_C = 2 * Math.PI * 92;
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  const ICONS = {
    receive: '<path d="M12 4v11m0 0-4-4m4 4 4-4"/><path d="M5 19h14"/>',
    clipboard: '<rect x="6" y="4.5" width="12" height="16" rx="2.5"/><path d="M9.5 4.5V4a1.5 1.5 0 0 1 3 0v.5M9 10h6M9 13.5h6"/>',
    devices: '<rect x="3" y="5" width="13" height="9" rx="2"/><path d="M8 18h4M10 14v4"/><rect x="16.5" y="9" width="4.5" height="9" rx="1.2"/>',
    sliders: '<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2"/><circle cx="9" cy="17" r="2"/>',
    play: '<path d="M8 5.5v13l11-6.5z"/>',
    folder: '<path d="M3.5 7.5A2.5 2.5 0 0 1 6 5h3l2 2h7a2.5 2.5 0 0 1 2.5 2.5v7A2.5 2.5 0 0 1 18 19H6a2.5 2.5 0 0 1-2.5-2.5z"/>',
    copy: '<rect x="9" y="9" width="10" height="10" rx="2"/><path d="M15 9V7a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h2"/>',
    refresh: '<path d="M20 11a8 8 0 0 0-14.5-3M4 4v4h4M4 13a8 8 0 0 0 14.5 3M20 20v-4h-4"/>',
    send: '<path d="M21 3 10 14M21 3l-7 18-4-7-7-4z"/>',
    key: '<circle cx="8" cy="15" r="4"/><path d="M11 12l8-8M15 4l4 4M17 6l3 3"/>',
    bell: '<path d="M18 16H6l1.5-2.5V10a4.5 4.5 0 0 1 9 0v3.5z"/><path d="M10 19a2 2 0 0 0 4 0"/>',
    sparkle: '<path d="M12 3c.8 4.7 2.3 6.2 7 7-4.7.8-6.2 2.3-7 7-.8-4.7-2.3-6.2-7-7 4.7-.8 6.2-2.3 7-7z"/><path d="M19 16.5c.3 1.5.8 2 2.3 2.3-1.5.3-2 .8-2.3 2.2-.3-1.4-.8-1.9-2.2-2.2 1.4-.3 1.9-.8 2.2-2.3z"/>',
    terminal: '<path d="M4 6l5 5-5 5M12 18h8"/>',
    check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
    arrowDown: '<path d="M12 4v14m0 0-5-5m5 5 5-5"/>',
    phone: '<rect x="7.5" y="2.5" width="9" height="19" rx="2.2"/><path d="M10.5 18.5h3"/>',
    wifi: '<path d="M3 9a14 14 0 0 1 18 0M6 12.5a9.5 9.5 0 0 1 12 0M9 16a5 5 0 0 1 6 0"/><circle cx="12" cy="19" r=".8" fill="currentColor"/>',
    file: '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4"/>',
    image: '<rect x="3.5" y="5" width="17" height="14" rx="2.5"/><circle cx="8.5" cy="10" r="1.5"/><path d="M5 17l4.5-4.5 3 3 2.5-2.5L20 17"/>',
    external: '<path d="M14 4h6v6M20 4l-9 9M18 13v5a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h5"/>',
  };
  const icon = (name, cls = "btn-ic") => `<span class="${cls}">${svg(name)}</span>`;
  function svg(name) {
    return `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ""}</svg>`;
  }
  document.querySelectorAll("[data-icon]").forEach((node) => {
    node.innerHTML = svg(node.dataset.icon);
  });

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------
  function fmtSize(bytes) {
    const b = Number(bytes || 0);
    if (!isFinite(b) || b <= 0) return "0 B";
    if (b >= 1073741824) return (b / 1073741824).toFixed(2) + " GB";
    if (b >= 1048576) return (b / 1048576).toFixed(1) + " MB";
    if (b >= 1024) return Math.round(b / 1024) + " KB";
    return Math.round(b) + " B";
  }
  function fmtSpeed(bps) {
    const b = Number(bps || 0);
    if (!isFinite(b) || b <= 0) return "";
    return fmtSize(b) + "/s";
  }
  function fmtDuration(sec) {
    const s = Number(sec || 0);
    if (!isFinite(s) || s <= 0) return "";
    if (s < 60) return s.toFixed(1) + " s";
    const m = Math.floor(s / 60);
    return m + " min " + Math.round(s - m * 60) + " s";
  }
  function fmtTime(sec) {
    if (!sec) return "";
    const d = new Date(sec * 1000);
    const now = new Date();
    const sameDay = d.toDateString() === now.toDateString();
    const hh = String(d.getHours()).padStart(2, "0");
    const mm = String(d.getMinutes()).padStart(2, "0");
    if (sameDay) return hh + ":" + mm;
    return String(d.getDate()).padStart(2, "0") + "/" + String(d.getMonth() + 1).padStart(2, "0") + " " + hh + ":" + mm;
  }
  function fileExt(name) {
    const i = String(name || "").lastIndexOf(".");
    return i > 0 ? String(name).slice(i + 1).toLowerCase().slice(0, 4) : "file";
  }
  function isImageName(name) {
    return /\.(png|jpe?g|gif|webp|bmp|avif|heic)$/i.test(String(name || ""));
  }
  function el(tag, cls, text) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    if (text !== undefined) node.textContent = text;
    return node;
  }
  function copyText(text, okMsg = "Copied") {
    const write = async () => {
      try {
        await navigator.clipboard.writeText(text);
        toast(okMsg);
      } catch (_) {
        const ta = document.createElement("textarea");
        ta.value = text;
        ta.style.position = "fixed";
        ta.style.opacity = "0";
        document.body.appendChild(ta);
        ta.select();
        let ok = false;
        try { ok = document.execCommand("copy"); } catch (_) {}
        ta.remove();
        toast(ok ? okMsg : "Could not copy");
      }
    };
    write();
  }
  function toast(message, ms = 2600) {
    const box = $("toasts");
    const node = el("div", "toast", message);
    box.appendChild(node);
    setTimeout(() => {
      node.classList.add("out");
      setTimeout(() => node.remove(), 320);
    }, ms);
  }
  async function getJSON(path) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 1600);
    try {
      const res = await fetch(path, { cache: "no-store", signal: ctrl.signal });
      if (!res.ok) throw new Error("http " + res.status);
      return await res.json();
    } finally {
      clearTimeout(timer);
    }
  }
  async function postJSON(path, payload) {
    const res = await fetch(path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload || {}),
    });
    let data = {};
    try { data = await res.json(); } catch (_) {}
    if (!res.ok || data.ok === false) throw new Error(data.error || "request failed");
    return data;
  }

  // ------------------------------------------------------------------
  // State
  // ------------------------------------------------------------------
  const state = {
    online: false,
    status: null,
    hero: "idle",
    live: false,
    currentFile: "",
    pollInFlight: false,
    pollTimer: null,
    lastDoneSeq: null,
    lastDoneKey: "",
    liveEndAt: 0,
    lastSig: {},
    demo: null,
    demoInterval: null,
    clipboardSeq: -1,
    clipboardFull: null,
    clipboardHistoryKey: "",
    activeTab: "receive",
    nameDirty: false,
  };

  // ------------------------------------------------------------------
  // Tabs
  // ------------------------------------------------------------------
  const tabs = Array.from(document.querySelectorAll(".tab"));
  function setTab(tab) {
    if (state.activeTab === tab) return;
    state.activeTab = tab;
    tabs.forEach((btn, i) => {
      btn.classList.toggle("active", btn.dataset.tab === tab);
      if (btn.dataset.tab === tab) $("tabKnob").style.transform = `translateX(${i * 100}%)`;
    });
    document.querySelectorAll(".view").forEach((v) => v.classList.toggle("active", v.id === "view-" + tab));
    window.scrollTo({ top: 0, behavior: reducedMotion ? "auto" : "smooth" });
    if (tab === "clipboard") loadClipboard();
    if (tab === "receive") { resizeFx(); fxLoop(); }
  }
  tabs.forEach((btn) => btn.addEventListener("click", () => setTab(btn.dataset.tab)));

  // ------------------------------------------------------------------
  // Canvas: ambient stars
  // ------------------------------------------------------------------
  const starCanvas = $("stars");
  const sctx = starCanvas.getContext("2d");
  let stars = [];
  function resizeStars() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    starCanvas.width = Math.floor(window.innerWidth * dpr);
    starCanvas.height = Math.floor(window.innerHeight * dpr);
    sctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const count = Math.round(Math.min(95, (window.innerWidth * window.innerHeight) / 17000));
    stars = Array.from({ length: count }, () => ({
      x: Math.random() * window.innerWidth,
      y: Math.random() * window.innerHeight,
      r: 0.5 + Math.random() * 1.3,
      v: 0.05 + Math.random() * 0.22,
      ph: Math.random() * Math.PI * 2,
      sp: 0.6 + Math.random() * 1.6,
      hue: Math.random() < 0.75 ? "160,220,255" : "245,205,130",
      a: 0.15 + Math.random() * 0.45,
    }));
  }
  let starLast = 0;
  function drawStars(now) {
    const dt = Math.min(0.05, (now - starLast) / 1000 || 0);
    starLast = now;
    const w = window.innerWidth;
    const h = window.innerHeight;
    sctx.clearRect(0, 0, w, h);
    for (const s of stars) {
      if (!reducedMotion) {
        s.y += s.v * (0.35 + Math.sin(s.ph) * 0.2 + 0.4) * dt * 18;
        if (s.y > h + 4) { s.y = -4; s.x = Math.random() * w; }
      }
      const tw = reducedMotion ? 0.8 : 0.55 + 0.45 * Math.sin(now / 1000 * s.sp + s.ph);
      sctx.beginPath();
      sctx.fillStyle = `rgba(${s.hue},${(s.a * tw).toFixed(3)})`;
      sctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
      sctx.fill();
    }
  }
  function starLoop(now) {
    drawStars(now || 0);
    requestAnimationFrame(starLoop);
  }

  // ------------------------------------------------------------------
  // Canvas: transfer particles inside the hero
  // ------------------------------------------------------------------
  const hero = $("hero");
  const fxCanvas = $("fx");
  const fctx = fxCanvas.getContext("2d");
  let fxW = 0, fxH = 0, fxDpr = 1;
  let particles = [];
  let fxMode = "idle"; // idle | receive | done
  let fxRaf = 0;
  let fxRunning = false;

  function resizeFx() {
    const rect = hero.getBoundingClientRect();
    if (rect.width < 2 || rect.height < 2) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = rect.width, h = rect.height;
    if (w === fxW && h === fxH && dpr === fxDpr) return;
    fxDpr = dpr;
    fxW = w;
    fxH = h;
    fxCanvas.width = Math.floor(fxW * fxDpr);
    fxCanvas.height = Math.floor(fxH * fxDpr);
    fctx.setTransform(fxDpr, 0, 0, fxDpr, 0, 0);
  }
  function orbitCenter() {
    const h = hero.getBoundingClientRect();
    const o = $("orbit").getBoundingClientRect();
    return { x: o.left - h.left + o.width / 2, y: o.top - h.top + o.height / 2 };
  }
  function spawnReceiveParticle() {
    const c = orbitCenter();
    const w = fxW, h = fxH;
    const side = Math.floor(Math.random() * 4);
    let x, y;
    if (side === 0) { x = Math.random() * w; y = h + 12; }
    else if (side === 1) { x = -14; y = h * (0.25 + Math.random() * 0.75); }
    else if (side === 2) { x = w + 14; y = h * (0.15 + Math.random() * 0.8); }
    else { x = Math.random() * w; y = -12; }
    const dx = c.x - x, dy = c.y - y;
    const dist = Math.hypot(dx, dy) || 1;
    const speed = 85 + Math.random() * 110;
    const perp = (Math.random() - 0.5) * 60;
    particles.push({
      x, y, px: x, py: y,
      vx: dx / dist * speed + (-dy / dist) * perp,
      vy: dy / dist * speed + (dx / dist) * perp,
      life: 0,
      max: 1.5 + Math.random() * 1.1,
      size: 1.1 + Math.random() * 1.9,
      color: Math.random() < 0.68 ? "120,220,255" : (Math.random() < 0.5 ? "255,255,255" : "245,205,130"),
      homing: true,
      trail: 5,
    });
  }
  function spawnBurst(cx, cy) {
    for (let i = 0; i < 78; i++) {
      const ang = Math.random() * Math.PI * 2;
      const speed = 90 + Math.random() * 280;
      particles.push({
        x: cx + Math.cos(ang) * (8 + Math.random() * 12),
        y: cy + Math.sin(ang) * (8 + Math.random() * 12),
        px: cx, py: cy,
        vx: Math.cos(ang) * speed,
        vy: Math.sin(ang) * speed,
        life: 0,
        max: 0.65 + Math.random() * 0.85,
        size: 1.2 + Math.random() * 2.4,
        color: i % 4 === 0 ? "245,205,130" : (i % 3 === 0 ? "255,255,255" : "120,225,255"),
        homing: false,
        gravity: 55,
        trail: 4,
      });
    }
  }
  function drawFx(dt) {
    fctx.clearRect(0, 0, fxW, fxH);
    if (fxMode === "receive" && !reducedMotion) {
      for (let i = 0; i < 3; i++) if (particles.length < 190) spawnReceiveParticle();
      const c = orbitCenter();
      const grad = fctx.createRadialGradient(c.x, c.y, 6, c.x, c.y, 118);
      grad.addColorStop(0, `rgba(76,197,242,${0.13 + 0.05 * Math.sin(performance.now() / 420)})`);
      grad.addColorStop(1, "rgba(76,197,242,0)");
      fctx.fillStyle = grad;
      fctx.beginPath();
      fctx.arc(c.x, c.y, 118, 0, Math.PI * 2);
      fctx.fill();
    }
    for (let i = particles.length - 1; i >= 0; i--) {
      const p = particles[i];
      p.life += dt;
      p.px = p.x;
      p.py = p.y;
      if (p.homing) {
        const c = orbitCenter();
        const dx = c.x - p.x, dy = c.y - p.y;
        const dist = Math.hypot(dx, dy) || 1;
        // Accelerate as the star gets pulled into the light.
        const pull = 180 + (1 - Math.min(1, dist / Math.max(fxW, fxH))) * 420;
        p.vx += (dx / dist) * pull * dt;
        p.vy += (dy / dist) * pull * dt;
        p.vx *= 0.986;
        p.vy *= 0.986;
        if (dist < 24) p.life = p.max;
      } else {
        p.vy += (p.gravity || 0) * dt;
        p.vx *= 0.975;
        p.vy *= 0.975;
      }
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      if (p.life >= p.max) { particles.splice(i, 1); continue; }
      const t = p.life / p.max;
      const alpha = p.homing ? Math.sin(Math.min(1, t * 1.2) * Math.PI) * 0.85 + 0.1 : (1 - t) * 0.95;
      fctx.strokeStyle = `rgba(${p.color},${(alpha * 0.35).toFixed(3)})`;
      fctx.lineWidth = p.size * 0.8;
      fctx.beginPath();
      fctx.moveTo(p.px, p.py);
      fctx.lineTo(p.x, p.y);
      fctx.stroke();
      fctx.fillStyle = `rgba(${p.color},${alpha.toFixed(3)})`;
      fctx.beginPath();
      fctx.arc(p.x, p.y, p.size * (p.homing ? 0.75 + 0.35 * Math.sin(t * Math.PI) : 1 - 0.5 * t), 0, Math.PI * 2);
      fctx.fill();
    }
  }
  let fxLast = 0;
  function fxLoop(now) {
    if (fxRunning) return;
    fxRunning = true;
    fxLast = now || performance.now();
    const step = (t) => {
      if (state.activeTab !== "receive" || document.hidden) {
        fxRunning = false;
        return;
      }
      const dt = Math.min(0.05, (t - fxLast) / 1000 || 0.016);
      fxLast = t;
      drawFx(dt);
      requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
  }
  function setFxMode(mode) {
    fxMode = mode;
    if (mode !== "receive" && mode !== "done") {
      // Let burst particles fade naturally, nothing new spawns.
    }
    if (mode === "idle") particles = [];
    resizeFx();
    fxLoop();
  }

  // ------------------------------------------------------------------
  // Hero rendering
  // ------------------------------------------------------------------
  const ring = $("ringProgress");
  ring.style.strokeDasharray = String(RING_C);
  ring.style.strokeDashoffset = String(RING_C);

  function setRing(pct) {
    const clamped = Math.max(0, Math.min(100, Number(pct) || 0));
    ring.style.strokeDashoffset = String(RING_C * (1 - clamped / 100));
  }
  function heroChip(text) { $("heroChipText").textContent = text; }
  function setCore(iconName, value, label) {
    const ic = $("coreIcon");
    ic.innerHTML = svg(iconName);
    $("coreValue").textContent = value;
    $("coreLabel").textContent = label;
  }
  function setStats(items) {
    const box = $("heroStats");
    const sig = JSON.stringify(items);
    if (box.dataset.sig === sig) return;
    box.dataset.sig = sig;
    box.replaceChildren();
    for (const it of items) {
      const s = el("span", "stat" + (it.tone ? " " + it.tone : ""), it.text);
      if (it.icon) {
        const ic = el("span", "btn-ic");
        ic.style.width = "13px";
        ic.style.height = "13px";
        ic.innerHTML = svg(it.icon);
        s.prepend(ic);
      }
      box.appendChild(s);
    }
  }
  function setFoot(buttons) {
    const foot = $("heroFoot");
    foot.replaceChildren();
    for (const b of buttons) {
      const btn = el("button", b.kind === "primary" ? "primary" : "ghost", b.label);
      if (b.icon) {
        const ic = el("span", "btn-ic");
        ic.innerHTML = svg(b.icon);
        btn.prepend(ic);
      }
      btn.type = "button";
      btn.addEventListener("click", b.onClick);
      foot.appendChild(btn);
    }
  }
  function openFolder() {
    postJSON("/v1/admin/open", {}).then(() => toast("Opened the receive folder")).catch((e) => {
      toast(e.message === "no_desktop_opener" ? "No desktop opener found on this PC" : "Could not open the folder");
    });
  }
  function openFile(path) {
    postJSON("/v1/admin/open", { path }).then(() => {}).catch((e) => {
      toast(e.message === "no_desktop_opener" ? "No desktop opener found on this PC" : "Could not open this file");
    });
  }
  function renderIdle() {
    state.hero = "idle";
    hero.dataset.state = "idle";
    heroChip("Ready");
    setRing(0);
    setCore("arrowDown", "", "Waiting");
    $("heroTitle").textContent = "Ready for your phone";
    const st = state.status;
    const code = st && st.code ? st.code : "------";
    $("heroSubtitle").textContent = "Open NearDrop on Android, pick files and swipe up toward this PC.";
    setStats([
      { text: "Same Wi-Fi", icon: "wifi", tone: "accent" },
      { text: "Pair code " + code, icon: "key" },
      { text: "Port " + (st && st.port ? st.port : 8787), icon: "receive" },
    ]);
    setFoot([]);
    setFxMode("idle");
  }
  function renderReceive(tr, spawnCard) {
    state.hero = "receiving";
    hero.dataset.state = "receiving";
    heroChip("Receiving");
    const hasOverall = typeof tr.overall_percent === "number" && isFinite(tr.overall_percent);
    const pct = hasOverall ? tr.overall_percent : (tr.size > 0 ? tr.percent : 0);
    setRing(pct);
    const shownPct = typeof pct === "number" && isFinite(pct) ? Math.round(pct) : 0;
    setCore("arrowDown", shownPct + "%", tr.total > 1 ? (tr.index || 1) + " of " + tr.total : "Receiving");
    $("heroTitle").textContent = "Receiving from " + (tr.from || "Phone");
    $("heroSubtitle").textContent = tr.file || "Incoming file…";
    const stats = [];
    const sp = fmtSpeed(tr.speed);
    if (sp) stats.push({ text: sp, icon: "receive", tone: "accent" });
    if (tr.received > 0 || tr.size > 0) {
      stats.push({ text: tr.size > 0 ? fmtSize(tr.received) + " / " + fmtSize(tr.size) : fmtSize(tr.received) });
    }
    if (tr.total > 1) stats.push({ text: "File " + (tr.index || 1) + " / " + tr.total, icon: "file" });
    setStats(stats);
    setFoot([]);
    setFxMode("receive");
    if (spawnCard) spawnFlyingCard(tr.file || "file");
  }
  function renderDone(done, fresh) {
    state.hero = "done";
    hero.dataset.state = "done";
    heroChip(fresh ? "Received" : "Last transfer");
    setRing(100);
    const count = done.count || (done.files ? done.files.length : 1) || 1;
    setCore("check", String(count), count === 1 ? "file" : "files");
    $("heroTitle").textContent = count === 1 ? "File received" : count + " files received";
    const parts = [];
    if (done.from) parts.push("From " + done.from);
    if (done.bytes > 0) parts.push(fmtSize(done.bytes));
    if (done.duration > 0) parts.push(fmtDuration(done.duration));
    $("heroSubtitle").textContent = parts.join(" · ") || "Saved to the receive folder.";
    const files = Array.isArray(done.files) ? done.files : [];
    const stats = files.slice(0, 3).map((name) => ({ text: name, icon: isImageName(name) ? "image" : "file" }));
    if (files.length > 3) stats.push({ text: "+" + (files.length - 3) + " more" });
    if (!stats.length) stats.push({ text: "Saved", tone: "good", icon: "check" });
    setStats(stats);
    setFoot([
      { label: "Show in folder", icon: "folder", kind: "primary", onClick: openFolder },
    ]);
    if (fresh) {
      setFxMode("done");
      if (!reducedMotion) {
        const c = orbitCenter();
        spawnBurst(c.x, c.y);
        const burst = $("ringBurst");
        burst.classList.remove("go");
        void burst.offsetWidth;
        burst.classList.add("go");
      }
    } else {
      setFxMode("done");
    }
  }
  function flyLayerRect() {
    const h = hero.getBoundingClientRect();
    return { h, o: $("orbit").getBoundingClientRect() };
  }
  function spawnFlyingCard(name) {
    if (reducedMotion || state.activeTab !== "receive") return;
    const layer = $("flyingLayer");
    if (layer.children.length > 5) layer.firstElementChild.remove();
    const { h, o } = flyLayerRect();
    if (h.width < 10) return;
    const cx = o.left - h.left + o.width / 2;
    const cy = o.top - h.top + o.height / 2;
    const card = el("div", "fly-card");
    const ic = el("span", "fc-ic");
    ic.innerHTML = svg(isImageName(name) ? "image" : "file");
    card.appendChild(ic);
    card.appendChild(el("span", "", name || "file"));
    layer.appendChild(card);
    const cw = card.offsetWidth || 140;
    const ch = card.offsetHeight || 34;
    const sxSide = Math.random() < 0.5 ? -cw - 20 : fxW - cw * 0.35;
    const sy = fxH * (0.45 + Math.random() * 0.4);
    const ex = cx - cw / 2;
    const ey = cy - ch / 2;
    const rot = (Math.random() * 12 - 6).toFixed(1) + "deg";
    card.style.setProperty("--dx", sxSide + "px");
    card.style.setProperty("--dy", sy + "px");
    card.style.setProperty("--tx", ex + "px");
    card.style.setProperty("--ty", ey + "px");
    card.style.setProperty("--rot", rot);
    card.style.left = "0";
    card.style.top = "0";
    card.style.animationDelay = "0ms";
    card.addEventListener("animationend", () => card.remove(), { once: true });
  }

  // ------------------------------------------------------------------
  // Recent files
  // ------------------------------------------------------------------
  function renderRecent(recent) {
    const grid = $("recentGrid");
    const sig = JSON.stringify((recent || []).map((r) => [r.path, r.at, r.size]));
    if (grid.dataset.sig === sig) return;
    grid.dataset.sig = sig;
    grid.replaceChildren();
    if (!recent || !recent.length) {
      const empty = el("div", "empty-card", "No files yet. Send something from your phone and it will appear here.");
      grid.appendChild(empty);
      return;
    }
    for (const item of recent) {
      const card = el("button", "recent-card");
      card.type = "button";
      const thumb = el("div", "recent-thumb");
      if (isImageName(item.name)) {
        const img = document.createElement("img");
        img.loading = "lazy";
        img.alt = "";
        img.src = "/v1/admin/file?path=" + encodeURIComponent(item.path);
        img.addEventListener("error", () => {
          thumb.replaceChildren(document.createTextNode(fileExt(item.name).toUpperCase()));
        }, { once: true });
        thumb.appendChild(img);
      } else {
        thumb.textContent = fileExt(item.name).toUpperCase();
      }
      const body = el("div", "recent-body");
      body.appendChild(el("div", "recent-name", item.name));
      const meta = [];
      if (item.size) meta.push(fmtSize(item.size));
      if (item.from) meta.push("from " + item.from);
      if (item.at) meta.push(fmtTime(item.at));
      body.appendChild(el("div", "recent-meta", meta.join(" · ")));
      card.append(thumb, body, (() => {
        const ic = el("span", "btx-ic");
        ic.style.color = "var(--faint)";
        ic.style.width = "16px";
        ic.style.height = "16px";
        ic.style.display = "grid";
        ic.innerHTML = svg("external");
        return ic;
      })());
      card.title = item.path || item.name;
      card.addEventListener("click", () => openFile(item.path));
      grid.appendChild(card);
    }
  }

  // ------------------------------------------------------------------
  // Pair code, devices, settings, clipboard
  // ------------------------------------------------------------------
  function renderCode(code) {
    const box = $("pairCode");
    const digits = String(code || "------").padStart(6, "•").slice(0, 6).split("");
    if (box.children.length !== 6) {
      box.replaceChildren();
      for (let i = 0; i < 6; i++) box.appendChild(el("span", "code-digit"));
    }
    digits.forEach((d, i) => { box.children[i].textContent = d; });
  }
  function setText(id, text) {
    const node = $(id);
    if (node && node.textContent !== text) node.textContent = text;
  }
  function renderDevices(data) {
    const devices = data.devices || [];
    const sig = JSON.stringify(devices);
    if (state.lastSig.devices === sig) return;
    state.lastSig.devices = sig;
    const list = $("deviceList");
    list.replaceChildren();
    setText("pairedSub", devices.length ? devices.length + (devices.length === 1 ? " phone paired" : " phones paired") : "No phone paired yet.");
    if (!devices.length) {
      list.appendChild(el("div", "empty-card", "Pair a phone with the code above. Paired phones can send to this PC without entering the code again."));
      return;
    }
    for (const dev of devices) {
      const item = el("div", "list-item");
      const ic = el("div", "icon-bubble");
      ic.style.color = "var(--accent)";
      ic.style.background = "rgba(76,197,242,.10)";
      ic.style.borderColor = "rgba(76,197,242,.22)";
      ic.innerHTML = svg("phone");
      const body = el("div", "li-body");
      body.appendChild(el("div", "li-title", dev.name || "Phone"));
      const sub = [];
      if (dev.id) sub.push(String(dev.id).replace(/^sd_/, "").slice(0, 12));
      if (dev.paired_at) sub.push("paired " + fmtTime(dev.paired_at));
      body.appendChild(el("div", "li-sub", sub.join(" · ")));
      const btn = el("button", "ghost small danger", "Unpair");
      btn.type = "button";
      let confirmTimer = null;
      btn.addEventListener("click", () => {
        if (btn.dataset.confirm === "1") {
          clearTimeout(confirmTimer);
          postJSON("/v1/admin/unpair", { id: dev.id }).then(() => {
            toast("Unpaired " + (dev.name || "phone"));
            poll(true);
          }).catch(() => toast("Could not unpair this phone"));
        } else {
          btn.dataset.confirm = "1";
          btn.textContent = "Confirm?";
          confirmTimer = setTimeout(() => { btn.dataset.confirm = ""; btn.textContent = "Unpair"; }, 2800);
        }
      });
      item.append(ic, body, btn);
      list.appendChild(item);
    }
  }
  function renderSettingsInfo(data) {
    const sig = JSON.stringify([data.receive_dir, data.addresses, data.port, data.notifier, data.version, data.clipboard && data.clipboard.tools]);
    if (state.lastSig.info === sig) return;
    state.lastSig.info = sig;
    const notifier = data.notifier || "none";
    const notifierLabels = {
      "dms-file": "DMS notifications with image preview",
      dms: "DMS notifications",
      "notify-send": "notify-send",
      none: "No notification tool found",
    };
    setText("notifierText", notifierLabels[notifier] || notifier);
    setText("notifierHint", notifier === "none"
      ? "Install DMS or libnotify (notify-send) to get desktop notifications."
      : "One notification appears when a whole batch is received.");
    setText("folderText", data.receive_dir || "");
    const tools = (data.clipboard && data.clipboard.tools) || "unavailable";
    setText("clipTools", tools === "wl-clipboard"
      ? "wl-clipboard is ready: text copied here appears on the phone and the other way around."
      : tools === "unavailable"
        ? "No clipboard tool found. Install wl-clipboard (sudo dnf install wl-clipboard)."
        : "Clipboard works with limited tools: " + tools + ".");
    setText("aboutVersion", "0.7.0");
    setText("footPort", String(data.port || 8787));
    const info = $("pcInfo");
    info.replaceChildren();
    const rows = [
      ["Address", (data.addresses || []).join(", ") || "No Wi-Fi address"],
      ["Port", String(data.port || 8787)],
      ["Receive folder", data.receive_dir || ""],
      ["Service version", data.version || ""],
    ];
    for (const [k, v] of rows) {
      const row = el("div", "info-row");
      row.appendChild(el("span", "k", k));
      row.appendChild(el("span", "v", v));
      info.appendChild(row);
    }
    if (!state.nameDirty && document.activeElement !== $("pcNameInput")) {
      $("pcNameInput").value = data.name || "";
    }
  }
  function renderClipStatus(data) {
    const clip = data.clipboard || {};
    if (state.activeTab === "clipboard") {
      if (clip.seq !== state.clipboardSeq) loadClipboard();
    } else {
      const cur = $("clipCurrent");
      const preview = clip.preview || "";
      if (preview) {
        cur.textContent = preview;
        cur.classList.remove("empty");
      } else {
        cur.textContent = "Nothing yet. Paste text below or copy on this PC.";
        cur.classList.add("empty");
      }
    }
  }
  async function loadClipboard() {
    try {
      const data = await getJSON("/v1/admin/clipboard");
      state.clipboardFull = data;
      state.clipboardSeq = data.seq || 0;
      setText("clipTools", data.tools === "wl-clipboard"
        ? "wl-clipboard is ready: text copied here appears on the phone and the other way around."
        : data.tools === "unavailable"
          ? "No clipboard tool found. Install wl-clipboard (sudo dnf install wl-clipboard)."
          : "Clipboard works with limited tools: " + (data.tools || "unknown") + ".");
      const cur = $("clipCurrent");
      cur.textContent = data.text || "Nothing yet. Paste text below or copy on this PC.";
      cur.classList.toggle("empty", !data.text);
      const history = data.history || [];
      const sig = JSON.stringify(history.map((h) => [h.seq, h.from, h.at]));
      if (state.clipboardHistoryKey === sig) return;
      state.clipboardHistoryKey = sig;
      const list = $("clipHistory");
      list.replaceChildren();
      if (!history.length) {
        list.appendChild(el("div", "empty-card", "Clipboard history is empty. Copy something on this PC or send text from your phone."));
        return;
      }
      for (const entry of history) {
        const item = el("div", "list-item");
        const body = el("div", "li-body");
        const top = el("div", "row gap");
        top.style.marginBottom = "4px";
        const from = entry.from === "PC" ? "PC" : (entry.from || "Phone");
        const badge = el("span", "badge " + (entry.from === "PC" ? "" : "accent"), from);
        top.append(badge, el("span", "li-sub", fmtTime(entry.at)));
        body.appendChild(top);
        body.appendChild(el("div", "li-text", entry.text || ""));
        const copyBtn = el("button", "icon-btn");
        copyBtn.type = "button";
        copyBtn.title = "Copy this text";
        copyBtn.setAttribute("aria-label", "Copy this text");
        copyBtn.innerHTML = svg("copy");
        copyBtn.addEventListener("click", () => copyText(entry.text || ""));
        item.append(body, copyBtn);
        list.appendChild(item);
      }
    } catch (_) {
      setText("clipTools", "Clipboard endpoint is not reachable.");
    }
  }
  async function setClipboardFromInput() {
    const text = $("clipInput").value;
    if (!text.trim()) { toast("Type or paste some text first"); return; }
    try {
      const res = await postJSON("/v1/admin/clipboard", { text });
      toast(res.copied ? "Saved and copied to the PC clipboard" : "Saved for your phone (wl-copy is not available)");
      $("clipInput").value = "";
      await loadClipboard();
    } catch (e) {
      toast(e.message === "empty" ? "Type or paste some text first" : "Could not set the clipboard");
    }
  }

  // ------------------------------------------------------------------
  // Status + polling
  // ------------------------------------------------------------------
  function setOnline(online) {
    state.online = online;
    const chip = $("statusChip");
    chip.classList.toggle("online", online);
    chip.classList.remove("busy");
    setText("statusText", online ? "Online" : "Offline");
    if (!online) {
      setText("pcSubtitle", "Service offline");
      $("heroChipText").textContent = "Offline";
      $("heroTitle").textContent = "NearDrop service is not running";
      $("heroSubtitle").textContent = "Start it with: systemctl --user start neardropd";
      setStats([]);
      setFoot([]);
      setFxMode("idle");
    }
  }
  function applyStatus(data) {
    const wasOnline = state.online;
    state.online = true;
    state.status = data;
    state.lastSig.status = JSON.stringify(data);
    const chip = $("statusChip");
    chip.classList.add("online");
    const active = !!(data.transfer && data.transfer.active) && !state.demo;
    chip.classList.toggle("busy", active);
    setText("statusText", active ? "Receiving" : "Online");
    const addr = (data.addresses && data.addresses.length) ? data.addresses[0] : "no Wi-Fi address";
    setText("pcSubtitle", (data.name || "This PC") + " · " + addr);
    renderCode(data.code);
    renderDevices(data);
    renderRecent(data.recent || []);
    renderSettingsInfo(data);
    renderClipStatus(data);

    const tr = data.transfer || {};
    if (state.demo) return;
    if (!wasOnline || (state.hero === "idle" && !tr.active)) {
      renderIdle();
    }

    if (tr.active) {
      if (state.hero !== "receiving" || !state.live) {
        state.live = true;
        state.currentFile = tr.file || "";
        particles = [];
        renderReceive(tr, true);
        setTimeout(() => spawnFlyingCard(tr.file || "file"), 180);
      } else {
        const fileChanged = tr.file && tr.file !== state.currentFile;
        if (fileChanged) {
          state.currentFile = tr.file;
          particles = [];
        }
        renderReceive(tr, fileChanged || Math.random() < 0.4);
      }
      state.liveEndAt = 0;
      return;
    }

    if (state.hero === "receiving") {
      state.live = false;
      state.liveEndAt = state.liveEndAt || performance.now();
      if (performance.now() - state.liveEndAt > 1300 && !(data.last_done && data.last_done.at * 1000 > performance.now() - 2000)) {
        renderIdle();
      }
    }

    const done = data.last_done;
    if (done && (done.seq || done.at)) {
      const key = (done.seq || 0) + ":" + (done.at || 0);
      if (state.lastDoneKey === "") {
        state.lastDoneKey = key;
        state.lastDoneSeq = done.seq || 0;
        if (done.at && (Date.now() / 1000 - done.at) < 20 && state.hero === "idle") {
          renderDone(done, false);
        }
      } else if (key !== state.lastDoneKey) {
        state.lastDoneKey = key;
        state.lastDoneSeq = done.seq || 0;
        state.live = false;
        renderDone(done, true);
        if (state.activeTab === "clipboard") loadClipboard();
      }
    }
  }
  async function poll(force) {
    if (state.pollInFlight && !force) return;
    state.pollInFlight = true;
    let next = 1000;
    try {
      const data = await getJSON("/v1/admin/status");
      if (data && data.ok) {
        state.lastSig.error = false;
        applyStatus(data);
        next = (data.transfer && data.transfer.active) ? 240 : 1000;
      }
    } catch (_) {
      if (state.hero !== "receiving" || state.hero === "receiving" && !state.online) {
        // Only flag offline after one failed poll; keep animations from a demo running.
      }
      if (!state.demo) setOnline(false);
      next = 2000;
    } finally {
      state.pollInFlight = false;
      clearTimeout(state.pollTimer);
      state.pollTimer = setTimeout(() => poll(), next);
    }
  }

  // ------------------------------------------------------------------
  // Demo / preview animation
  // ------------------------------------------------------------------
  function stopDemo() {
    if (state.demoInterval) clearInterval(state.demoInterval);
    state.demoInterval = null;
    if (state.demo && state.demo.endTimer) clearTimeout(state.demo.endTimer);
    state.demo = null;
    $("previewBtn").innerHTML = '<span class="btn-ic" data-icon="play"></span>Preview animation';
    const ic = $("previewBtn").querySelector(".btn-ic");
    if (ic) ic.innerHTML = svg("play");
    if (state.online) renderIdle();
  }
  function startDemo() {
    if (state.demo) { stopDemo(); return; }
    if (state.status && state.status.transfer && state.status.transfer.active) {
      toast("A real transfer is running right now");
      return;
    }
    const files = [
      "IMG_20261219_1842.jpg",
      "IMG_20261219_1843.jpg",
      "Vacation-poster.png",
      "Trip-notes.pdf",
    ];
    const sizes = [3_420_000, 4_180_000, 2_740_000, 860_000];
    const totalBytes = sizes.reduce((a, b) => a + b, 0);
    const duration = 5200;
    const start = performance.now();
    state.demo = { active: true, start, duration };
    $("previewBtn").innerHTML = '<span class="btn-ic">' + svg("refresh") + '</span>Stop preview';
    particles = [];
    let lastIndex = -1;
    const step = () => {
      if (!state.demo) return;
      const t = Math.min(1, (performance.now() - start) / duration);
      const eased = 1 - Math.pow(1 - t, 1.45);
      const overall = eased * totalBytes;
      let doneBytes = 0;
      let idx = 0;
      for (let i = 0; i < files.length; i++) {
        if (overall >= doneBytes + sizes[i]) { doneBytes += sizes[i]; idx = i + 1; }
        else break;
      }
      idx = Math.min(idx, files.length - 1);
      const within = Math.max(0, overall - doneBytes);
      const curSize = sizes[idx];
      const tr = {
        active: true,
        file: files[idx],
        index: idx + 1,
        total: files.length,
        received: Math.round(Math.min(curSize, within)),
        size: curSize,
        percent: Math.min(100, (within / curSize) * 100),
        overall_percent: eased * 100,
        speed: (2_600_000 + Math.sin(performance.now() / 380) * 900_000) * (0.6 + 0.4 * (1 - t)),
        from: "Xiaomi 13T",
      };
      if (idx !== lastIndex) {
        lastIndex = idx;
        particles = [];
        spawnFlyingCard(files[idx]);
        setTimeout(() => { if (state.demo) spawnFlyingCard(files[idx]); }, 220);
      }
      renderReceive(tr, false);
      if (t >= 1) {
        clearInterval(state.demoInterval);
        state.demoInterval = null;
        const done = {
          seq: 9999,
          at: Date.now() / 1000,
          count: files.length,
          bytes: totalBytes,
          duration: 5.8,
          from: "Xiaomi 13T",
          files,
        };
        state.live = false;
        renderDone(done, true);
        state.demo.endTimer = setTimeout(() => {
          state.demo = null;
          $("previewBtn").innerHTML = '<span class="btn-ic">' + svg("play") + '</span>Preview animation';
          if (state.online) renderIdle();
        }, 4200);
      }
    };
    state.demoInterval = setInterval(step, 80);
    step();
  }

  // ------------------------------------------------------------------
  // Events
  // ------------------------------------------------------------------
  $("previewBtn").addEventListener("click", startDemo);
  $("openFolderBtn").addEventListener("click", openFolder);
  $("openFolderBtn2").addEventListener("click", openFolder);

  $("copyCodeBtn").addEventListener("click", () => {
    const code = (state.status && state.status.code) || "";
    if (code) copyText(code, "Pair code copied");
  });
  $("newCodeBtn").addEventListener("click", async () => {
    try {
      const res = await postJSON("/v1/admin/code", {});
      renderCode(res.code);
      const row = $("pairCode");
      row.classList.remove("flash");
      void row.offsetWidth;
      row.classList.add("flash");
      toast("New pair code ready");
      poll(true);
    } catch (_) { toast("Could not create a new code"); }
  });
  $("pcNameInput").addEventListener("input", () => { state.nameDirty = true; });
  $("pcNameInput").addEventListener("keydown", (e) => { if (e.key === "Enter") $("saveNameBtn").click(); });
  $("saveNameBtn").addEventListener("click", async () => {
    const name = $("pcNameInput").value.trim();
    if (!name) { toast("The PC name cannot be empty"); return; }
    try {
      await postJSON("/v1/admin/name", { name });
      state.nameDirty = false;
      $("pcNameInput").blur();
      toast("PC renamed to " + name);
      poll(true);
    } catch (_) { toast("Could not rename this PC"); }
  });

  $("clipSetBtn").addEventListener("click", setClipboardFromInput);
  $("clipRefreshBtn").addEventListener("click", () => { loadClipboard(); toast("Clipboard refreshed"); });
  $("clipInput").addEventListener("keydown", (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key === "Enter") setClipboardFromInput();
  });

  $("testNotifyBtn").addEventListener("click", async () => {
    try {
      const res = await postJSON("/v1/admin/test-notify", {});
      toast(res.notifier === "none" ? "No notification tool found" : "Test notification sent");
    } catch (_) { toast("Could not send a notification"); }
  });
  $("copyPluginBtn").addEventListener("click", () => copyText("./install.sh plugin", "Command copied"));
  $("copyServiceCmd").addEventListener("click", () => copyText("systemctl --user status neardropd", "Command copied"));

  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) { poll(true); fxLoop(); }
  });
  window.addEventListener("resize", () => {
    resizeStars();
    resizeFx();
    if (state.activeTab === "receive") fxLoop();
  });

  // ------------------------------------------------------------------
  // Boot
  // ------------------------------------------------------------------
  resizeStars();
  requestAnimationFrame(starLoop);
  renderIdle();
  setTimeout(() => { resizeFx(); fxLoop(); }, 60);
  poll(true);
  setInterval(() => {
    if (state.activeTab === "clipboard" && !document.hidden) loadClipboard();
  }, 2500);
})();
