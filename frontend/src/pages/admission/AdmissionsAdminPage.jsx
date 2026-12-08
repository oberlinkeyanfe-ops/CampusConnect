import { useCallback, useEffect, useState } from 'react';
import { ADMISSION_STATUS, admissionError, admissions } from '../../api/admissions.js';
import { Alert, Badge, Button, EmptyState, Field, Modal, PageHeader, Spinner } from '../../components/ui.jsx';
import { formatDate, genderLabel, levelLabel } from '../../lib/format.js';

const FILTERS = [
  { value: 'PENDING', label: 'À traiter' },
  { value: 'ACCEPTED', label: 'Admis' },
  { value: 'REJECTED', label: 'Refusées' },
  { value: '', label: 'Toutes' }
];

/** Instruction des demandes d'admission par la scolarité. */
export default function AdmissionsAdminPage() {
  const [status, setStatus] = useState('PENDING');
  const [page, setPage] = useState(null);
  const [open, setOpen] = useState(null);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  const load = useCallback(() => {
    setPage(null);
    admissions.list(status).then(setPage).catch((e) => setError(admissionError(e)));
  }, [status]);
  useEffect(() => { load(); }, [load]);

  const done = (decided) => {
    setOpen(null);
    setNotice(decided.status === 'ACCEPTED'
      ? `${decided.firstName} ${decided.lastName} est admis : matricule ${decided.matricule}, adresse ${decided.institutionalEmail}.`
      : `Demande de ${decided.firstName} ${decided.lastName} refusée.`);
    window.dispatchEvent(new Event('admissions-changed'));
    load();
  };

  return (
    <div className="page">
      <PageHeader title="Admissions"
                  description="Examinez chaque demande, puis admettez le candidat ou refusez en indiquant le motif. Le candidat voit la décision sur sa page de suivi." />
      {error && <Alert>{error}</Alert>}
      {notice && <Alert tone="success">{notice}</Alert>}

      <div className="panel panel--flush">
        <div className="toolbar">
          <div className="segmented" role="tablist" aria-label="Filtrer les demandes">
            {FILTERS.map((f) => (
              <button key={f.value} role="tab" aria-selected={status === f.value}
                      className={status === f.value ? 'is-active' : ''} onClick={() => setStatus(f.value)}>
                {f.label}
              </button>
            ))}
          </div>
        </div>
        {!page ? <Spinner /> : page.content.length === 0 ? (
          <EmptyState icon="check" title={status === 'PENDING' ? 'Aucune demande à traiter' : 'Aucune demande'}>
            Les nouvelles demandes apparaissent ici dès leur dépôt.
          </EmptyState>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>Candidat</th><th>Formation demandée</th><th>Diplôme</th><th className="num">Moyenne</th><th>Déposée le</th><th>État</th><th /></tr></thead>
              <tbody>
                {page.content.map((a) => (
                  <tr key={a.id}>
                    <td><strong>{a.firstName} {a.lastName}</strong><br /><span className="muted small">{a.email}</span></td>
                    <td>{a.program}<br /><span className="muted small">{levelLabel(a.level)}</span></td>
                    <td>{a.previousDiploma}<br /><span className="muted small">{a.previousInstitution}, {a.graduationYear}</span></td>
                    <td className="num"><strong>{Number(a.average).toFixed(2)}</strong></td>
                    <td>{formatDate(a.submittedAt)}</td>
                    <td><Badge tone={ADMISSION_STATUS[a.status].tone}>{ADMISSION_STATUS[a.status].label}</Badge></td>
                    <td className="table__actions"><button className="link" onClick={() => setOpen(a)}>{a.status === 'PENDING' ? 'Examiner' : 'Voir'}</button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {open && <DecisionModal admission={open} onClose={() => setOpen(null)} onDone={done} />}
    </div>
  );
}

function DecisionModal({ admission: a, onClose, onDone }) {
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  const run = async (action) => {
    setBusy(true);
    setError(null);
    try {
      onDone(await action());
    } catch (err) {
      setError(admissionError(err));
      setBusy(false);
    }
  };

  return (
    <Modal title={`Demande de ${a.firstName} ${a.lastName}`} onClose={onClose}>
      <div className="stack">
        {error && <Alert>{error}</Alert>}
        <dl className="detail-list">
          <div><dt>Formation demandée</dt><dd>{a.program}, {levelLabel(a.level)}</dd></div>
          <div><dt>Dernier diplôme</dt><dd>{a.previousDiploma} ({a.graduationYear})</dd></div>
          <div><dt>Établissement</dt><dd>{a.previousInstitution}</dd></div>
          <div><dt>Moyenne</dt><dd><strong>{Number(a.average).toFixed(2)} / 20</strong></dd></div>
          <div><dt>Né(e) le</dt><dd>{formatDate(a.dateOfBirth)} · {genderLabel(a.gender)}</dd></div>
          <div><dt>Contact</dt><dd>{a.email}{a.phone ? ` · ${a.phone}` : ''}</dd></div>
          {a.status === 'ACCEPTED' && <div><dt>Admis</dt><dd className="mono">{a.matricule} · {a.institutionalEmail}</dd></div>}
          {a.status === 'REJECTED' && <div><dt>Motif du refus</dt><dd>{a.reason}</dd></div>}
        </dl>

        {a.status === 'PENDING' && rejecting && (
          <form className="stack" onSubmit={(e) => { e.preventDefault(); run(() => admissions.reject(a.id, reason.trim())); }}>
            <Field label="Motif du refus" required hint="Le candidat lira ce texte sur sa page de suivi.">
              <textarea rows={3} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} required autoFocus />
            </Field>
            <div className="modal__actions">
              <Button type="button" variant="secondary" onClick={() => setRejecting(false)} disabled={busy}>Retour</Button>
              <Button type="submit" variant="danger" loading={busy} disabled={!reason.trim()}>Confirmer le refus</Button>
            </div>
          </form>
        )}

        {a.status === 'PENDING' && !rejecting && (
          <div className="modal__actions">
            <Button variant="danger-ghost" onClick={() => setRejecting(true)} disabled={busy}>Refuser</Button>
            <Button onClick={() => run(() => admissions.accept(a.id))} loading={busy}>Admettre le candidat</Button>
          </div>
        )}
        {a.status !== 'PENDING' && (
          <div className="modal__actions"><Button variant="secondary" onClick={onClose}>Fermer</Button></div>
        )}
      </div>
    </Modal>
  );
}
