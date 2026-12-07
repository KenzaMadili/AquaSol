import cx from "./cx";

function clampPercent(value) {
  const number = Number(value);
  return Number.isFinite(number) ? Math.min(100, Math.max(0, number)) : 0;
}

/**
 * Thin bar that fills once on display (CSS only, so it costs nothing in tests).
 * label: exposes it as role="meter" with the real value; without label it is decorative.
 * threshold: optional mark, in percent. tone: palm | water | sun | warning | danger | glass.
 */
function ProgressBar({ value, max = 100, label, threshold, tone = "palm", size, className, ...rest }) {
  const percent = clampPercent((Number(value) / max) * 100);
  const a11y = label
    ? { role: "meter", "aria-label": label, "aria-valuemin": 0, "aria-valuemax": max, "aria-valuenow": Number(value) }
    : { "aria-hidden": true };
  const hasThreshold = threshold !== null && threshold !== undefined && Number.isFinite(Number(threshold));

  return (
    <div className={cx("ui-progress", `ui-progress--${tone}`, size && `ui-progress--${size}`, className)} {...a11y} {...rest}>
      <span className="ui-progress__track">
        <span className="ui-progress__fill" style={{ "--p": percent / 100 }} />
      </span>
      {hasThreshold && <span className="ui-progress__mark" style={{ left: `${clampPercent(threshold)}%` }} />}
    </div>
  );
}

export default ProgressBar;
