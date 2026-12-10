import { useEffect, useId, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router";
import { CornerDownLeft, Search } from "lucide-react";
import { searchPages } from "./navigation";

// True when the key press happens while the user is typing somewhere.
function isTyping(target) {
  return target instanceof HTMLElement && (target.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(target.tagName));
}

/**
 * "Jump to a page": a combobox that lists only the pages this user can open
 * (the same list as the navigation). No request to the server.
 * Keyboard: "/" focuses it, arrows move, Enter opens, Escape closes.
 */
function QuickJump({ pages, onNavigate }) {
  const navigate = useNavigate();
  const inputRef = useRef(null);
  const listId = useId();
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const results = useMemo(() => searchPages(pages, query), [pages, query]);
  const activePage = open ? results[Math.min(active, results.length - 1)] : undefined;
  const optionId = (page) => `${listId}-option-${page.to.replaceAll("/", "")}`;

  useEffect(() => {
    const focusOnSlash = (event) => {
      if (event.key !== "/" || event.metaKey || event.ctrlKey || event.altKey || isTyping(event.target)) return;
      event.preventDefault();
      inputRef.current?.focus();
    };
    document.addEventListener("keydown", focusOnSlash);
    return () => document.removeEventListener("keydown", focusOnSlash);
  }, []);

  function go(page) {
    setQuery("");
    setOpen(false);
    inputRef.current?.blur();
    onNavigate?.();
    navigate(page.to);
  }

  function move(step) {
    setOpen(true);
    if (results.length > 0) setActive((index) => (Math.min(index, results.length - 1) + step + results.length) % results.length);
  }

  function handleKeyDown(event) {
    if (event.key === "ArrowDown") {
      event.preventDefault();
      move(1);
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      move(-1);
    } else if (event.key === "Enter" && activePage) {
      event.preventDefault();
      go(activePage);
    } else if (event.key === "Escape") {
      event.preventDefault();
      if (open) setOpen(false);
      else if (query) setQuery("");
      else inputRef.current?.blur();
    }
  }

  return (
    <div className="quick-jump">
      <Search className="quick-jump-icon" size={17} strokeWidth={2} aria-hidden="true" />
      <input
        ref={inputRef}
        type="text"
        role="combobox"
        aria-label="Jump to a page"
        aria-expanded={open && results.length > 0}
        aria-controls={listId}
        aria-autocomplete="list"
        aria-activedescendant={activePage ? optionId(activePage) : undefined}
        placeholder="Jump to a page…"
        autoComplete="off"
        spellCheck={false}
        value={query}
        onChange={(event) => {
          setQuery(event.target.value);
          setActive(0);
          setOpen(true);
        }}
        onFocus={() => setOpen(true)}
        onBlur={() => setOpen(false)}
        onKeyDown={handleKeyDown}
      />
      <kbd className="quick-jump-key" aria-hidden="true">/</kbd>
      <div className="quick-jump-popover" hidden={!open}>
        <ul id={listId} role="listbox" aria-label="Pages">
          {results.map((page) => {
            const Icon = page.icon;
            const selected = page === activePage;
            return (
              <li
                key={page.to}
                id={optionId(page)}
                role="option"
                aria-selected={selected}
                className={selected ? "is-active" : undefined}
                // Keep the focus in the field so the click lands on the option.
                onMouseDown={(event) => event.preventDefault()}
                onMouseEnter={() => setActive(results.indexOf(page))}
                onClick={() => go(page)}
              >
                <span className="quick-jump-option-icon"><Icon size={17} strokeWidth={2} aria-hidden="true" /></span>
                <span className="quick-jump-option-label">{page.label}</span>
                {selected && <CornerDownLeft className="quick-jump-enter" size={15} aria-hidden="true" />}
              </li>
            );
          })}
        </ul>
        {results.length === 0 && <p className="quick-jump-empty">No page matches “{query.trim()}”.</p>}
      </div>
      <span className="visually-hidden" aria-live="polite">
        {open && query ? `${results.length} page${results.length === 1 ? "" : "s"} found` : ""}
      </span>
    </div>
  );
}

export default QuickJump;
