import { Link } from 'react-router-dom';
import { EmptyState } from '../components/ui.jsx';

export default function NotFoundPage() {
  return (
    <div className="page">
      <EmptyState icon="alert" title="Page introuvable">
        Cette adresse ne correspond à aucune page. <Link to="/">Revenir à l'accueil</Link>
      </EmptyState>
    </div>
  );
}
