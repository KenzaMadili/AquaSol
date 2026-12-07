import cx from "./cx";

/**
 * One label/value pair, to place inside a <dl>.
 * layout: "row" (label left, value right), "pill" (rounded chip), "stack" (label above value).
 */
function StatPill({ label, value, layout = "row", tone, className, valueClassName }) {
  return (
    <div className={cx("ui-stat", `ui-stat--${layout}`, tone && `ui-stat--${tone}`, className)}>
      <dt>{label}</dt>
      <dd className={valueClassName}>{value}</dd>
    </div>
  );
}

export default StatPill;
