import { useSyncExternalStore } from "react";

const QUERY = "(prefers-reduced-motion: no-preference)";

// matchMedia is missing in some environments (jsdom in tests, very old browsers):
// without it we cannot know the user's preference, so we do not animate.
function getQueryList() {
  return typeof window !== "undefined" && typeof window.matchMedia === "function"
    ? window.matchMedia(QUERY)
    : null;
}

function subscribe(onChange) {
  const list = getQueryList();
  if (!list) return () => {};
  if (list.addEventListener) {
    list.addEventListener("change", onChange);
    return () => list.removeEventListener("change", onChange);
  }
  list.addListener(onChange);
  return () => list.removeListener(onChange);
}

const getSnapshot = () => getQueryList()?.matches ?? false;
const getServerSnapshot = () => false;

/** True only when the browser says motion is welcome (no "reduce motion" setting). */
export default function useMotionOK() {
  return useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot);
}
