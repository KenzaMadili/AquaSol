import { useEffect, useRef, useState } from "react";
import GlassTank from "../ui/GlassTank";
import useMotionOK from "../ui/useMotionOK";
import { formatMeasure } from "../../utils/measure";
import { weatherKind } from "../../utils/weather";
import "./FarmScene.css";

/*
 * A small 3D model of the farm, drawn with CSS transforms only (no library).
 * Everything comes from data the dashboard already loaded:
 *   parcels (soil status per parcel), the tank level, solar power, running irrigations, the weather.
 * A missing piece of data simply leaves that object out. The scene is decorative for screen
 * readers (aria-hidden): the same facts are written in the cards below.
 */

const SLAB_W = 320;
const SLAB_H = 230;
const PAD = 14;
const GAP = 12;
const MAX_PARCELS = 8;
const CROPS = [
  ["#8bb04c", "#76993f"],
  ["#2f8f55", "#237a47"],
  ["#5fa34a", "#4e8e3d"],
];
const DROPS = [[20, 0], [14, 14], [0, 20], [-14, 14], [-20, 0], [-14, -14], [0, -20], [14, -14]];

function sceneParcels(dashboard, soil) {
  if (soil.loaded && !soil.error && soil.parcels.length > 0) {
    return soil.parcels.map((parcel) => ({
      id: parcel.parcelId,
      name: parcel.parcelName || `#${parcel.parcelId}`,
      status: parcel.status,
      moisture: parcel.moisturePercent,
    }));
  }
  const list = dashboard?.farmSummary?.parcels?.data;
  return Array.isArray(list) ? list.map((parcel) => ({ id: parcel.id, name: parcel.name || `#${parcel.id}`, status: "UNKNOWN", moisture: null })) : [];
}

// Cells of the slab: parcels in reading order, and the "yard" (tank + panels) in the far corner.
function layout(count, withYard) {
  const cells = Math.max(1, count + (withYard ? 1 : 0));
  const cols = cells <= 4 ? Math.min(2, cells) : 3;
  const rows = Math.ceil(cells / cols);
  const w = (SLAB_W - 2 * PAD - (cols - 1) * GAP) / cols;
  const h = (SLAB_H - 2 * PAD - (rows - 1) * GAP) / rows;
  const boxes = [];
  for (let row = 0; row < rows; row += 1) {
    for (let col = 0; col < cols; col += 1) boxes.push({ x: PAD + col * (w + GAP), y: PAD + row * (h + GAP), w, h, row, col });
  }
  const yardIndex = withYard ? cols - 1 : -1; // top-right: the corner farthest from the viewer
  const yard = withYard ? boxes[yardIndex] : null;
  const parcels = boxes.filter((_, index) => index !== yardIndex).slice(0, count);
  return { cols, rows, w, h, yard, parcels };
}

function useTilt() {
  const motionOK = useMotionOK();
  const [tilt, setTilt] = useState({ x: 0, y: 0 });
  const frame = useRef({ id: 0 });
  const finePointer = typeof window !== "undefined" && typeof window.matchMedia === "function" && window.matchMedia("(hover: hover) and (pointer: fine)").matches;
  const enabled = motionOK && finePointer;

  useEffect(() => {
    const handle = frame.current;
    return () => cancelAnimationFrame(handle.id);
  }, []);

  if (!enabled) return { tilt, handlers: {} };
  return {
    tilt,
    handlers: {
      onPointerMove: (event) => {
        const box = event.currentTarget.getBoundingClientRect();
        const x = ((event.clientX - box.left) / box.width - 0.5) * 2;
        const y = ((event.clientY - box.top) / box.height - 0.5) * 2;
        cancelAnimationFrame(frame.current.id);
        frame.current.id = requestAnimationFrame(() => setTilt({ x, y }));
      },
      onPointerLeave: () => {
        cancelAnimationFrame(frame.current.id);
        setTilt({ x: 0, y: 0 });
      },
    },
  };
}

// A label that always faces the viewer, floating `lift` px above a point of the ground.
function SceneLabel({ x, y, lift, tone = "plain", children }) {
  return (
    <span className="scene-anchor" style={{ left: x, top: y, transform: `translateZ(${lift}px)` }}>
      <span className="scene-pin" style={{ height: lift }} />
      <span className={`scene-label scene-label--${tone}`}>{children}</span>
    </span>
  );
}

