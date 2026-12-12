import "./MiniFarm.css";

const MAX_PLOTS = 6;

/**
 * Small floating slab of a farm (CSS 3D, static) for the farm list.
 * Drawn only from what the list already loaded: number of parcels, how many are dry,
 * and the share of the farm area they use. Unknown details → plain tilled soil.
 * Decorative (aria-hidden): the card's text says the same thing.
 */
function MiniFarm({ parcelCount, dryCount, usedShare, variant = "card" }) {
  const count = Number.isFinite(parcelCount) ? Math.min(parcelCount, MAX_PLOTS) : 0;
  const dry = Number.isFinite(dryCount) ? Math.min(dryCount, count) : 0;
  const share = Number.isFinite(usedShare) ? Math.max(0.25, Math.min(1, usedShare)) : 1;
  const plots = Array.from({ length: count }, (_, index) => (index < dry ? "is-dry" : "is-crop"));

  return (
    <div className={`mini-farm mini-farm--${variant}`} aria-hidden="true">
      <div className="mini-farm-world">
        <span className="mini-farm-side mini-farm-side--front" />
        <span className="mini-farm-side mini-farm-side--left" />
        <span className="mini-farm-top">
          {plots.length > 0 && (
            <span className="mini-farm-plots" style={{ width: `${share * 100}%`, "--cols": count > 3 ? 3 : count }}>
              {plots.map((kind, index) => <span key={index} className={`mini-farm-plot ${kind}`} />)}
            </span>
          )}
        </span>
      </div>
    </div>
  );
}

export default MiniFarm;
