import { useEffect } from 'react';
import Icon from './Icon.jsx';
import { status as statusOf } from '../lib/format.js';

export function Button({ variant = 'primary', icon, children, loading, className = '', ...props }) {
  return (
    <button className={`btn btn--${variant} ${className}`} disabled={loading || props.disabled} {...props}>
      {loading ? <span className="spinner spinner--sm" /> : icon && <Icon name={icon} size={16} />}
      {children && <span>{children}</span>}
    </button>
  );
}

export function Badge({ tone = 'neutral', children }) {
  return <span className={`badge badge--${tone}`}>{children}</span>;
}

export function StatusBadge({ value }) {
  const s = statusOf(value);
  return <Badge tone={s.tone}>{s.label}</Badge>;
}

export function Card({ title, subtitle, actions, children, className = '', padded = true }) {
  return (
    <section className={`card ${className}`}>
      {(title || actions) && (
        <header className="card__header">
          <div>
            {title && <h2 className="card__title">{title}</h2>}
            {subtitle && <p className="card__subtitle">{subtitle}</p>}
          </div>
          {actions && <div className="card__actions">{actions}</div>}
        </header>
      )}
      <div className={padded ? 'card__body' : ''}>{children}</div>
    </section>
  );
}

export function PageHeader({ title, description, actions, back }) {
  return (
    <div className="page-header">
      <div>
        {back}
        <h1>{title}</h1>
        {description && <p>{description}</p>}
      </div>
      {actions && <div className="page-header__actions">{actions}</div>}
    </div>
  );
}

export function Spinner({ label = 'Chargement' }) {
  return (
    <div className="loading" role="status">
      <span className="spinner" />
      <span>{label}…</span>
    </div>
  );
}

export function Alert({ tone = 'error', title, children }) {
  return (
    <div className={`alert alert--${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon name={tone === 'error' || tone === 'warning' ? 'alert' : 'info'} />
      <div>
        {title && <strong>{title}</strong>}
        {children && <div>{children}</div>}
      </div>
    </div>
  );
}

export function EmptyState({ icon = 'info', title, children }) {
  return (
    <div className="empty">
      <div className="empty__icon"><Icon name={icon} size={22} /></div>
      <strong>{title}</strong>
      {children && <p>{children}</p>}
    </div>
  );
}

export function Field({ label, error, hint, required, children, className = '' }) {
  return (
    <label className={`field ${error ? 'field--error' : ''} ${className}`}>
      <span className="field__label">{label}{required && <em aria-hidden="true"> *</em>}</span>
      {children}
      {error ? <span className="field__error">{error}</span> : hint && <span className="field__hint">{hint}</span>}
    </label>
  );
}

export function Modal({ title, onClose, children, footer, wide }) {
  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose();
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="modal" role="dialog" aria-modal="true" aria-label={title} onMouseDown={onClose}>
      <div className={`modal__panel ${wide ? 'modal__panel--wide' : ''}`} onMouseDown={(e) => e.stopPropagation()}>
        <header className="modal__header">
          <h2>{title}</h2>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><path d="M6 6l12 12M18 6 6 18" /></svg>
          </button>
        </header>
        <div className="modal__body">{children}</div>
        {footer && <footer className="modal__footer">{footer}</footer>}
      </div>
    </div>
  );
}

export function Pagination({ page, totalPages, totalElements, size, onChange }) {
  if (totalElements === 0) return null;
  const from = page * size + 1;
  const to = Math.min((page + 1) * size, totalElements);
  return (
    <div className="pagination">
      <span>{from}–{to} sur {totalElements}</span>
      <div>
        <button className="icon-btn" disabled={page === 0} onClick={() => onChange(page - 1)} aria-label="Page précédente">
          <Icon name="back" />
        </button>
        <span className="pagination__page">Page {page + 1} / {Math.max(totalPages, 1)}</span>
        <button className="icon-btn" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)} aria-label="Page suivante">
          <Icon name="next" />
        </button>
      </div>
    </div>
  );
}

export function Avatar({ text, size = 40 }) {
  return <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.38 }}>{text}</span>;
}

export function InfoList({ items }) {
  return (
    <dl className="info-list">
      {items.map(([label, value]) => (
        <div key={label}>
          <dt>{label}</dt>
          <dd>{value || '—'}</dd>
        </div>
      ))}
    </dl>
  );
}
