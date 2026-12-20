/* ==========================================================================
   Clix Player website — interactions
   ========================================================================== */

(() => {
  "use strict";

  const root = document.documentElement;
  const prefersReduced = window.matchMedia(
    "(prefers-reduced-motion: reduce)"
  ).matches;

  /* ------------------------------------------------------------------------
     Icons
     ------------------------------------------------------------------------ */

  const ICONS = {
    play: "M8 5v14l11-7z",
    queue:
      "M15 6H3v2h12V6zm0 4H3v2h12v-2zM3 16h8v-2H3v2zM17 6v8.18c-.31-.11-.65-.18-1-.18-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3V8h3V6h-5z",
    search:
      "M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
    heart:
      "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z",
    library:
      "M20 2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 5h-3v5.5a2.5 2.5 0 0 1-5 0 2.5 2.5 0 0 1 2.5-2.5c.57 0 1.08.19 1.5.51V5h4v2zM4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6z",
    album:
      "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 14.5A4.5 4.5 0 1 1 16.5 12 4.5 4.5 0 0 1 12 16.5zm0-7A2.5 2.5 0 1 0 14.5 12 2.5 2.5 0 0 0 12 9.5z",
    artist:
      "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
    folder:
      "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2h-8l-2-2z",
    playlist:
      "M19 9H2v2h17V9zm0-4H2v2h17V5zM2 15h13v-2H2v2zm15-2v6l5-3-5-3z",
    eq: "M7 18h2V6H7v12zm4 4h2V2h-2v20zm-8-8h2v-4H3v4zm12 4h2V6h-2v12zm4-8v4h2v-4h-2z",
    palette:
      "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
    image:
      "M21 19V5c0-1.1-.9-2-2-2H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zM8.5 13.5l2.5 3.01L14.5 12l4.5 6H5l3.5-4.5z",
    backup:
      "M19.35 10.04A7.49 7.49 0 0 0 12 4C9.11 4 6.6 5.64 5.35 8.04A5.994 5.994 0 0 0 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96zM14 13v4h-4v-4H7l5-5 5 5h-3z",
    close:
      "M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
    menu: "M3 6h18v2H3V6zm0 5h18v2H3v-2zm0 5h18v2H3v-2z",
    check: "M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
    arrow: "M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z",
    back: "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
    chevron:
      "M9.29 6.71 14.58 12l-5.29 5.29L10.7 18.7 17.4 12l-6.7-6.7-1.41 1.41z",
    drag: "M11 18c0 1.1-.9 2-2 2s-2-.9-2-2 .9-2 2-2 2 .9 2 2zm-2-8c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0-6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm6 4c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
    trash:
      "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
    undo: "M12.5 8c-2.65 0-5.05.99-6.9 2.6L2 7v9h9l-3.62-3.62c1.39-1.16 3.16-1.88 5.12-1.88 3.54 0 6.55 2.31 7.6 5.5l2.37-.78C21.08 11.03 17.15 8 12.5 8z",
    download: "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z",
    github:
      "M12 .5C5.65.5.5 5.65.5 12c0 5.08 3.29 9.39 7.86 10.91.58.1.79-.25.79-.56v-2c-3.2.7-3.87-1.37-3.87-1.37-.52-1.33-1.28-1.69-1.28-1.69-1.04-.71.08-.7.08-.7 1.15.08 1.76 1.18 1.76 1.18 1.03 1.76 2.69 1.25 3.35.96.1-.75.4-1.25.73-1.54-2.55-.29-5.24-1.28-5.24-5.68 0-1.26.45-2.28 1.18-3.09-.12-.29-.51-1.46.11-3.04 0 0 .97-.31 3.17 1.18a11 11 0 0 1 5.77 0c2.2-1.49 3.17-1.18 3.17-1.18.63 1.58.23 2.75.11 3.04.74.81 1.18 1.83 1.18 3.09 0 4.41-2.69 5.38-5.25 5.67.41.36.78 1.06.78 2.14v3.17c0 .31.21.67.8.56A11.5 11.5 0 0 0 23.5 12C23.5 5.65 18.35.5 12 .5Z",
    code: "M9.4 16.6 4.8 12l4.6-4.6L8 6l-6 6 6 6 1.4-1.4zm5.2 0 4.6-4.6-4.6-4.6L16 6l6 6-6 6-1.4-1.4z",
    phone:
      "M17 1H7c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-2-2-2zm0 18H7V5h10v14z",
    info: "M11 7h2v2h-2V7zm0 4h2v6h-2v-6zm1-9C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z",
    chart: "M5 9.2h3V19H5zM10.6 5h2.8v14h-2.8zm5.6 8H19v6h-2.8z",
    sync: "M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46A7.93 7.93 0 0 0 20 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74A7.93 7.93 0 0 0 4 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z",
    history:
      "M13 3a9 9 0 0 0-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42A8.954 8.954 0 0 0 13 21a9 9 0 0 0 0-18zm-1 5v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
  };

  const ic = (name, cls = "") =>
    `<svg class="icon ${cls}" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="${
      ICONS[name] || ICONS.info
    }"/></svg>`;

  function hydrateIcons(scope = document) {
    scope.querySelectorAll("[data-icon]").forEach((slot) => {
      if (slot.dataset.iconReady === "true") return;
      slot.innerHTML = ic(slot.dataset.icon);
      slot.dataset.iconReady = "true";
    });
  }

  /* ------------------------------------------------------------------------
     Site-wide Clix accent theme
     ------------------------------------------------------------------------ */

  const ACCENT_KEY = "clix-accent";
  const PALETTES = {
    red: "#F2303A", blue: "#0866F5", green: "#119B5B", purple: "#9226A8",
    orange: "#F58A00", pink: "#E33178", teal: "#00B89C", indigo: "#5146E8"
  };

  function applyAccent(name, persist = true) {
    const selected = Object.prototype.hasOwnProperty.call(PALETTES, name) ? name : "blue";
    const accent = PALETTES[selected];
    const rgb = accent.match(/[A-Fa-f0-9]{2}/g).map((part) => parseInt(part, 16));
    const primary = rgb.map((channel) => Math.round(channel * 0.82));
    const toHex = (channels) => `#${channels.map((channel) => channel.toString(16).padStart(2, "0")).join("")}`;

    root.dataset.theme = "light";
    root.dataset.accent = selected;
    root.style.setProperty("--accent", accent);
    root.style.setProperty("--primary", toHex(primary));
    root.style.setProperty("--primary-hover", toHex(primary.map((channel) => Math.round(channel * 0.84))));
    root.style.setProperty("--secondary", accent);
    root.style.setProperty("--tertiary", accent);

    if (persist) {
      try { localStorage.setItem(ACCENT_KEY, selected); } catch { /* Storage may be unavailable. */ }
    }

    document.querySelectorAll("[data-demo-palette]").forEach((button) => {
      button.setAttribute("aria-pressed", button.dataset.demoPalette === selected ? "true" : "false");
    });
    document.querySelectorAll('meta[name="theme-color"]').forEach((meta) => meta.setAttribute("content", "#F9FBFE"));
    root.classList.add("is-theming");
    window.setTimeout(() => root.classList.remove("is-theming"), 320);
  }

  function initAccentTheme() {
    let saved = "blue";
    try { saved = localStorage.getItem(ACCENT_KEY) || "blue"; } catch { /* Storage may be unavailable. */ }
    applyAccent(saved, false);

    document.querySelectorAll("[data-demo-palette]").forEach((button) => {
      button.addEventListener("click", () => applyAccent(button.dataset.demoPalette));
    });
  }

  /* ------------------------------------------------------------------------
     Mobile nav
     ------------------------------------------------------------------------ */

  function initMobileNav() {
    const toggle = document.getElementById("menu-toggle");
    const nav = document.getElementById("mobile-nav");
    if (!toggle || !nav) return;

    function close() {
      nav.hidden = true;
      toggle.setAttribute("aria-expanded", "false");
      toggle.setAttribute("aria-label", "Open menu");
    }

    toggle.addEventListener("click", (event) => {
      event.stopPropagation();
      const opening = nav.hidden;
      nav.hidden = !opening;
      toggle.setAttribute("aria-expanded", String(opening));
      toggle.setAttribute("aria-label", opening ? "Close menu" : "Open menu");
    });

    nav.querySelectorAll("a, button").forEach((item) => {
      item.addEventListener("click", () => window.setTimeout(close, 0));
    });

    document.addEventListener("click", (event) => {
      if (!nav.hidden && !nav.contains(event.target) && !toggle.contains(event.target)) {
        close();
      }
    });

    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && !nav.hidden) {
        close();
        toggle.focus();
      }
    });

    window.addEventListener("resize", () => {
      if (window.innerWidth >= 960 && !nav.hidden) close();
    });
  }

  /* ------------------------------------------------------------------------
     Scroll state + reveal
     ------------------------------------------------------------------------ */

  function initScrollState() {
    const appbar = document.getElementById("appbar");
    if (!appbar) return;

    const update = () => {
      appbar.classList.toggle("is-scrolled", window.scrollY > 12);
    };

    update();
    window.addEventListener("scroll", update, { passive: true });
  }

  function initReveal() {
    const els = document.querySelectorAll(".reveal");
    if (!els.length) return;

    if (prefersReduced || !("IntersectionObserver" in window)) {
      els.forEach((el) => el.classList.add("is-visible"));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { rootMargin: "0px 0px -8% 0px", threshold: 0.08 }
    );

    els.forEach((el, index) => {
      el.style.setProperty("--delay", `${Math.min(index % 4, 3) * 60}ms`);
      observer.observe(el);
    });
  }

  /* ------------------------------------------------------------------------
     Download dialog
     ------------------------------------------------------------------------ */

  function initDownloadDialog() {
    const dialog = document.getElementById("download-dialog");
    const triggers = document.querySelectorAll("[data-download]");
    if (!dialog || !triggers.length) return;

    triggers.forEach((trigger) => {
      trigger.addEventListener("click", (event) => {
        event.preventDefault();
        if (typeof dialog.showModal === "function") {
          dialog.showModal();
        } else {
          dialog.setAttribute("open", "");
        }
      });
    });

    dialog.querySelectorAll("[data-close-dialog]").forEach((closer) => {
      closer.addEventListener("click", () => dialog.close());
    });

    dialog.addEventListener("click", (event) => {
      if (event.target === dialog) dialog.close();
    });
  }

  /* ------------------------------------------------------------------------
     Equalizer presets on the homepage
     ------------------------------------------------------------------------ */

  function initEqualizerDemo() {
    const demo = document.querySelector("[data-eq-demo]");
    if (!demo) return;

    const presets = {
      flat: [42, 42, 42, 42, 42, 42, 42],
      pop: [56, 66, 50, 40, 56, 68, 60],
      custom: [70, 58, 45, 52, 63, 48, 72],
    };

    const buttons = demo.querySelectorAll("[data-eq-preset]");
    const bars = demo.querySelectorAll(".eq-bars span");

    buttons.forEach((button) => {
      button.addEventListener("click", () => {
        const name = button.dataset.eqPreset;
        const values = presets[name] || presets.flat;

        bars.forEach((bar, index) =>
          bar.style.setProperty("--h", `${values[index]}%`)
        );
        buttons.forEach((item) =>
          item.setAttribute(
            "aria-pressed",
            item.dataset.eqPreset === name ? "true" : "false"
          )
        );
      });
    });
  }

  /* ------------------------------------------------------------------------
     Screenshot tour
     ------------------------------------------------------------------------ */

  const TOUR = [
    {
      id: "home",
      label: "Home",
      src: "/assets/screenshots/home.jpg",
      alt: "Clix Player home screen showing the Daily Mix and recently played music.",
      title: "A clear home for your music",
      text: "The Home screen brings your music into view with a daily mix, recently played tracks and quick ways back into your collection.",
      bullets: ["Daily Mix and recently played", "Quick access to your music", "A home screen built around your library"],
    },
    {
      id: "library",
      label: "Library",
      src: "/assets/screenshots/library.jpg",
      alt: "Clix Player Library screen showing songs in the local music collection.",
      title: "Your local library",
      text: "Browse the music stored on your device. The Library keeps songs and the other collection views close at hand.",
      bullets: ["Local songs with artwork and details", "Albums, artists and playlists", "A dedicated place for your collection"],
    },
    {
      id: "albums",
      label: "Albums",
      src: "/assets/screenshots/albums.jpg",
      alt: "Clix Player Albums screen showing album artwork.",
      title: "Browse by album",
      text: "Move through your collection visually and open an album to explore its tracks.",
      bullets: ["Album artwork at a glance", "Browse your local releases", "Open albums to play their tracks"],
    },
    {
      id: "artists",
      label: "Artists",
      src: "/assets/screenshots/artists.jpg",
      alt: "Clix Player Artists screen showing artists in the local library.",
      title: "Find music by artist",
      text: "The Artists view groups your local collection by performer, making it easier to find the music you want.",
      bullets: ["Browse artists in your collection", "See available track counts", "Open an artist to explore their music"],
    },
    {
      id: "playlists",
      label: "Playlists",
      src: "/assets/screenshots/playlists.jpg",
      alt: "Clix Player Playlists screen showing saved playlists.",
      title: "Your playlists, your way",
      text: "Keep tracks together in playlists and return to the collections that fit the moment.",
      bullets: ["Create and manage playlists", "Give collections a personal look", "Keep favourite listening moods together"],
    },
    {
      id: "search",
      label: "Search",
      src: "/assets/screenshots/search.jpg",
      alt: "Clix Player Search screen showing matching music.",
      title: "Find a track fast",
      text: "Search your local library and narrow the results to the music you are looking for.",
      bullets: ["Search across your library", "Filter by content type", "Play directly from results"],
    },
    {
      id: "next-up",
      label: "Next Up",
      src: "/assets/screenshots/now-playing-next-up.jpg",
      alt: "Clix Player Next Up screen showing the playback queue.",
      title: "You decide what comes next",
      text: "The Next Up screen makes the queue visible and editable. Reorder upcoming tracks, remove something, or undo a removal.",
      bullets: ["Reorder upcoming tracks", "Remove tracks with Undo", "Review the playback queue"],
    },
    {
      id: "equalizer",
      label: "Equalizer",
      src: "/assets/screenshots/equalizer.jpg",
      alt: "Clix Player Equalizer screen showing audio presets and controls.",
      title: "Shape the sound",
      text: "Choose an equalizer preset or fine-tune the bands. Extra effects depend on the capabilities exposed by your device.",
      bullets: ["Flat, Pop and other presets", "Adjustable equalizer bands", "Device-supported audio effects"],
    },
    {
      id: "settings",
      label: "Settings",
      src: "/assets/screenshots/settings.jpg",
      alt: "Clix Player Settings screen showing app options.",
      title: "The details are yours",
      text: "Settings brings appearance, playback, backup and app information together in one place.",
      bullets: ["Appearance and playback options", "Audio equalizer settings", "Backup, restore and device capabilities"],
    },
  ];

  function initTour() {
    const tabsHost = document.getElementById("tour-tabs");
    const screenshot = document.getElementById("tour-screen");
    const title = document.getElementById("tour-title");
    const text = document.getElementById("tour-text");
    const bullets = document.getElementById("tour-bullets");
    const caption = document.getElementById("tour-caption");
    const prev = document.getElementById("tour-prev");
    const next = document.getElementById("tour-next");

    if (!tabsHost || !screenshot) return;

    let activeId = TOUR[0].id;
    let swapTimer = null;

    const tabs = TOUR.map((item, index) => {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "tour-tab";
      button.id = `tour-tab-${item.id}`;
      button.setAttribute("role", "tab");
      button.setAttribute("aria-controls", "tour-panel");
      button.setAttribute("aria-selected", index === 0 ? "true" : "false");
      button.tabIndex = index === 0 ? 0 : -1;
      button.textContent = item.label;
      button.dataset.tourId = item.id;
      button.addEventListener("click", () => activate(item.id, true));
      tabsHost.appendChild(button);
      return button;
    });

    function setDetails(item) {
      title.textContent = item.title;
      text.textContent = item.text;
      if (bullets) {
        bullets.innerHTML = item.bullets
          .map((line) => `<li>${ic("check")}<span>${line}</span></li>`)
          .join("");
      }
      screenshot.alt = item.alt;
      if (caption) caption.textContent = "Original screenshot captured from Clix Player for Android.";
    }

    function activate(id, focusTab = false, initial = false) {
      const item = TOUR.find((entry) => entry.id === id) || TOUR[0];
      activeId = item.id;

      tabs.forEach((tab) => {
        const selected = tab.dataset.tourId === activeId;
        tab.setAttribute("aria-selected", String(selected));
        tab.tabIndex = selected ? 0 : -1;
        if (focusTab && selected) tab.focus();
      });

      setDetails(item);
      window.clearTimeout(swapTimer);

      if (initial || prefersReduced) {
        screenshot.src = item.src;
        screenshot.classList.remove("is-swapping");
        return;
      }

      screenshot.classList.add("is-swapping");
      swapTimer = window.setTimeout(() => {
        screenshot.src = item.src;
        screenshot.classList.remove("is-swapping");
      }, 130);
    }

    tabsHost.addEventListener("keydown", (event) => {
      const currentIndex = TOUR.findIndex((item) => item.id === activeId);
      let nextIndex = null;

      if (event.key === "ArrowRight") nextIndex = (currentIndex + 1) % TOUR.length;
      if (event.key === "ArrowLeft") nextIndex = (currentIndex - 1 + TOUR.length) % TOUR.length;
      if (event.key === "Home") nextIndex = 0;
      if (event.key === "End") nextIndex = TOUR.length - 1;

      if (nextIndex === null) return;
      event.preventDefault();
      activate(TOUR[nextIndex].id, true);
    });

    function step(direction) {
      const currentIndex = TOUR.findIndex((item) => item.id === activeId);
      const nextIndex = (currentIndex + direction + TOUR.length) % TOUR.length;
      activate(TOUR[nextIndex].id, true);
    }

    if (prev) prev.addEventListener("click", () => step(-1));
    if (next) next.addEventListener("click", () => step(1));

    activate(TOUR[0].id, false, true);
  }

  /* ------------------------------------------------------------------------
     Footer year
     ------------------------------------------------------------------------ */

  function initYear() {
    document.querySelectorAll("[data-year]").forEach((el) => {
      el.textContent = String(new Date().getFullYear());
    });
  }

  /* ------------------------------------------------------------------------
     Boot
     ------------------------------------------------------------------------ */

  function boot() {
    hydrateIcons();

    initAccentTheme();
    initMobileNav();
    initScrollState();
    initReveal();
    initDownloadDialog();
    initEqualizerDemo();
    initTour();
    initYear();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot);
  } else {
    boot();
  }
})();