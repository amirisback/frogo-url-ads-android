/* ==========================================================================
   Mobile Ads SDK — URL Base (v1.0.0) Documentation Interactivity
   Pure vanilla ES2020 — zero build step, works offline & on GitHub Pages
   ========================================================================== */

(() => {
  "use strict";

  const THEME_STORAGE_KEY = "urlads-docs-theme";
  const htmlEl = document.documentElement;
  const colorSchemeMeta = document.querySelector('meta[name="color-scheme"]');
  const liveAnnouncer = document.getElementById("a11y-announcer");
  const copyToast = document.getElementById("copy-toast");
  let toastTimer = null;

  function announce(message) {
    if (!liveAnnouncer) return;
    liveAnnouncer.textContent = "";
    window.requestAnimationFrame(() => {
      liveAnnouncer.textContent = message;
    });
  }

  function showToast(message) {
    if (!copyToast) return;
    copyToast.textContent = message;
    copyToast.classList.add("is-visible");
    window.clearTimeout(toastTimer);
    toastTimer = window.setTimeout(() => {
      copyToast.classList.remove("is-visible");
    }, 1800);
  }

  /* ------------------------------------------------------------------------
     1. Theme Persistence (Dark Default + Light Mode Toggle)
     ------------------------------------------------------------------------ */
  const themeToggle = document.getElementById("theme-toggle");

  function applyTheme(theme, persist) {
    const resolved = theme === "light" ? "light" : "dark";
    htmlEl.dataset.theme = resolved;
    if (colorSchemeMeta) {
      colorSchemeMeta.content = resolved;
    }
    if (themeToggle) {
      const isLight = resolved === "light";
      themeToggle.setAttribute("aria-pressed", String(isLight));
      themeToggle.setAttribute(
        "aria-label",
        isLight ? "Switch to dark theme" : "Switch to light theme"
      );
      themeToggle.title = isLight ? "Switch to dark theme" : "Switch to light theme";
    }
    if (persist) {
      try {
        window.localStorage.setItem(THEME_STORAGE_KEY, resolved);
      } catch (_) {
        // Ignore storage restrictions (e.g., private browsing or file:// policies)
      }
    }
  }

  applyTheme(htmlEl.dataset.theme || "dark", false);

  if (themeToggle) {
    themeToggle.addEventListener("click", () => {
      const next = htmlEl.dataset.theme === "light" ? "dark" : "light";
      applyTheme(next, true);
      announce(`Switched to ${next} theme`);
    });
  }

  window.addEventListener("storage", (event) => {
    if (event.key === THEME_STORAGE_KEY && event.newValue) {
      applyTheme(event.newValue, false);
    }
  });

  /* ------------------------------------------------------------------------
     2. Mobile Navigation Drawer
     ------------------------------------------------------------------------ */
  const sidebar = document.getElementById("docs-sidebar");
  const drawerScrim = document.getElementById("drawer-scrim");
  const drawerOpenBtn = document.getElementById("mobile-menu-btn");
  const drawerCloseBtn = document.getElementById("drawer-close-btn");

  function setDrawerOpen(open) {
    if (!sidebar || !drawerScrim) return;
    sidebar.classList.toggle("is-open", open);
    drawerScrim.classList.toggle("is-open", open);
    document.body.classList.toggle("drawer-open", open);
    if (drawerOpenBtn) {
      drawerOpenBtn.setAttribute("aria-expanded", String(open));
    }
    if (open && drawerCloseBtn) {
      drawerCloseBtn.focus();
    } else if (!open && drawerOpenBtn && window.innerWidth < 1024) {
      drawerOpenBtn.focus();
    }
  }

  if (drawerOpenBtn) {
    drawerOpenBtn.addEventListener("click", () => {
      const isOpen = sidebar && sidebar.classList.contains("is-open");
      setDrawerOpen(!isOpen);
    });
  }
  if (drawerCloseBtn) {
    drawerCloseBtn.addEventListener("click", () => setDrawerOpen(false));
  }
  if (drawerScrim) {
    drawerScrim.addEventListener("click", () => setDrawerOpen(false));
  }

  document.querySelectorAll(".toc-link").forEach((link) => {
    link.addEventListener("click", () => {
      if (sidebar && sidebar.classList.contains("is-open")) {
        setDrawerOpen(false);
      }
    });
  });

  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && sidebar && sidebar.classList.contains("is-open")) {
      setDrawerOpen(false);
    }
  });

  /* ------------------------------------------------------------------------
     3. IntersectionObserver Scroll-Spy for Sidebar TOC
     ------------------------------------------------------------------------ */
  const tocLinks = Array.from(document.querySelectorAll(".toc-link[href^='#']"));
  const sectionMap = new Map();
  tocLinks.forEach((link) => {
    const id = link.getAttribute("href").slice(1);
    const section = document.getElementById(id);
    if (section) sectionMap.set(section, link);
  });

  function setActiveToc(activeLink) {
    tocLinks.forEach((link) => {
      if (link === activeLink) {
        link.setAttribute("aria-current", "true");
      } else {
        link.removeAttribute("aria-current");
      }
    });
  }

  if ("IntersectionObserver" in window && sectionMap.size > 0) {
    const observer = new IntersectionObserver(
      (entries) => {
        const visible = entries
          .filter((entry) => entry.isIntersecting)
          .sort((a, b) => a.boundingClientRect.top - b.boundingClientRect.top);
        if (visible.length > 0) {
          const link = sectionMap.get(visible[0].target);
          if (link) setActiveToc(link);
        }
      },
      { rootMargin: "-80px 0px -65% 0px", threshold: 0.01 }
    );
    sectionMap.forEach((_, section) => observer.observe(section));
  }

  /* ------------------------------------------------------------------------
     4. Accessible WAI-ARIA Code Switcher Tabs
     ------------------------------------------------------------------------ */
  document.querySelectorAll("[data-tabs]").forEach((container) => {
    const tabs = Array.from(container.querySelectorAll('[role="tab"]'));
    const panels = Array.from(container.querySelectorAll('[role="tabpanel"]'));

    function activateTab(targetTab, focusTab) {
      tabs.forEach((tab) => {
        const selected = tab === targetTab;
        tab.setAttribute("aria-selected", String(selected));
        tab.tabIndex = selected ? 0 : -1;
      });
      const targetPanelId = targetTab.getAttribute("aria-controls");
      panels.forEach((panel) => {
        panel.hidden = panel.id !== targetPanelId;
      });
      if (focusTab) targetTab.focus();
    }

    tabs.forEach((tab, index) => {
      tab.addEventListener("click", () => activateTab(tab, false));
      tab.addEventListener("keydown", (event) => {
        let nextIndex = null;
        if (event.key === "ArrowRight") nextIndex = (index + 1) % tabs.length;
        else if (event.key === "ArrowLeft") nextIndex = (index - 1 + tabs.length) % tabs.length;
        else if (event.key === "Home") nextIndex = 0;
        else if (event.key === "End") nextIndex = tabs.length - 1;

        if (nextIndex !== null) {
          event.preventDefault();
          activateTab(tabs[nextIndex], true);
        }
      });
    });
  });

  /* ------------------------------------------------------------------------
     5. Copy-to-Clipboard with file:// Fallback
     ------------------------------------------------------------------------ */
  async function copyTextToClipboard(text) {
    if (navigator.clipboard && window.isSecureContext) {
      try {
        await navigator.clipboard.writeText(text);
        return true;
      } catch (_) {
        // Fall through to textarea fallback
      }
    }
    const textarea = document.createElement("textarea");
    textarea.value = text;
    textarea.setAttribute("readonly", "");
    textarea.style.position = "fixed";
    textarea.style.top = "-9999px";
    document.body.appendChild(textarea);
    textarea.select();
    let ok = false;
    try {
      ok = document.execCommand("copy");
    } catch (_) {
      ok = false;
    }
    document.body.removeChild(textarea);
    return ok;
  }

  function resolveCopyPayload(button) {
    if (button.dataset.copyText) return button.dataset.copyText;
    if (button.dataset.copyTarget) {
      const target = document.getElementById(button.dataset.copyTarget);
      return target ? target.textContent.trim() : "";
    }
    const shell = button.closest(".code-shell");
    if (shell) {
      const activePanel = shell.querySelector('[role="tabpanel"]:not([hidden]) code');
      return activePanel ? activePanel.textContent.trim() : "";
    }
    const miniWrap = button.closest(".mini-code-wrap");
    if (miniWrap) {
      const code = miniWrap.querySelector("code");
      return code ? code.textContent.trim() : "";
    }
    return "";
  }

  document.addEventListener("click", async (event) => {
    const button = event.target.closest("[data-copy-btn]");
    if (!button) return;
    const text = resolveCopyPayload(button);
    if (!text) return;

    const copied = await copyTextToClipboard(text);
    if (!copied) return;

    const labelEl = button.querySelector(".copy-label");
    if (!button.dataset.originalLabel) {
      button.dataset.originalLabel = (labelEl ? labelEl.textContent : button.textContent) || "Copy";
    }
    const original = button.dataset.originalLabel;
    button.classList.add("is-copied");
    if (labelEl) {
      labelEl.textContent = "Copied";
    } else {
      button.textContent = "Copied";
    }
    announce("Code copied to clipboard");
    showToast("Copied to clipboard");

    window.clearTimeout(button._copyTimer);
    button._copyTimer = window.setTimeout(() => {
      button.classList.remove("is-copied");
      if (labelEl) {
        labelEl.textContent = original;
      } else {
        button.textContent = original;
      }
    }, 1800);
  });

  /* ------------------------------------------------------------------------
     6. Showcase Category Filter & Native <dialog> Lightbox
     ------------------------------------------------------------------------ */
  const showcaseFilterButtons = Array.from(document.querySelectorAll("[data-showcase-filter]"));
  const showcaseCards = Array.from(document.querySelectorAll(".showcase-card"));

  function getVisibleShowcaseCards() {
    return showcaseCards.filter((card) => !card.hidden);
  }

  showcaseFilterButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const filter = btn.dataset.showcaseFilter;
      showcaseFilterButtons.forEach((b) =>
        b.setAttribute("aria-pressed", String(b === btn))
      );
      showcaseCards.forEach((card) => {
        const match = filter === "all" || card.dataset.category === filter;
        card.hidden = !match;
      });
      const count = getVisibleShowcaseCards().length;
      announce(`Showing ${count} live showcase screenshots`);
    });
  });

  const lightbox = document.getElementById("showcase-lightbox");
  const lightboxImg = document.getElementById("lightbox-img");
  const lightboxTitle = document.getElementById("lightbox-title");
  const lightboxTag = document.getElementById("lightbox-tag");
  const lightboxCaption = document.getElementById("lightbox-caption");
  const lightboxSnippet = document.getElementById("lightbox-snippet");
  const lightboxCounter = document.getElementById("lightbox-counter");
  const lightboxPrev = document.getElementById("lightbox-prev");
  const lightboxNext = document.getElementById("lightbox-next");
  const lightboxClose = document.getElementById("lightbox-close");

  let activeLightboxIndex = 0;

  function renderLightboxCard(index) {
    const visibleCards = getVisibleShowcaseCards();
    if (visibleCards.length === 0) return;
    activeLightboxIndex = (index + visibleCards.length) % visibleCards.length;
    const card = visibleCards[activeLightboxIndex];
    const img = card.querySelector(".phone-screen img");
    const title = card.querySelector(".showcase-title");
    const tag = card.querySelector(".showcase-tag");
    const caption = card.querySelector(".showcase-caption");
    const code = card.querySelector(".mini-code-wrap code");

    if (lightboxImg && img) {
      lightboxImg.src = img.getAttribute("src");
      lightboxImg.alt = img.alt;
    }
    if (lightboxTitle && title) lightboxTitle.textContent = title.textContent;
    if (lightboxTag && tag) lightboxTag.textContent = tag.textContent;
    if (lightboxCaption && caption) lightboxCaption.textContent = caption.textContent;
    if (lightboxSnippet && code) lightboxSnippet.textContent = code.textContent.trim();
    if (lightboxCounter) {
      lightboxCounter.textContent = `${activeLightboxIndex + 1} / ${visibleCards.length}`;
    }
  }

  showcaseCards.forEach((card) => {
    const trigger = card.querySelector(".phone-trigger");
    if (!trigger || !lightbox) return;
    trigger.addEventListener("click", () => {
      const visibleCards = getVisibleShowcaseCards();
      const idx = visibleCards.indexOf(card);
      renderLightboxCard(idx >= 0 ? idx : 0);
      if (typeof lightbox.showModal === "function") {
        lightbox.showModal();
      } else {
        lightbox.setAttribute("open", "");
      }
    });
  });

  if (lightboxPrev) {
    lightboxPrev.addEventListener("click", () => renderLightboxCard(activeLightboxIndex - 1));
  }
  if (lightboxNext) {
    lightboxNext.addEventListener("click", () => renderLightboxCard(activeLightboxIndex + 1));
  }
  if (lightboxClose && lightbox) {
    lightboxClose.addEventListener("click", () => lightbox.close());
  }

  if (lightbox) {
    lightbox.addEventListener("keydown", (event) => {
      if (event.key === "ArrowLeft") {
        event.preventDefault();
        renderLightboxCard(activeLightboxIndex - 1);
      } else if (event.key === "ArrowRight") {
        event.preventDefault();
        renderLightboxCard(activeLightboxIndex + 1);
      }
    });

    // Progressive light-dismiss fallback for browsers without closedby="any"
    if (!("closedBy" in HTMLDialogElement.prototype)) {
      const isOutside = (e) => {
        const rect = lightbox.getBoundingClientRect();
        return (
          e.clientX < rect.left ||
          e.clientX > rect.right ||
          e.clientY < rect.top ||
          e.clientY > rect.bottom
        );
      };
      let pressedOutside = false;
      lightbox.addEventListener("pointerdown", (e) => {
        pressedOutside = isOutside(e);
      });
      lightbox.addEventListener("pointerup", (e) => {
        if (pressedOutside && isOutside(e)) {
          lightbox.close();
        }
      });
    }
  }

  /* ------------------------------------------------------------------------
     7. Live API Reference Search & Scope Filtering
     ------------------------------------------------------------------------ */
  const apiSearchInput = document.getElementById("api-search-input");
  const apiClearBtn = document.getElementById("api-search-clear");
  const apiCountEl = document.getElementById("api-result-count");
  const apiEmptyEl = document.getElementById("api-empty-state");
  const apiEmptyQueryEl = document.getElementById("api-empty-query");
  const apiResetBtn = document.getElementById("api-reset-btn");
  const apiScopeButtons = Array.from(document.querySelectorAll("[data-api-scope]"));
  const apiGroups = Array.from(document.querySelectorAll("[data-api-group]"));
  const apiRows = Array.from(document.querySelectorAll("[data-api-group] tbody tr"));
  const headerSearchTrigger = document.getElementById("header-search-trigger");

  let activeApiScope = "all";

  function filterApiReference() {
    const query = (apiSearchInput ? apiSearchInput.value : "").trim().toLowerCase();
    if (apiClearBtn) {
      apiClearBtn.hidden = query.length === 0;
    }

    let visibleRowCount = 0;
    apiGroups.forEach((group) => {
      const groupName = group.dataset.apiGroup;
      const scopeMatch = activeApiScope === "all" || activeApiScope === groupName;
      let groupVisibleRows = 0;

      group.querySelectorAll("tbody tr").forEach((row) => {
        const textMatch = query === "" || row.textContent.toLowerCase().includes(query);
        const show = scopeMatch && textMatch;
        row.hidden = !show;
        if (show) {
          groupVisibleRows += 1;
          visibleRowCount += 1;
        }
      });

      group.hidden = !scopeMatch || groupVisibleRows === 0;
    });

    if (apiCountEl) {
      apiCountEl.textContent = `Showing ${visibleRowCount} of ${apiRows.length} entries`;
    }
    if (apiEmptyEl) {
      apiEmptyEl.hidden = visibleRowCount > 0;
      if (apiEmptyQueryEl) {
        apiEmptyQueryEl.textContent = apiSearchInput ? apiSearchInput.value.trim() : "";
      }
    }
  }

  if (apiSearchInput) {
    apiSearchInput.addEventListener("input", filterApiReference);
  }

  if (apiClearBtn) {
    apiClearBtn.addEventListener("click", () => {
      if (apiSearchInput) {
        apiSearchInput.value = "";
        apiSearchInput.focus();
      }
      filterApiReference();
    });
  }

  apiScopeButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      activeApiScope = btn.dataset.apiScope;
      apiScopeButtons.forEach((b) => b.setAttribute("aria-pressed", String(b === btn)));
      filterApiReference();
    });
  });

  if (apiResetBtn) {
    apiResetBtn.addEventListener("click", () => {
      activeApiScope = "all";
      apiScopeButtons.forEach((b) =>
        b.setAttribute("aria-pressed", String(b.dataset.apiScope === "all"))
      );
      if (apiSearchInput) {
        apiSearchInput.value = "";
        apiSearchInput.focus();
      }
      filterApiReference();
    });
  }

  function focusApiSearch() {
    const apiSection = document.getElementById("api-reference");
    if (apiSection) {
      apiSection.scrollIntoView({ behavior: "smooth", block: "start" });
    }
    if (apiSearchInput) {
      window.setTimeout(() => apiSearchInput.focus({ preventScroll: true }), 220);
    }
  }

  if (headerSearchTrigger) {
    headerSearchTrigger.addEventListener("click", focusApiSearch);
  }

  document.addEventListener("keydown", (event) => {
    if (
      event.key === "/" &&
      !event.ctrlKey &&
      !event.metaKey &&
      !event.altKey &&
      !["INPUT", "TEXTAREA", "SELECT"].includes(document.activeElement?.tagName || "")
    ) {
      event.preventDefault();
      focusApiSearch();
    }
  });

  filterApiReference();
})();
