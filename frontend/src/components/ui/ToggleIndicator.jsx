import cx from "./cx";

/**
 * Display-only switch shown next to a text status (never alone, never clickable,
 * hidden from screen readers because the text already says the state).
 */
function ToggleIndicator({ on = false, pending = false, className }) {
  return (
    <span className={cx("ui-toggle", on && "is-on", pending && "is-pending", className)} aria-hidden="true">
      <span className="ui-toggle__knob" />
    </span>
  );
}

export default ToggleIndicator;
