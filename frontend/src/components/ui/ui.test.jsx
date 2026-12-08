import { createRef } from "react";
import { describe, expect, it, vi } from "vitest";
import { act, render, screen } from "@testing-library/react";
import AnimatedNumber from "./AnimatedNumber";
import { Badge, LiveDot } from "./Badge";
import Button from "./Button";
import EmptyState from "./EmptyState";
import Gauge from "./Gauge";
import PageHeader from "./PageHeader";
import ProgressBar from "./ProgressBar";
import { SkeletonBlock } from "./Skeleton";
import StatPill from "./StatPill";
import ToggleIndicator from "./ToggleIndicator";

// Fake browser preference: "no-preference" matches when motion is allowed.
function allowMotion(allowed) {
  vi.stubGlobal("matchMedia", (query) => ({
    matches: allowed && query.includes("no-preference"),
    media: query,
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
}

describe("AnimatedNumber", () => {
  const percent = (value) => `${value} %`;

  it("shows the final text at once when the browser cannot tell the motion preference", () => {
    render(<p><AnimatedNumber value={77} format={percent} /></p>);
    expect(screen.getByText("77 %")).toBeInTheDocument();
  });

  it("shows the final text at once when the user asks for less motion", () => {
    allowMotion(false);
    render(<p><AnimatedNumber value={4200} format={(value) => `${value} W`} /></p>);
    expect(screen.getByText("4200 W")).toBeInTheDocument();
  });

 it("counts up to exactly the final value when motion is allowed", async () => {
  allowMotion(true);

  let currentTime = 0;
  let frameCallback;

  vi.spyOn(performance, "now").mockImplementation(() => currentTime);

  vi.stubGlobal("requestAnimationFrame", (callback) => {
    frameCallback = callback;
    return 1;
  });

  vi.stubGlobal("cancelAnimationFrame", vi.fn());

  render(
    <p>
      <AnimatedNumber value={18.5} format={percent} duration={120} />
    </p>
  );

  expect(screen.queryByText("18.5 %")).not.toBeInTheDocument();

  await act(async () => {
    currentTime = 120;
    frameCallback(currentTime);
  });

  expect(screen.getByText("18.5 %")).toBeInTheDocument();
});

  it("passes a missing value straight to the formatter", () => {
    render(<p><AnimatedNumber value={null} format={(value) => (value == null ? "—" : value)} /></p>);
    expect(screen.getByText("—")).toBeInTheDocument();
  });
});

describe("ProgressBar", () => {
  it("is a meter with the real value when it has a label", () => {
    render(<ProgressBar value={42} label="Tank filling" threshold={30} />);
    const meter = screen.getByRole("meter", { name: "Tank filling" });
    expect(meter).toHaveAttribute("aria-valuenow", "42");
    expect(meter).toHaveAttribute("aria-valuemax", "100");
  });

  it("is decorative without a label", () => {
    const { container } = render(<ProgressBar value={42} />);
    expect(screen.queryByRole("meter")).not.toBeInTheDocument();
    expect(container.firstChild).toHaveAttribute("aria-hidden", "true");
  });
});

describe("Gauge", () => {
  it("exposes the real percentage and draws its centre content", () => {
    render(<Gauge value={77} label="Tank filling"><p>77 %</p></Gauge>);
    expect(screen.getByRole("meter", { name: "Tank filling" })).toHaveAttribute("aria-valuenow", "77");
    expect(screen.getByText("77 %")).toBeInTheDocument();
  });
});

describe("Badge and LiveDot", () => {
  it("keeps the status as text next to its colour", () => {
    render(<Badge tone="warning" dot>Partial</Badge>);
    expect(screen.getByText("Partial")).toHaveClass("ui-badge", "ui-badge--warning");
  });

  it("names the live dot for screen readers", () => {
    render(<LiveDot />);
    expect(screen.getByRole("img", { name: "Up to date" })).toBeInTheDocument();
  });
});

describe("Button", () => {
  it("never submits a form by default and forwards its ref", () => {
    const ref = createRef();
    render(<Button ref={ref}>Save changes</Button>);
    const button = screen.getByRole("button", { name: "Save changes" });
    expect(button).toHaveAttribute("type", "button");
    expect(ref.current).toBe(button);
  });

  it("is disabled while loading", () => {
    render(<Button loading>Refresh</Button>);
    expect(screen.getByRole("button", { name: "Refresh" })).toBeDisabled();
  });
});

describe("Page structure helpers", () => {
  it("gives the page one h1 inside a named region", () => {
    render(<PageHeader title="Water management" label="Water overview" actions={<button type="button">Refresh</button>} />);
    expect(screen.getByRole("region", { name: "Water overview" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 1, name: "Water management" })).toBeInTheDocument();
  });

  it("explains an empty state with the requested heading level", () => {
    render(<EmptyState title="No farm yet" headingLevel={3}><p>Create a farm first.</p></EmptyState>);
    expect(screen.getByRole("heading", { level: 3, name: "No farm yet" })).toBeInTheDocument();
    expect(screen.getByText("Create a farm first.")).toBeInTheDocument();
  });

  it("keeps the loading label for screen readers without adding a status region", () => {
    render(<SkeletonBlock label="Loading..." />);
    expect(screen.getByText("Loading...")).toHaveClass("visually-hidden");
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("pairs a label and a value in a description list", () => {
    render(<dl><StatPill label="Available" value="6,200 L" /></dl>);
    expect(screen.getByText("Available").tagName).toBe("DT");
    expect(screen.getByText("6,200 L").tagName).toBe("DD");
  });

  it("hides the display-only toggle from screen readers", () => {
    const { container } = render(<ToggleIndicator on />);
    expect(container.firstChild).toHaveAttribute("aria-hidden", "true");
    expect(container.firstChild).toHaveClass("is-on");
  });
});
