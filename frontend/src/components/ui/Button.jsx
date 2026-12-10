import cx from "./cx";

/**
 * Button with the shared look.
 * variant: primary | secondary | ghost | danger | danger-outline | inverse | glass. size: md | sm.
 * type defaults to "button" so it never submits a form by accident.
 * loading: disables the button and spins its leading icon.
 */
function Button({ variant = "primary", size = "md", icon, iconRight, loading = false, type = "button", disabled, className, children, ref, ...rest }) {
  return (
    <button
      ref={ref}
      type={type}
      className={cx("ui-button", `ui-button--${variant}`, size === "sm" && "ui-button--sm", loading && "is-loading", className)}
      disabled={disabled || loading}
      {...rest}
    >
      {icon}
      {children}
      {iconRight}
    </button>
  );
}

export default Button;
