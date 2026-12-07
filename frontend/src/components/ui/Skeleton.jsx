import cx from "./cx";

/** One shimmering placeholder bar. Decorative: hidden from screen readers. */
export function Skeleton({ width = "100%", height = 14, radius, className }) {
  return (
    <span
      className={cx("ui-skeleton", className)}
      style={{ width, height, borderRadius: radius }}
      aria-hidden="true"
    />
  );
}

/**
 * Placeholder shown while data loads. The label stays in the page for screen readers
 * but is hidden visually. No live role on purpose: pages already announce their own
 * status and errors, and two live regions would compete.
 */
export function SkeletonBlock({ label = "Loading...", role, lines = 3, className, children }) {
  return (
    <div className={cx("ui-skeleton-block", className)} aria-busy="true">
      <span className="visually-hidden" role={role}>{label}</span>
      {children ?? Array.from({ length: lines }, (_, index) => <Skeleton key={index} width={`${92 - index * 17}%`} />)}
    </div>
  );
}

/**
 * Page-level placeholder: card shapes laid out like the content that is loading.
 * `role` keeps the live role a page already had on its loading text ("status").
 * Variants: cards (grid), tiles (row of small figures), rows (list), stack (full-width panels).
 */
export function SkeletonCards({ label, role, count = 3, variant = "cards", className }) {
  return (
    <SkeletonBlock label={label} role={role} className={cx("ui-skeleton-cards", `ui-skeleton-cards--${variant}`, className)}>
      {Array.from({ length: count }, (_, index) => (
        <div key={index} className="ui-skeleton-card" aria-hidden="true">
          {variant === "rows" ? (
            <>
              <Skeleton width={36} height={36} radius={12} />
              <span className="ui-skeleton-card__lines">
                <Skeleton width={`${70 - (index % 3) * 12}%`} height={12} />
                <Skeleton width="34%" height={10} />
              </span>
            </>
          ) : (
            <>
              <Skeleton width="36%" height={12} />
              <Skeleton width={variant === "tiles" ? "70%" : "48%"} height={variant === "tiles" ? 28 : 34} radius={10} />
              {variant !== "tiles" && <Skeleton width="88%" height={10} />}
              {variant !== "tiles" && <Skeleton width={`${72 - (index % 2) * 18}%`} height={10} />}
            </>
          )}
        </div>
      ))}
    </SkeletonBlock>
  );
}
