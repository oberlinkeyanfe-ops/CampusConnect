export function LogoMark({ size = 36 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" role="img" aria-label="CampusConnect">
      <rect width="64" height="64" rx="6" fill="#0d2a4d" />
      <path d="M44.6 19.4 A18 18 0 1 0 44.6 44.6" fill="none" stroke="#fff" strokeWidth="5" strokeLinecap="butt" />
      <rect x="38.4" y="13.2" width="12.4" height="12.4" fill="#0d2a4d" />
      <rect x="41.2" y="16" width="6.8" height="6.8" fill="#fff" />
      <rect x="24" y="34" width="4.6" height="10" fill="#8fb0d6" opacity="0.55" />
      <rect x="30.7" y="28.6" width="4.6" height="15.4" fill="#8fb0d6" opacity="0.8" />
      <rect x="37.4" y="23.2" width="4.6" height="20.8" fill="#8fb0d6" />
    </svg>
  );
}

export default function Logo({ size = 36, light = false, subtitle = 'Service Étudiant' }) {
  return (
    <div className={`logo ${light ? 'logo--light' : ''}`}>
      <LogoMark size={size} />
      <div className="logo__text">
        <span className="logo__name">Campus<strong>Connect</strong></span>
        {subtitle && <span className="logo__subtitle">{subtitle}</span>}
      </div>
    </div>
  );
}
