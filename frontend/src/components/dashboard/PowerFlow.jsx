// Sun → panels → farm. The dots only flow while the panels produce (power > 0).
// Decorative: the numbers are written next to it in the card.
function PowerFlow({ producing }) {
  return (
    <svg className={`power-flow ${producing ? "is-producing" : ""}`} viewBox="0 0 300 120" aria-hidden="true" focusable="false">
      <path className="power-flow-line power-flow-line--sun" d="M68 56 C 92 56, 100 56, 120 56" />
      <path className="power-flow-line power-flow-line--farm" d="M180 56 C 204 56, 212 56, 232 56" />
      <circle cx="40" cy="56" r="26" fill="#fcefd5" />
      <circle className="power-flow-sun" cx="40" cy="56" r="10" />
      <path d="M40 35v-4M40 81v-4M19 56h-4M65 56h-4M25 41l-3-3M58 74l-3-3M25 71l-3 3M58 38l-3 3" stroke="#e08a1e" strokeWidth="2.5" strokeLinecap="round" />
      <rect x="122" y="35" width="56" height="42" rx="8" fill="#12303f" />
      <path d="M136 35v42M150 35v42M164 35v42M122 49h56M122 63h56" stroke="#c8f169" strokeOpacity=".45" strokeWidth="1.2" />
      <circle cx="258" cy="56" r="26" fill="#e2f0e6" />
      <path d="M258 70v-12M258 58c0-6-4-10-10-10 0 6 4 10 10 10zM258 61c0-6 4-10 10-10 0 6-4 10-10 10z" fill="none" stroke="#0a5c3b" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
      <text x="40" y="108" textAnchor="middle">Sun</text>
      <text x="150" y="108" textAnchor="middle">Panels</text>
      <text x="258" y="108" textAnchor="middle">Farm</text>
    </svg>
  );
}

export default PowerFlow;
