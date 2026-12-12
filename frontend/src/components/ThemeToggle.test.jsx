import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it } from "vitest";
import ThemeToggle from "./ThemeToggle";
import { initTheme } from "./ui/theme";

afterEach(() => {
  delete document.documentElement.dataset.theme;
  localStorage.removeItem("aquasol.theme");
});

describe("ThemeToggle", () => {
  it("switches to the dark theme and back, and remembers the choice", async () => {
    const user = userEvent.setup();
    render(<ThemeToggle />);
    const button = screen.getByRole("button", { name: "Dark theme" });
    expect(button).toHaveAttribute("aria-pressed", "false");

    await user.click(button);
    expect(button).toHaveAttribute("aria-pressed", "true");
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(localStorage.getItem("aquasol.theme")).toBe("dark");

    await user.click(button);
    expect(button).toHaveAttribute("aria-pressed", "false");
    expect(document.documentElement.dataset.theme).toBe("light");
  });

  it("starts from the saved choice", () => {
    localStorage.setItem("aquasol.theme", "dark");
    initTheme();
    expect(document.documentElement.dataset.theme).toBe("dark");
  });
});
