import cx from "./cx";

/**
 * White surface with the shared radius and shadow. `as` keeps the right element
 * (article, section, div…); every other prop (aria-label, id…) is passed through.
 * interactive: lifts slightly on hover (pointer devices only).
 */
function Card({ as: Tag = "section", tone, interactive = false, className, children, ...rest }) {
  return (
    <Tag
      className={cx("ui-card", tone && `ui-card--${tone}`, interactive && "ui-card--interactive", className)}
      {...rest}
    >
      {children}
    </Tag>
  );
}

export default Card;
