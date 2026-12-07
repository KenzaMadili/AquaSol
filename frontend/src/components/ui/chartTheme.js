// Shared look for Recharts tooltips: a card with the app's radius and shadow.
// Colours come from the theme tokens, so tooltips follow the light/dark theme.
export const chartTooltipProps = {
  contentStyle: {
    backgroundColor: "var(--color-surface)",
    border: "1px solid var(--color-border)",
    borderRadius: 14,
    boxShadow: "var(--shadow-pop)",
    padding: "8px 12px",
    fontSize: 13,
  },
  labelStyle: { color: "var(--color-muted)", marginBottom: 2 },
  itemStyle: { color: "var(--color-text)", fontWeight: 600 },
  cursor: { stroke: "#c9c2b2", strokeDasharray: "3 3" },
};