function Tank({ x, y, level, critical }) {
  return (
    <span className="scene-anchor" style={{ left: x, top: y }}>
      <span className="scene-shadow scene-shadow--round" />
      <span className="scene-sprite scene-tank">
        <GlassTank level={level} critical={critical} />
      </span>
    </span>
  );
}

function Panels({ x, y, w, h, count, producing }) {
  const width = count > 1 ? w / 2 - 4 : w;
  return (
    <>
      {Array.from({ length: count }, (_, index) => {
        const left = x + index * (width + 8);
        return (
          <span key={index}>
            <span className="scene-flat scene-panel-shadow" style={{ left: left + 4, top: y + 6, width, height: h }} />
            <span className="scene-post" style={{ left: left + 8, top: y + h - 22 }} />
            <span className="scene-post" style={{ left: left + width - 10, top: y + h - 22 }} />
            <span className={`scene-panel ${producing ? "is-producing" : ""}`} style={{ left, top: y, width, height: h }}>
              <span className="scene-glint" />
            </span>
          </span>
        );
      })}
    </>
  );
}

function FarmScene({ dashboard, soil }) {
  const { tilt, handlers } = useTilt();

  const water = dashboard?.waterSummary?.data;
  const solar = dashboard?.solarSummary?.data;
  const weather = dashboard?.weatherSummary?.data;
  const level = Number(water?.levelPercent);
  const hasTank = Boolean(water) && Number.isFinite(level);
  const power = Number(solar?.currentPower);
  const hasPanels = Boolean(solar) && Number.isFinite(power);
  const producing = hasPanels && power > 0;
  const running = new Set(
    (dashboard?.irrigationSummary?.data?.recentOperations ?? [])
      .filter((operation) => operation.status === "RUNNING")
      .map((operation) => String(operation.parcelId)),
  );
  const parcels = sceneParcels(dashboard, soil).slice(0, MAX_PARCELS);
  const grid = layout(parcels.length, hasTank || hasPanels);
  const kind = weather ? weatherKind(weather.weatherCondition) : null;
  const showSun = producing || (!hasPanels && (kind === "sun" || kind === "partly"));
  const showClouds = ["partly", "cloud", "rain", "storm", "snow", "fog"].includes(kind);
  const showRain = kind === "rain" || kind === "storm" || Number(weather?.precipitation) > 0;
  const flowing = running.size > 0;

  // Labels: the tank, the panels, then the parcels that need attention (at most two).
  const dryLabels = parcels
    .map((parcel, index) => ({ parcel, box: grid.parcels[index] }))
    .filter(({ parcel }) => parcel.status === "DRY")
    .slice(0, 2);
  const irrigating = parcels
    .map((parcel, index) => ({ parcel, box: grid.parcels[index] }))
    .filter(({ parcel }) => running.has(String(parcel.id)));

  const yard = grid.yard;
  const tankAt = yard && (hasPanels ? { x: yard.x + yard.w * 0.26, y: yard.y + yard.h * 0.66 } : { x: yard.x + yard.w / 2, y: yard.y + yard.h * 0.66 });
  const panelBox = yard && hasPanels && {
    w: Math.min(70, yard.w * (hasTank ? 0.5 : 0.75)),
    h: Math.min(44, yard.h * 0.52),
  };
  const panelAt = panelBox && {
    x: hasTank ? yard.x + yard.w - panelBox.w - 8 : yard.x + (yard.w - panelBox.w) / 2,
    y: yard.y + 10,
  };

  return (
    <div className="farm-scene" aria-hidden="true" {...handlers}>
      <div className="scene-sky">
        {showSun && <span className={`scene-sun ${producing ? "is-strong" : ""}`}><span className="scene-sun-rays" /></span>}
        {kind === "moon" && !showSun && <span className="scene-moon" />}
        {showClouds && (
          <>
            <span className="scene-cloud scene-cloud--a" />
            <span className="scene-cloud scene-cloud--b" />
          </>
        )}
        {showRain && <span className="scene-rain" />}
        <span className="scene-lagoon" />
      </div>

      <div className="scene-stage">
        <div className="scene-world" style={{ "--tilt-x": tilt.x, "--tilt-y": tilt.y }}>
          <span className="scene-top" />
          <span className="scene-side scene-side--front" />
          <span className="scene-side scene-side--left" />

          {/* Seguias between the plots: the water runs while an irrigation is running. */}
          {Array.from({ length: grid.cols - 1 }, (_, index) => (
            <span
              key={`v${index}`}
              className={`scene-flat scene-canal ${flowing ? "is-flowing" : ""}`}
              style={{ left: PAD + (index + 1) * grid.w + index * GAP + 2, top: PAD, width: GAP - 4, height: SLAB_H - 2 * PAD }}
            />
          ))}
          {Array.from({ length: grid.rows - 1 }, (_, index) => (
            <span
              key={`h${index}`}
              className={`scene-flat scene-canal scene-canal--h ${flowing ? "is-flowing" : ""}`}
              style={{ left: PAD, top: PAD + (index + 1) * grid.h + index * GAP + 2, width: SLAB_W - 2 * PAD, height: GAP - 4 }}
            />
          ))}

          {parcels.map((parcel, index) => {
            const box = grid.parcels[index];
            const [light, dark] = CROPS[index % CROPS.length];
            const kindClass = parcel.status === "DRY" ? "is-dry" : parcel.status === "OK" ? "is-crop" : "is-bare";
            return (
              <span
                key={parcel.id}
                className={`scene-flat scene-parcel ${kindClass} ${running.has(String(parcel.id)) ? "is-wet" : ""}`}
                style={{ left: box.x, top: box.y, width: box.w, height: box.h, "--crop-a": light, "--crop-b": dark }}
              >
                {parcel.status === "DRY" && <span className="scene-thirst" />}
              </span>
            );
          })}

          {yard && <span className="scene-flat scene-yard" style={{ left: yard.x, top: yard.y, width: yard.w, height: yard.h }} />}

          {irrigating.map(({ parcel, box }) => (
            <span key={`rain-${parcel.id}`} className="scene-anchor scene-sprinkler" style={{ left: box.x + box.w / 2, top: box.y + box.h / 2 }}>
              <span className="scene-ripple" />
              <span className="scene-ripple scene-ripple--late" />
              {DROPS.map(([dx, dy], drop) => (
                <span key={drop} className="scene-drop" style={{ "--dx": `${dx}px`, "--dy": `${dy}px`, animationDelay: `${drop * 0.2}s` }} />
              ))}
            </span>
          ))}

          {panelAt && <Panels x={panelAt.x} y={panelAt.y} w={panelBox.w} h={panelBox.h} count={Math.min(2, Math.max(1, Number(solar.installationCount) || 1))} producing={producing} />}
          {tankAt && hasTank && <Tank x={tankAt.x} y={tankAt.y} level={level} critical={water.belowCriticalLevel === true} />}

          {tankAt && hasTank && (
            <SceneLabel x={tankAt.x} y={tankAt.y} lift={104} tone={water.belowCriticalLevel === true ? "danger" : "water"}>
              <span>{formatMeasure(level)}</span><span className="scene-unit">%</span>
            </SceneLabel>
          )}
          {panelAt && (
            <SceneLabel x={panelAt.x + panelBox.w} y={panelAt.y + panelBox.h} lift={30} tone={producing ? "sun" : "plain"}>
              <span>{formatMeasure(power)}</span><span className="scene-unit">{solar.powerUnit}</span>
            </SceneLabel>
          )}
          {dryLabels.map(({ parcel, box }) => (
            <SceneLabel key={`dry-${parcel.id}`} x={box.x + box.w / 2} y={box.y + box.h / 2} lift={40} tone="dry">
              <span>{parcel.name}</span>
              {Number.isFinite(Number(parcel.moisture)) && <><span className="scene-sep">·</span><span>{parcel.moisture}</span><span className="scene-unit">%</span></>}
            </SceneLabel>
          ))}
          {irrigating
            .filter(({ parcel }) => parcel.status !== "DRY")
            .slice(0, 1)
            .map(({ parcel, box }) => (
              <SceneLabel key={`wet-${parcel.id}`} x={box.x + box.w / 2} y={box.y + box.h / 2} lift={44} tone="water">
                <span>{parcel.name}</span><span className="scene-sep">·</span><span>irrigating</span>
              </SceneLabel>
            ))}
        </div>
      </div>
    </div>
  );
}

export default FarmScene;
