// Light or dark theme. The choice saved by the user wins; otherwise the system setting.
// The theme is a data attribute on <html>; index.css switches the tokens from it.
// Purely visual: nothing else in the app reads it.

const STORAGE_KEY = "aquasol.theme";
const listeners = new Set();

function systemQuery() {
  return typeof window !== "undefined" && window.matchMedia ? window.matchMedia("(prefers-color-scheme: dark)") : null;
}

function savedTheme() {
  try {
    const value = localStorage.getItem(STORAGE_KEY);
    return value === "dark" || value === "light" ? value : null;
  } catch {
    return null;
  }
}

function applyTheme(theme) {
  document.documentElement.dataset.theme = theme;
  listeners.forEach((listener) => listener());
}

export function currentTheme() {
  return document.documentElement.dataset.theme === "dark" ? "dark" : "light";
}

export function subscribeTheme(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** Saves the choice and switches, with a short cross-fade where the browser supports it. */
export function setTheme(theme) {
  try {
    localStorage.setItem(STORAGE_KEY, theme);
  } catch {
    // Private browsing: the choice lasts for this visit only.
  }
  const calm = typeof window !== "undefined" && window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
  if (document.startViewTransition && !calm) {
    document.startViewTransition(() => applyTheme(theme));
  } else {
    applyTheme(theme);
  }
}

/** Called once at start-up (main.jsx), before the first render. */
export function initTheme() {
  const query = systemQuery();
  applyTheme(savedTheme() ?? (query?.matches ? "dark" : "light"));
  query?.addEventListener?.("change", (event) => {
    if (!savedTheme()) applyTheme(event.matches ? "dark" : "light");
  });
}
