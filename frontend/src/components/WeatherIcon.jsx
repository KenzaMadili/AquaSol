import { weatherKind } from "../utils/weather";

// Petite icône météo choisie d'après le texte du fournisseur.
const SUN = "#f2a900";
const CLOUD = "#9fb3c8";
const RAIN = "#3d8fd6";

function Sun({ cx = 12, cy = 12, r = 4.5 }) {
  return (
    <g stroke={SUN} strokeWidth="2" strokeLinecap="round">
      <circle cx={cx} cy={cy} r={r} fill={SUN} />
      {[0, 45, 90, 135, 180, 225, 270, 315].map((angle) => {
        const rad = (angle * Math.PI) / 180;
        return <line key={angle} x1={cx + Math.cos(rad) * (r + 2.5)} y1={cy + Math.sin(rad) * (r + 2.5)} x2={cx + Math.cos(rad) * (r + 5)} y2={cy + Math.sin(rad) * (r + 5)} />;
      })}
    </g>
  );
}

const cloudPath = "M7 19h10a4 4 0 0 0 .4-8 5.5 5.5 0 0 0-10.6 1.6A3.2 3.2 0 0 0 7 19z";

function WeatherIcon({ condition, size = 32 }) {
  const kind = weatherKind(condition);
  return (
    <svg className="weather-icon" viewBox="0 0 24 24" width={size} height={size} aria-hidden="true">
      {kind === "sun" && <Sun />}
      {kind === "moon" && <path d="M15.5 3.5a8.5 8.5 0 1 0 5 13.6A7 7 0 0 1 15.5 3.5z" fill="#8fa8c8" />}
      {kind === "partly" && <><Sun cx={9} cy={9} r={3.5} /><path d={cloudPath} fill={CLOUD} transform="translate(2 1)" /></>}
      {kind === "cloud" && <path d={cloudPath} fill={CLOUD} transform="translate(0 -2)" />}
      {kind === "fog" && <g stroke={CLOUD} strokeWidth="2" strokeLinecap="round"><line x1="4" y1="9" x2="20" y2="9" /><line x1="6" y1="13" x2="18" y2="13" /><line x1="4" y1="17" x2="20" y2="17" /></g>}
      {(kind === "rain" || kind === "storm" || kind === "snow") && <path d={cloudPath} fill={CLOUD} transform="translate(0 -5)" />}
      {kind === "rain" && <g stroke={RAIN} strokeWidth="2" strokeLinecap="round"><line x1="8" y1="17" x2="7" y2="21" /><line x1="12" y1="17" x2="11" y2="21" /><line x1="16" y1="17" x2="15" y2="21" /></g>}
      {kind === "storm" && <path d="M12.5 15l-3 4.5h3l-1.5 4 4-5.5h-3l1.5-3z" fill={SUN} />}
      {kind === "snow" && <g fill={RAIN}><circle cx="8" cy="19" r="1.3" /><circle cx="12" cy="21" r="1.3" /><circle cx="16" cy="19" r="1.3" /></g>}
    </svg>
  );
}

export default WeatherIcon;
