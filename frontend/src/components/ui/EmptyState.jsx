import cx from "./cx";

/**
 * Says what is missing and what to do next. headingLevel keeps the page outline correct.
 */
function EmptyState({ title, icon, action, headingLevel = 2, as: Tag = "section", className, children }) {
  const Heading = `h${headingLevel}`;
  return (
    <Tag className={cx("ui-empty", className)}>
      {icon && <span className="ui-empty__icon" aria-hidden="true">{icon}</span>}
      <Heading className="ui-empty__title">{title}</Heading>
      {children && <div className="ui-empty__text">{children}</div>}
      {action && <div className="ui-empty__action">{action}</div>}
    </Tag>
  );
}

export default EmptyState;
