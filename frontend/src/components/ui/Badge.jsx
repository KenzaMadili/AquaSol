import cx from "./cx";

/**
 * Small pill for a status or a count. The text always carries the meaning;
 * the colour only supports it. tone: neutral | success | warning | danger | info | scheduled.
 * live: the dot pulses (only for something happening right now).
 */
export function Badge({ tone = "neutral", dot = false, live = false, className, children, ...rest }) {
  return (
    <span className={cx("ui-badge", `ui-badge--${tone}`, className)} {...rest}>
      {(dot || live) && <span className={cx("ui-badge__dot", live && "ui-pulse")} aria-hidden="true" />}
      {children}
    </span>
  );
}

/** Pulsing dot that says data is up to date; screen readers read its label. */
export function LiveDot({ label = "Up to date", tone, className }) {
  return (
    <span
      className={cx("ui-live-dot", tone && `ui-live-dot--${tone}`, className)}
      role="img"
      aria-label={label}
      title={label}
    />
  );
}
