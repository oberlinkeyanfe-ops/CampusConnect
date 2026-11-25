/** Bandeau d'accueil des espaces : salutation, contexte et action principale. */
export default function Hero({ eyebrow, title, children, aside, compact }) {
  return (
    <section className={`hero ${compact ? 'hero--compact' : ''}`}>
      <svg className="hero__art" viewBox="0 0 400 240" aria-hidden="true">
        <circle cx="300" cy="120" r="150" fill="none" stroke="currentColor" strokeWidth="1" opacity="0.18" />
        <circle cx="300" cy="120" r="105" fill="none" stroke="currentColor" strokeWidth="1" opacity="0.14" />
        <circle cx="300" cy="120" r="60" fill="none" stroke="currentColor" strokeWidth="1" opacity="0.1" />
        <circle cx="406" cy="28" r="6" fill="#f4b942" opacity="0.9" />
      </svg>
      <div className="hero__inner">
        <div className="hero__text">
          {eyebrow && <span className="hero__eyebrow">{eyebrow}</span>}
          <h1>{title}</h1>
          {children}
        </div>
        {aside && <div className="hero__aside">{aside}</div>}
      </div>
    </section>
  );
}
