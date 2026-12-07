import { useCallback, useEffect, useState } from 'react';
import { ROOM_TYPES, errorMessage, roomTypeLabel, rooms as roomsApi } from '../../api/courses.js';
import { Alert, Badge, Button, EmptyState, Field, Modal, PageHeader, Spinner } from '../../components/ui.jsx';

const MESSAGES = {
  ROOM_IN_USE: 'Des séances sont planifiées dans cette salle. Déplacez-les, ou mettez la salle hors service.',
  ROOM_CODE_ALREADY_USED: 'Une salle porte déjà ce code.'
};
const message = (error) => MESSAGES[error?.code] ?? errorMessage(error);

/** Salles et amphithéâtres : capacité, bâtiment et mise en service. */
export default function RoomsPage() {
  const [rooms, setRooms] = useState(null);
  const [editing, setEditing] = useState(null);
  const [error, setError] = useState(null);

  const load = useCallback(() => roomsApi.list().then(setRooms).catch((e) => setError(message(e))), []);
  useEffect(() => { load(); }, [load]);

  const remove = async (room) => {
    setError(null);
    try { await roomsApi.remove(room.id); load(); } catch (e) { setError(message(e)); }
  };

  return (
    <div className="page">
      <PageHeader
        back="/emploi-du-temps"
        title="Salles"
        description="Les salles disponibles pour la planification. La capacité d'une salle doit couvrir celle du cours."
        actions={<Button icon="plus" onClick={() => setEditing({})}>Ajouter une salle</Button>}
      />
      {error && <Alert>{error}</Alert>}
      {!rooms ? <Spinner /> : rooms.length === 0 ? (
        <EmptyState icon="info" title="Aucune salle">Ajoutez une première salle pour planifier des séances.</EmptyState>
      ) : (
        <div className="panel panel--flush table-wrap">
          <table className="table">
            <thead><tr><th>Code</th><th>Nom</th><th>Bâtiment</th><th>Type</th><th className="num">Places</th><th>État</th><th /></tr></thead>
            <tbody>
              {rooms.map((room) => (
                <tr key={room.id}>
                  <td className="mono">{room.code}</td>
                  <td><strong>{room.name}</strong></td>
                  <td>{room.building || '—'}</td>
                  <td>{roomTypeLabel(room.type)}</td>
                  <td className="num">{room.capacity}</td>
                  <td><Badge tone={room.active ? 'success' : 'neutral'}>{room.active ? 'En service' : 'Hors service'}</Badge></td>
                  <td className="table__actions">
                    <button className="link" onClick={() => setEditing(room)}>Modifier</button>
                    <button className="link link--danger" onClick={() => remove(room)}>Supprimer</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && <RoomModal room={editing.id ? editing : null} onClose={() => setEditing(null)} onDone={() => { setEditing(null); load(); }} />}
    </div>
  );
}

function RoomModal({ room, onClose, onDone }) {
  const [form, setForm] = useState({
    code: room?.code ?? '', name: room?.name ?? '', building: room?.building ?? '',
    capacity: room?.capacity ?? 60, type: room?.type ?? 'CLASSROOM', active: room?.active ?? true
  });
  const [error, setError] = useState(null);
  const [fields, setFields] = useState({});
  const [saving, setSaving] = useState(false);
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    const body = { name: form.name.trim(), building: form.building.trim() || null, capacity: Number(form.capacity), type: form.type };
    try {
      if (room) await roomsApi.update(room.id, { ...body, active: form.active });
      else await roomsApi.create({ ...body, code: form.code.trim().toUpperCase() });
      onDone();
    } catch (err) {
      setFields(err.fields || {});
      setError(message(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={room ? `Salle ${room.code}` : 'Ajouter une salle'} onClose={onClose}>
      <form onSubmit={save} className="stack">
        {error && <Alert>{error}</Alert>}
        <div className="form-grid form-grid--two">
          {!room && (
            <Field label="Code" required error={fields.code} hint="Lettres, chiffres ou tiret. Ex. AMPHI-502">
              <input value={form.code} onChange={set('code')} required maxLength={20} />
            </Field>
          )}
          <Field label="Nom" required error={fields.name}><input value={form.name} onChange={set('name')} required /></Field>
          <Field label="Bâtiment" error={fields.building}><input value={form.building} onChange={set('building')} /></Field>
          <Field label="Type" required>
            <select value={form.type} onChange={set('type')}>
              {ROOM_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
            </select>
          </Field>
          <Field label="Places" required error={fields.capacity}>
            <input type="number" min="1" max="5000" value={form.capacity} onChange={set('capacity')} required />
          </Field>
        </div>
        {room && (
          <label className="check"><input type="checkbox" checked={form.active} onChange={set('active')} /> Salle en service</label>
        )}
        <div className="modal__actions">
          <Button type="button" variant="secondary" onClick={onClose}>Fermer</Button>
          <Button type="submit" loading={saving}>{room ? 'Enregistrer' : 'Ajouter'}</Button>
        </div>
      </form>
    </Modal>
  );
}
