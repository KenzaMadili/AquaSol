import cx from "./cx";

/**
 * Page title block: the page's only h1, with optional eyebrow, meta chips and actions.
 * label names the region for screen readers (e.g. "Water overview").
 */
function PageHeader({ title, label, eyebrow, meta, actions, titleId, className, children }) {
  return (
    <section className={cx("ui-page-header", className)} aria-label={label}>
      <div className="ui-page-header__main">
        {eyebrow && <p className="ui-page-header__eyebrow">{eyebrow}</p>}
        <h1 id={titleId}>{title}</h1>
        {meta && <div className="ui-page-header__meta">{meta}</div>}
      </div>
      {actions && <div className="ui-page-header__actions">{actions}</div>}
      {children}
    </section>
  );
}

export default PageHeader;
