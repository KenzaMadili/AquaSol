// AquaSol mark: a drop of water inside the ring of the sun. Decorative: the name is written next to it.
function BrandMark({ size = 38, className = "" }) {
  return (
    <span className={`brand-mark ${className}`.trim()} style={{ width: size, height: size }} aria-hidden="true">
      <svg viewBox="0 0 24 24" width={Math.round(size * 0.58)} height={Math.round(size * 0.58)} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 6.8s3.4 3.7 3.4 6.2a3.4 3.4 0 0 1-6.8 0c0-2.5 3.4-6.2 3.4-6.2z" fill="currentColor" stroke="none" />
      </svg>
    </span>
  );
}

export default BrandMark;
