import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, query } from '../api/client.js';
import { MATRICULE_PATTERN, fullName, initials, levelLabel } from '../lib/format.js';
import Icon from './Icon.jsx';
import { Avatar } from './ui.jsx';

/**
 * Recherche d'un etudiant par nom, prenom ou matricule.
 * Un matricule complet ouvre directement le dossier ; sinon des suggestions s'affichent au fil de la saisie.
 */
export default function StudentSearch({ large, autoFocus, placeholder = 'Nom, prénom ou matricule (ex. 26CC00004)' }) {
  const navigate = useNavigate();
  const [text, setText] = useState('');
  const [results, setResults] = useState([]);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const [message, setMessage] = useState(null);
  const box = useRef(null);

  useEffect(() => {
    const value = text.trim();
    setMessage(null);
    if (value.length < 2) {
      setResults([]);
      return undefined;
    }
    const timer = setTimeout(() => {
      api.get(`/students${query({ q: value, size: 6 })}`)
        .then((page) => { setResults(page.content); setActive(-1); setOpen(true); })
        .catch(() => setResults([]));
    }, 220);
    return () => clearTimeout(timer);
  }, [text]);

  useEffect(() => {
    const close = (e) => box.current && !box.current.contains(e.target) && setOpen(false);
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, []);

  const openStudent = (student) => {
    setOpen(false);
    setText('');
    navigate(`/etudiants/${student.id}`);
  };

  const submit = async (e) => {
    e.preventDefault();
    const value = text.trim();
    if (active >= 0 && results[active]) return openStudent(results[active]);
    if (MATRICULE_PATTERN.test(value)) {
      try {
        return openStudent(await api.get(`/students/matricule/${value.toUpperCase()}`));
      } catch (err) {
        setMessage(err.status === 404 ? `Aucun étudiant ne porte le matricule ${value.toUpperCase()}.` : err.message);
        return undefined;
      }
    }
    if (value) navigate(`/etudiants?q=${encodeURIComponent(value)}`);
    return undefined;
  };

  const onKey = (e) => {
    if (!open || results.length === 0) return;
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive((a) => Math.min(a + 1, results.length - 1)); }
    if (e.key === 'ArrowUp') { e.preventDefault(); setActive((a) => Math.max(a - 1, -1)); }
    if (e.key === 'Escape') setOpen(false);
  };

  return (
    <form className={`finder ${large ? 'finder--large' : ''}`} onSubmit={submit} ref={box} role="search">
      <Icon name="search" size={large ? 20 : 17} />
      <input
        type="search"
        value={text}
        autoFocus={autoFocus}
        placeholder={placeholder}
        aria-label="Rechercher un étudiant par nom ou matricule"
        onChange={(e) => setText(e.target.value)}
        onFocus={() => results.length && setOpen(true)}
        onKeyDown={onKey}
      />
      {large && <button type="submit" className="btn btn--primary">Rechercher</button>}
      {open && text.trim().length >= 2 && (
        <div className="finder__results">
          {results.length === 0 ? (
            <p className="finder__empty">Aucun étudiant trouvé pour « {text.trim()} ».</p>
          ) : results.map((s, i) => (
            <button type="button" key={s.id} className={`finder__item ${i === active ? 'is-active' : ''}`}
              onMouseEnter={() => setActive(i)} onClick={() => openStudent(s)}>
              <Avatar text={initials(s)} size={34} />
              <span className="finder__who">
                <strong>{fullName(s)}</strong>
                <span><span className="num">{s.matricule}</span>, {levelLabel(s.level)}{s.program ? ` en ${s.program}` : ''}</span>
              </span>
            </button>
          ))}
        </div>
      )}
      {message && <p className="finder__message">{message}</p>}
    </form>
  );
}
