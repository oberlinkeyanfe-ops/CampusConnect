import { useCallback, useEffect, useState } from 'react';
import { accounts } from '../../api/admissions.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { Alert, Badge, Button, EmptyState, Field, Modal, PageHeader, Spinner } from '../../components/ui.jsx';
import { ROLES } from '../../lib/format.js';

const message = (error) => (error?.status === 0
  ? 'Le serveur ne répond pas. Réessayez.'
  : error?.message || 'L\'opération a échoué.');

/** Comptes des enseignants et de la scolarité, ouverts par un administrateur. */
export default function AccountsPage() {
  const { session } = useAuth();
  const [list, setList] = useState(null);
  const [creating, setCreating] = useState(false);
  const [issued, setIssued] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(() => accounts.list().then(setList).catch((e) => setError(message(e))), []);
  useEffect(() => { load(); }, [load]);

  const act = async (action) => {
    setError(null);
    try { const result = await action(); if (result?.activationCode) setIssued(result); load(); } catch (e) { setError(message(e)); }
  };

  return (
    <div className="page">
      <PageHeader title="Comptes du personnel"
                  description="Enseignants et scolarité. Les étudiants obtiennent leur compte par une demande d'admission."
                  actions={<Button icon="plus" onClick={() => setCreating(true)}>Ajouter un compte</Button>} />
      {error && <Alert>{error}</Alert>}
      {!list ? <Spinner /> : list.length === 0 ? (
        <EmptyState icon="info" title="Aucun compte">Ajoutez un premier enseignant.</EmptyState>
      ) : (
        <div className="panel panel--flush table-wrap">
          <table className="table">
            <thead><tr><th>Nom</th><th>Adresse</th><th>Rôle</th><th>État</th><th /></tr></thead>
            <tbody>
              {list.map((a) => (
                <tr key={a.id}>
                  <td><strong>{a.firstName} {a.lastName}</strong></td>
                  <td className="mono">{a.email}</td>
                  <td>{ROLES[a.role]}</td>
                  <td>
                    {!a.enabled ? <Badge tone="neutral">Désactivé</Badge>
                      : a.activated ? <Badge tone="success">Actif</Badge>
                        : <Badge tone="warning">En attente d'activation</Badge>}
                  </td>
                  <td className="table__actions">
                    {a.id !== session.userId && (
                      <button className="link" onClick={() => act(() => accounts.newCode(a.id))}>
                        {a.activated ? "Réinitialiser l'accès" : 'Nouveau code'}
                      </button>
                    )}
                    {a.id !== session.userId && (
                      <button className={`link ${a.enabled ? 'link--danger' : ''}`} onClick={() => act(() => accounts.setEnabled(a.id, !a.enabled))}>
                        {a.enabled ? 'Désactiver' : 'Réactiver'}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {creating && <CreateModal onClose={() => setCreating(false)} onDone={(created) => { setCreating(false); setIssued(created); load(); }} />}
      {issued && (
        <Modal title="Code d'activation" onClose={() => setIssued(null)}>
          <div className="stack">
            <p>Transmettez ces deux informations à <strong>{issued.account.firstName} {issued.account.lastName}</strong>. Le code n'est affiché qu'une fois ; un nouveau code remplace le mot de passe actuel.</p>
            <dl className="site-ids">
              <div><dt>Adresse</dt><dd className="mono">{issued.account.email}</dd></div>
              <div><dt>Code d'activation</dt><dd className="mono">{issued.activationCode}</dd></div>
            </dl>
            <p className="muted small">La personne ouvre « Activer mon compte » depuis la page de connexion et choisit son mot de passe.</p>
            <div className="modal__actions"><Button onClick={() => setIssued(null)}>J'ai noté le code</Button></div>
          </div>
        </Modal>
      )}
    </div>
  );
}

function CreateModal({ onClose, onDone }) {
  const [form, setForm] = useState({ firstName: '', lastName: '', role: 'LECTURER' });
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      onDone(await accounts.create({ firstName: form.firstName.trim(), lastName: form.lastName.trim(), role: form.role }));
    } catch (err) {
      setError(message(err));
      setSaving(false);
    }
  };

  return (
    <Modal title="Ajouter un compte" onClose={onClose}>
      <form className="stack" onSubmit={save}>
        {error && <Alert>{error}</Alert>}
        <div className="form-grid form-grid--two">
          <Field label="Prénom" required><input value={form.firstName} onChange={set('firstName')} required maxLength={80} /></Field>
          <Field label="Nom" required><input value={form.lastName} onChange={set('lastName')} required maxLength={80} /></Field>
        </div>
        <Field label="Rôle" required hint="L'adresse prenom.nom@personnel.campus-connect.com est attribuée automatiquement.">
          <select value={form.role} onChange={set('role')}>
            <option value="LECTURER">Enseignant</option>
            <option value="ADMIN">Scolarité (administrateur)</option>
          </select>
        </Field>
        <div className="modal__actions">
          <Button type="button" variant="secondary" onClick={onClose}>Fermer</Button>
          <Button type="submit" loading={saving}>Créer le compte</Button>
        </div>
      </form>
    </Modal>
  );
}
