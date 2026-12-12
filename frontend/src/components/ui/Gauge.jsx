import { useId } from "react";
import useCountUp from "./useCountUp";
import cx from "./cx";

// Half circle of radius 82 centred on (110, 112) in a 220 × 124 drawing.
const R = 82;
const CX = 110;
const CY = 112;
const ARC = `M${CX - R} ${CY} A ${R} ${R} 0 0 1 ${CX + R} ${CY}`;
const LENGTH = Math.PI * R;

/**
 * Half-circle gauge for a percentage (0–100). The arc and its knob count up together.
 * label: exposes the dial as role="meter" with the real value.
 * threshold: optional mark on the outer ring (e.g. the critical level), in percent.
 * children: drawn in the centre, outside the meter (a meter's children are not read aloud).
 */
function Gauge({ value, label, threshold, tone = "water", className, children }) {
  const gradientId = `gauge-${useId().replace(/[^a-zA-Z0-9_-]/g, "")}`;
  const number = Number(value);
  const valid = value !== null && value !== undefined && Number.isFinite(number);
  const target = valid ? Math.min(100, Math.max(0, number)) : 0;
  const shown = useCountUp(target);
  const angle = Math.PI * (shown / 100);
  const mark = Number(threshold);
  const hasMark = threshold !== null && threshold !== undefined && Number.isFinite(mark);
  const markAngle = Math.PI * (Math.min(100, Math.max(0, mark)) / 100);
  const a11y = label
    ? { role: "meter", "aria-label": label, "aria-valuemin": 0, "aria-valuemax": 100, "aria-valuenow": number }
    : {};

  return (
    <div className={cx("ui-gauge", `ui-gauge--${tone}`, className)}>
      <div className="ui-gauge__dial" {...a11y}>
        <svg viewBox="0 0 220 124" aria-hidden="true" focusable="false">
          <defs>
            <linearGradient id={gradientId} x1="0" x2="1" y1="0" y2="0">
              <stop offset="0" stopColor={tone === "danger" ? "#e8a08d" : "#7fdce8"} />
              <stop offset="1" stopColor={tone === "danger" ? "#9e3520" : "#0b6b7b"} />
            </linearGradient>
          </defs>
          <path className="ui-gauge__ticks" d="M12 112 A 98 98 0 0 1 208 112" />
          <path className="ui-gauge__track" d={ARC} />
          {hasMark && (
            <line
              className="ui-gauge__mark"
              x1={CX - 92 * Math.cos(markAngle)}
              y1={CY - 92 * Math.sin(markAngle)}
              x2={CX - 104 * Math.cos(markAngle)}
              y2={CY - 104 * Math.sin(markAngle)}
            />
          )}
          {valid && (
            <>
              <path
                className="ui-gauge__fill"
                d={ARC}
                stroke={`url(#${gradientId})`}
                strokeDasharray={LENGTH}
                strokeDashoffset={LENGTH * (1 - shown / 100)}
              />
              <circle className="ui-gauge__knob" cx={CX - R * Math.cos(angle)} cy={CY - R * Math.sin(angle)} r="9.5" />
            </>
          )}
        </svg>
      </div>
      {children && <div className="ui-gauge__center">{children}</div>}
    </div>
  );
}

export default Gauge;
