import { Fragment, useEffect, useLayoutEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router";
import { Bell, ChevronRight, LogOut, Menu, PanelLeftClose, PanelLeftOpen, X } from "lucide-react";
import { clearSession, getEmail, getRole } from "../services/auth";
import BrandMark from "./BrandMark";
import QuickJump from "./QuickJump";
import { pageForPath, pagesForRole } from "./navigation";
import cx from "./ui/cx";
import ThemeToggle from "./ThemeToggle";
import "./AppLayout.css";

const COLLAPSED_KEY = "aquasol.sidebar.collapsed";

// Sidebar preference for this browser only; without storage it simply resets on reload.
function readCollapsed() {
  try {
    return localStorage.getItem(COLLAPSED_KEY) === "1";
  } catch {
    return false;
  }
}

function AppLayout() {
  const navigate = useNavigate();
  const location = useLocation();
  const role = getRole();
  const pages = pagesForRole(role);
  const isFarmer = role === "AGRICULTEUR";
  const email = getEmail();
  const current = pageForPath(pages, location.pathname);
  const onDetailPage = Boolean(current && location.pathname !== current.to);

  const [menuOpen, setMenuOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(readCollapsed);
  const [indicator, setIndicator] = useState(null);
  const navRef = useRef(null);
  const menuButtonRef = useRef(null);
  const closeButtonRef = useRef(null);

  const handleLogout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  function toggleCollapsed() {
    const next = !collapsed;
    setCollapsed(next);
    try {
      localStorage.setItem(COLLAPSED_KEY, next ? "1" : "0");
    } catch {
      // Storage unavailable: the choice lasts for this visit only.
    }
  }

  function closeMenu({ returnFocus = false } = {}) {
    setMenuOpen(false);
    if (returnFocus) menuButtonRef.current?.focus();
  }

  // The lime pill glides to the active link: measured after layout, and again when sizes change.
  useLayoutEffect(() => {
    const nav = navRef.current;
    if (!nav) return undefined;
    const measure = () => {
      const active = nav.querySelector("a.active");
      setIndicator((previous) =>
        active ? { top: active.offsetTop, height: active.offsetHeight, glide: previous !== null } : null,
      );
    };
    measure();
    if (typeof ResizeObserver !== "function") return undefined;
    const observer = new ResizeObserver(measure);
    observer.observe(nav);
    return () => observer.disconnect();
  }, [location.pathname, collapsed]);

  // Mobile menu: focus the close button when it opens, close it with Escape.
  useEffect(() => {
    if (!menuOpen) return undefined;
    closeButtonRef.current?.focus();
    const closeOnEscape = (event) => {
      if (event.key === "Escape") closeMenu({ returnFocus: true });
    };
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [menuOpen]);

  return (
    <div className={cx("app-shell", menuOpen && "is-menu-open", collapsed && "is-collapsed")}>
      <a className="skip-link" href="#app-content">Skip to content</a>

      <aside className="app-sidebar" id="app-sidebar">
        <div className="app-sidebar-panel">
          <div className="app-brand">
            <BrandMark />
            <span className="app-brand-name">Aqua<span>Sol</span></span>
            <button ref={closeButtonRef} type="button" className="app-drawer-close" aria-label="Close menu" onClick={() => closeMenu({ returnFocus: true })}>
              <X size={20} aria-hidden="true" />
            </button>
          </div>

          <nav ref={navRef} className={cx("app-nav", indicator && "has-indicator")} aria-label="Main navigation">
            {indicator && (
              <span
                className={cx("app-nav-indicator", indicator.glide && "is-gliding")}
                style={{ transform: `translateY(${indicator.top}px)`, height: indicator.height }}
                aria-hidden="true"
              />
            )}
            <ul>
              {pages.map((page, index) => {
                const Icon = page.icon;
                const newGroup = index > 0 && pages[index - 1].group !== page.group;
                return (
                  <Fragment key={page.to}>
                    {newGroup && <li className="app-nav-divider" aria-hidden="true" />}
                    <li>
                      <NavLink to={page.to} className="app-nav-link" data-label={page.label} onClick={() => setMenuOpen(false)}>
                        <Icon size={20} strokeWidth={1.9} aria-hidden="true" />
                        <span className="app-nav-label">{page.label}</span>
                      </NavLink>
                    </li>
                  </Fragment>
                );
              })}
            </ul>
          </nav>

          <div className="app-sidebar-footer">
            <button
              type="button"
              className="app-sidebar-button app-collapse-button"
              data-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
              aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
              aria-pressed={collapsed}
              onClick={toggleCollapsed}
            >
              {collapsed ? <PanelLeftOpen size={20} strokeWidth={1.9} aria-hidden="true" /> : <PanelLeftClose size={20} strokeWidth={1.9} aria-hidden="true" />}
              <span className="app-nav-label" aria-hidden="true">Collapse</span>
            </button>
            <button type="button" className="app-sidebar-button app-logout" data-label="Log out" onClick={handleLogout}>
              <LogOut size={20} strokeWidth={1.9} aria-hidden="true" />
              <span className="app-nav-label">Log out</span>
            </button>
          </div>
        </div>
      </aside>

      <div className="app-backdrop" aria-hidden="true" onClick={() => closeMenu()} />

      <div className="app-main">
        <header className="app-topbar">
          <button
            ref={menuButtonRef}
            type="button"
            className="app-menu-button"
            aria-label="Open menu"
            aria-expanded={menuOpen}
            aria-controls="app-sidebar"
            onClick={() => setMenuOpen(true)}
          >
            <Menu size={20} aria-hidden="true" />
          </button>

          <nav className="app-crumbs" aria-label="Breadcrumb">
            <span className="app-crumbs-home">AquaSol</span>
            {current && (
              <>
                <ChevronRight size={14} aria-hidden="true" />
                {onDetailPage ? <Link to={current.to}>{current.label}</Link> : <span aria-current="page">{current.label}</span>}
              </>
            )}
            {onDetailPage && current.detailLabel && (
              <>
                <ChevronRight size={14} aria-hidden="true" />
                <span aria-current="page">{current.detailLabel}</span>
              </>
            )}
          </nav>

          <div className="app-topbar-actions">
            <QuickJump pages={pages} onNavigate={() => setMenuOpen(false)} />
            <ThemeToggle className="app-icon-link app-theme-toggle" />
            {isFarmer && (
              <Link to="/alerts" className="app-icon-link" aria-label="Alerts">
                <Bell size={19} strokeWidth={1.9} aria-hidden="true" />
              </Link>
            )}
            <Link to="/profile" className="app-profile-link" aria-label={email ? `My profile (${email})` : "My profile"}>
              <span className="app-avatar" aria-hidden="true">{email ? email[0].toUpperCase() : "?"}</span>
              {email && <span className="app-profile-email">{email}</span>}
            </Link>
          </div>
        </header>

        <div className="app-content" id="app-content" tabIndex={-1}>
          <Outlet />
        </div>
      </div>
    </div>
  );
}

export default AppLayout;
