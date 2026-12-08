import { useSyncExternalStore } from "react";
import { Moon, Sun } from "lucide-react";
import { currentTheme, setTheme, subscribeTheme } from "./ui/theme";

/** Top-bar switch between the light and dark themes (visual preference only). */
function ThemeToggle({ className }) {
  const theme = useSyncExternalStore(subscribeTheme, currentTheme, () => "light");
  const dark = theme === "dark";

  return (
    <button
      type="button"
      className={className}
      aria-label="Dark theme"
      aria-pressed={dark}
      title={dark ? "Switch to the light theme" : "Switch to the dark theme"}
      onClick={() => setTheme(dark ? "light" : "dark")}
    >
      {dark ? <Moon size={18} /> : <Sun size={18} />}
    </button>
  );
}

export default ThemeToggle;
