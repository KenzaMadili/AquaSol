// Petites icônes en ligne (SVG), décoratives : aria-hidden, le titre de la carte porte le sens.
const common = { width: 20, height: 20, viewBox: "0 0 24 24", fill: "none", stroke: "currentColor", strokeWidth: 2, strokeLinecap: "round", strokeLinejoin: "round", "aria-hidden": true, focusable: false };

export const DropIcon = () => (<svg {...common}><path d="M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z" /></svg>);
export const SunIcon = () => (<svg {...common}><circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></svg>);
export const CloudIcon = () => (<svg {...common}><path d="M7 18h10a4 4 0 0 0 .5-7.97A6 6 0 0 0 6.1 9.5 4.25 4.25 0 0 0 7 18z" /></svg>);
export const SproutIcon = () => (<svg {...common}><path d="M12 20v-8" /><path d="M12 12c0-3.5-2.5-6-6-6 0 3.5 2.5 6 6 6z" /><path d="M12 14c0-3.5 2.5-6 6-6 0 3.5-2.5 6-6 6z" /><path d="M7 20h10" /></svg>);
export const SprinklerIcon = () => (<svg {...common}><path d="M12 21v-7" /><path d="M8 14h8" /><path d="M5 9c1.5-2 4-3.5 7-3.5S17.5 7 19 9" /><path d="M8 11c1-1 2.4-1.6 4-1.6s3 .6 4 1.6" /></svg>);
export const BellIcon = () => (<svg {...common}><path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9" /><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" /></svg>);
export const PinIcon = () => (<svg {...common} width={16} height={16}><path d="M12 21s7-6.2 7-12a7 7 0 0 0-14 0c0 5.8 7 12 7 12z" /><circle cx="12" cy="9" r="2.5" /></svg>);
export const ClockIcon = () => (<svg {...common} width={14} height={14}><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></svg>);
export const RefreshIcon = () => (<svg {...common} width={16} height={16}><path d="M21 12a9 9 0 0 1-15.5 6.3L3 16" /><path d="M3 12a9 9 0 0 1 15.5-6.3L21 8" /><path d="M21 3v5h-5M3 21v-5h5" /></svg>);
export const ArrowIcon = () => (<svg {...common} width={14} height={14}><path d="M5 12h14M13 6l6 6-6 6" /></svg>);
export const CalendarIcon = () => (<svg {...common}><rect x="3" y="5" width="18" height="16" rx="3" /><path d="M16 3v4M8 3v4M3 11h18" /></svg>);
export const ListIcon = () => (<svg {...common}><path d="M9 6h11M9 12h11M9 18h11" /><circle cx="4.5" cy="6" r="1" /><circle cx="4.5" cy="12" r="1" /><circle cx="4.5" cy="18" r="1" /></svg>);
export const ChartIcon = () => (<svg {...common}><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></svg>);
export const BulbIcon = () => (<svg {...common}><path d="M9 18h6M10 21h4" /><path d="M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.2 1 2.1h5c0-.9.4-1.6 1-2.1A6 6 0 0 0 12 3z" /></svg>);
