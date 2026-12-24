/* Yushala Documentation Portal — Interactive Motion & Navigation */
(function () {
  "use strict";

  const prefersReduced = () =>
    window.matchMedia &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  const sidebar = document.getElementById("sb");
  const menuBtn = document.querySelector(".menu-btn");
  const progressBar = document.querySelector(".scroll-progress");

  // Resolve current page filename ("" or "/" -> "index.html")
  function currentPageName() {
    const p = window.location.pathname.replace(/\/+$/, "");
    const last = p.split("/").pop() || "";
    return last.endsWith(".html") ? last : "index.html";
  }

  function parseLinkTarget(href) {
    if (!href || href.startsWith("http")) return null;
    const [rawPage, hash] = href.split("#");
    const page = rawPage ? rawPage.split("/").pop() : currentPageName();
    return { page: page || "index.html", hash: hash || "" };
  }

  const pageName = currentPageName();
  const navLinks = sidebar ? Array.from(sidebar.querySelectorAll(".nav-link")) : [];
  const tocLinks = Array.from(document.querySelectorAll(".toc a[href^='#']"));

  // Map in-page section IDs to sidebar + TOC links
  const sectionIds = [];
  const sectionById = new Map();

  navLinks.forEach((link) => {
    const target = parseLinkTarget(link.getAttribute("href"));
    if (target && target.page === pageName && target.hash) {
      const el = document.getElementById(target.hash);
      if (el && !sectionById.has(target.hash)) {
        sectionById.set(target.hash, el);
        sectionIds.push(target.hash);
      }
    }
  });

  tocLinks.forEach((link) => {
    const hash = (link.getAttribute("href") || "").slice(1);
    if (hash) {
      const el = document.getElementById(hash);
      if (el && !sectionById.has(hash)) {
        sectionById.set(hash, el);
        sectionIds.push(hash);
      }
    }
  });

  // Sort sections in actual DOM order
  const orderedSections = Array.from(sectionById.entries())
    .sort((a, b) =>
      a[1].compareDocumentPosition(b[1]) & Node.DOCUMENT_POSITION_FOLLOWING
        ? -1
        : 1
    )
    .map(([id, el]) => ({ id, el }));

  // Create sliding highlight indicator inside sidebar
  let navIndicator = null;
  if (sidebar) {
    navIndicator = document.createElement("div");
    navIndicator.className = "nav-indicator";
    navIndicator.setAttribute("aria-hidden", "true");
    sidebar.appendChild(navIndicator);
  }

  // Create sliding vertical indicator inside right TOC
  const toc = document.querySelector(".toc");
  let tocIndicator = null;
  if (toc) {
    tocIndicator = document.createElement("div");
    tocIndicator.className = "toc-indicator";
    tocIndicator.setAttribute("aria-hidden", "true");
    toc.appendChild(tocIndicator);
  }

  function moveIndicator(indicator, container, targetEl, instant) {
    if (!indicator || !container || !targetEl) {
      if (indicator) indicator.style.opacity = "0";
      return;
    }
    const cRect = container.getBoundingClientRect();
    const tRect = targetEl.getBoundingClientRect();
    if (tRect.height === 0 || cRect.height === 0) return;

    const top = tRect.top - cRect.top + container.scrollTop;
    const height = tRect.height;

    if (instant || prefersReduced()) {
      indicator.style.transition = "none";
    } else {
      indicator.style.transition = "";
    }
    indicator.style.height = `${height}px`;
    indicator.style.transform = `translate3d(0, ${top}px, 0)`;
    indicator.style.opacity = "1";

    if (instant) {
      // Force reflow so subsequent moves animate cleanly
      void indicator.offsetHeight;
      indicator.style.transition = "";
    }
  }

  function findPrimaryPageLink() {
    return navLinks.find((link) => {
      const target = parseLinkTarget(link.getAttribute("href"));
      return target && target.page === pageName && !target.hash;
    });
  }

  let activeHash = "";
  let userLockUntil = 0;

  function setActiveSection(hash, instant) {
    activeHash = hash;

    // Pick the active left-sidebar link
    let activeNavLink = null;
    if (hash) {
      activeNavLink =
        navLinks.find((link) => {
          const target = parseLinkTarget(link.getAttribute("href"));
          return target && target.page === pageName && target.hash === hash;
        }) || null;
    }
    if (!activeNavLink) {
      activeNavLink = findPrimaryPageLink() || null;
    }

    navLinks.forEach((link) => {
      const isAct = link === activeNavLink;
      link.classList.toggle("active", isAct);
      if (isAct) {
        link.setAttribute("aria-current", hash ? "location" : "page");
      } else {
        link.removeAttribute("aria-current");
      }
    });

    // Pick the active right-TOC link
    let activeTocLink = null;
    if (hash) {
      activeTocLink =
        tocLinks.find((link) => link.getAttribute("href") === `#${hash}`) ||
        null;
    } else if (tocLinks.length > 0 && orderedSections.length > 0) {
      activeTocLink = null;
    }

    tocLinks.forEach((link) => {
      link.classList.toggle("active", link === activeTocLink);
    });

    moveIndicator(navIndicator, sidebar, activeNavLink, instant);
    moveIndicator(tocIndicator, toc, activeTocLink, instant);
  }

  // Smooth scroll progress bar across topbar
  function updateProgress() {
    if (!progressBar) return;
    const docEl = document.documentElement;
    const maxScroll = Math.max(1, docEl.scrollHeight - window.innerHeight);
    const ratio = Math.min(1, Math.max(0, window.scrollY / maxScroll));
    progressBar.style.transform = `scaleX(${ratio.toFixed(4)})`;
  }

  // Determine which heading is active while scrolling
  function detectActiveSection() {
    if (Date.now() < userLockUntil) return;
    if (orderedSections.length === 0) return;

    const scrollTop = window.scrollY;
    const nearTop = scrollTop < 80;
    const nearBottom =
      scrollTop + window.innerHeight >=
      document.documentElement.scrollHeight - 24;

    if (nearTop) {
      setActiveSection("", false);
      return;
    }
    if (nearBottom) {
      const last = orderedSections[orderedSections.length - 1];
      setActiveSection(last.id, false);
      return;
    }

    const offset = 150;
    let current = "";
    for (const sec of orderedSections) {
      const rect = sec.el.getBoundingClientRect();
      if (rect.top <= offset) {
        current = sec.id;
      } else {
        break;
      }
    }
    if (current !== activeHash) {
      setActiveSection(current, false);
    }
  }

  let rafPending = false;
  function onScroll() {
    if (rafPending) return;
    rafPending = true;
    window.requestAnimationFrame(() => {
      updateProgress();
      detectActiveSection();
      rafPending = false;
    });
  }

  // Click handler for smooth instant indicator response on sidebar & TOC
  function handleInPageClick(link, e) {
    const target = parseLinkTarget(link.getAttribute("href"));
    if (!target || target.page !== pageName) return;

    // Close mobile drawer when navigating
    if (sidebar && sidebar.classList.contains("open")) {
      sidebar.classList.remove("open");
      if (menuBtn) menuBtn.setAttribute("aria-expanded", "false");
    }

    // Lock scroll-spy briefly during smooth scroll so the pill glides cleanly
    userLockUntil = Date.now() + 750;

    if (!target.hash) {
      e.preventDefault();
      setActiveSection("", false);
      window.scrollTo({
        top: 0,
        behavior: prefersReduced() ? "auto" : "smooth",
      });
      if (window.location.hash) {
        history.pushState(null, "", window.location.pathname);
      }
      return;
    }

    const dest = document.getElementById(target.hash);
    if (dest) {
      e.preventDefault();
      setActiveSection(target.hash, false);
      history.pushState(null, "", `#${target.hash}`);
      dest.scrollIntoView({
        behavior: prefersReduced() ? "auto" : "smooth",
        block: "start",
      });
    }
  }

  navLinks.forEach((link) => {
    link.addEventListener("click", (e) => handleInPageClick(link, e));
  });

  tocLinks.forEach((link) => {
    link.addEventListener("click", (e) => handleInPageClick(link, e));
  });

  // Mobile menu toggle + Escape + click outside
  if (menuBtn && sidebar) {
    menuBtn.setAttribute("aria-expanded", "false");
    menuBtn.setAttribute("aria-controls", "sb");
    menuBtn.addEventListener("click", () => {
      const open = sidebar.classList.toggle("open");
      menuBtn.setAttribute("aria-expanded", open ? "true" : "false");
      if (open) {
        requestAnimationFrame(() => {
          const cur = sidebar.querySelector(".nav-link.active");
          moveIndicator(navIndicator, sidebar, cur, true);
        });
      }
    });

    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && sidebar.classList.contains("open")) {
        sidebar.classList.remove("open");
        menuBtn.setAttribute("aria-expanded", "false");
        menuBtn.focus();
      }
    });

    document.addEventListener("click", (e) => {
      if (
        sidebar.classList.contains("open") &&
        !sidebar.contains(e.target) &&
        !menuBtn.contains(e.target)
      ) {
        sidebar.classList.remove("open");
        menuBtn.setAttribute("aria-expanded", "false");
      }
    });
  }

  // Add Copy buttons to every code block
  document.querySelectorAll("main.doc pre").forEach((pre) => {
    const code = pre.querySelector("code");
    if (!code) return;
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "copy-btn";
    btn.textContent = "Copy";
    btn.setAttribute("aria-label", "Copy code snippet");
    btn.addEventListener("click", async () => {
      const text = code.textContent || "";
      try {
        await navigator.clipboard.writeText(text);
        btn.textContent = "Copied";
        btn.classList.add("copied");
        setTimeout(() => {
          btn.textContent = "Copy";
          btn.classList.remove("copied");
        }, 1600);
      } catch {
        btn.textContent = "Failed";
        setTimeout(() => (btn.textContent = "Copy"), 1400);
      }
    });
    pre.appendChild(btn);
  });

  // Sync on hashchange, resize, load, and scroll
  function initActive() {
    const initialHash = window.location.hash.replace(/^#/, "");
    if (initialHash && sectionById.has(initialHash)) {
      setActiveSection(initialHash, true);
    } else {
      detectActiveSection();
      if (!activeHash) setActiveSection("", true);
    }
    updateProgress();
  }

  window.addEventListener("scroll", onScroll, { passive: true });
  window.addEventListener("hashchange", () => {
    const h = window.location.hash.replace(/^#/, "");
    setActiveSection(sectionById.has(h) ? h : "", false);
  });
  window.addEventListener("resize", () => {
    const curNav = sidebar ? sidebar.querySelector(".nav-link.active") : null;
    const curToc = toc ? toc.querySelector("a.active") : null;
    moveIndicator(navIndicator, sidebar, curNav, true);
    moveIndicator(tocIndicator, toc, curToc, true);
    updateProgress();
  });

  // Mark document as enhanced so CSS enables smooth sliding indicator mode
  document.documentElement.classList.add("js-docs");
  initActive();
  window.addEventListener("load", initActive);
})();
