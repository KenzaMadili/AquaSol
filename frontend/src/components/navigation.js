import { Bell, CircleUserRound, CloudSun, Droplets, Layers, LayoutDashboard, ShieldCheck, Sprout, Sun } from "lucide-react";
import { SprinklerIcon } from "./dashboard/icons";

/**
 * Pages of the main navigation, in display order (the same order as before the redesign).
 * audience — who sees the link, with the same rules as before:
 *   "farmer" for AGRICULTEUR, "admin" for ADMIN, "everyone" for any signed-in user.
 * group — a thin divider is drawn where the group changes.
 * keywords — extra words understood by the "Jump to a page" field.
 */
export const NAV_PAGES = [
  { to: "/dashboard", label: "Dashboard", icon: LayoutDashboard, audience: "farmer", group: "main", keywords: "home overview summary today" },
  { to: "/farms", label: "My farms", icon: Sprout, audience: "farmer", group: "main", keywords: "farm parcels crops fields area", detailLabel: "Farm details" },
  { to: "/water", label: "Water", icon: Droplets, audience: "farmer", group: "modules", keywords: "tank reservoir pump level consumption refill" },
  { to: "/soil", label: "Soil", icon: Layers, audience: "farmer", group: "modules", keywords: "moisture humidity dry parcels threshold" },
  { to: "/irrigation", label: "Irrigation", icon: SprinklerIcon, audience: "farmer", group: "modules", keywords: "watering schedule recommendations start stop pumps" },
  { to: "/alerts", label: "Alerts", icon: Bell, audience: "farmer", group: "modules", keywords: "notifications warnings critical unread" },
  { to: "/solar", label: "Solar", icon: Sun, audience: "farmer", group: "modules", keywords: "energy panels power battery production installation" },
  { to: "/weather", label: "Weather", icon: CloudSun, audience: "farmer", group: "modules", keywords: "forecast rain temperature wind humidity" },
  { to: "/admin", label: "Administration", icon: ShieldCheck, audience: "admin", group: "account", keywords: "accounts users roles services health" },
  { to: "/profile", label: "My profile", icon: CircleUserRound, audience: "everyone", group: "account", keywords: "account password name email" },
];

/** The pages a role can see: farmer pages for AGRICULTEUR, administration for ADMIN, the profile for all. */
export function pagesForRole(role) {
  const isFarmer = role === "AGRICULTEUR";
  const isAdmin = role === "ADMIN";
  return NAV_PAGES.filter(
    (page) => page.audience === "everyone" || (page.audience === "farmer" && isFarmer) || (page.audience === "admin" && isAdmin),
  );
}

/** The navigation page that contains `pathname` (e.g. /farms/3 belongs to My farms), if any. */
export function pageForPath(pages, pathname) {
  return pages.find((page) => pathname === page.to || pathname.startsWith(`${page.to}/`)) ?? null;
}

/** Pages matching a typed query: label start first, then label anywhere, then keywords. */
export function searchPages(pages, query) {
  const text = query.trim().toLowerCase();
  if (!text) return pages;
  return pages
    .map((page) => {
      const label = page.label.toLowerCase();
      const rank = label.startsWith(text) ? 0 : label.includes(text) ? 1 : page.keywords.includes(text) ? 2 : -1;
      return { page, rank };
    })
    .filter((item) => item.rank >= 0)
    .sort((a, b) => a.rank - b.rank)
    .map((item) => item.page);
}
