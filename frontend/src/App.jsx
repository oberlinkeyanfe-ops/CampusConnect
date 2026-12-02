import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { homePath, useAuth } from './auth/AuthContext.jsx';
import AppShell from './components/AppShell.jsx';
import CmmModelPage from './pages/CmmModelPage.jsx';
import AdminHomePage from './pages/AdminHomePage.jsx';
import LecturerHomePage from './pages/LecturerHomePage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import MyMaturityPage from './pages/MyMaturityPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import PublicProfilePage from './pages/PublicProfilePage.jsx';
import StudentDetailPage from './pages/StudentDetailPage.jsx';
import StudentFormPage from './pages/StudentFormPage.jsx';
import StudentHomePage from './pages/StudentHomePage.jsx';
import StudentsPage from './pages/StudentsPage.jsx';
import CatalogPage from './pages/courses/CatalogPage.jsx';
import CourseDetailPage from './pages/courses/CourseDetailPage.jsx';
import CourseFormPage from './pages/courses/CourseFormPage.jsx';
import LecturerCoursesPage from './pages/courses/LecturerCoursesPage.jsx';
import MyEnrollmentsPage from './pages/courses/MyEnrollmentsPage.jsx';

function RequireAuth({ roles, children }) {
  const { session } = useAuth();
  const location = useLocation();
  if (!session) return <Navigate to="/connexion" replace state={{ from: location.pathname }} />;
  if (roles && !roles.includes(session.role)) return <Navigate to={homePath(session.role)} replace />;
  return children;
}

function Home() {
  const { session } = useAuth();
  return <Navigate to={session ? homePath(session.role) : '/connexion'} replace />;
}

const STAFF = ['ADMIN', 'LECTURER'];

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/connexion" element={<LoginPage />} />
      <Route path="/cmm/:token" element={<PublicProfilePage />} />
      <Route element={<RequireAuth><AppShell /></RequireAuth>}>
        <Route path="/scolarite" element={<RequireAuth roles={['ADMIN']}><AdminHomePage /></RequireAuth>} />
        <Route path="/enseignant" element={<RequireAuth roles={['LECTURER']}><LecturerHomePage /></RequireAuth>} />
        <Route path="/etudiants" element={<RequireAuth roles={STAFF}><StudentsPage /></RequireAuth>} />
        <Route path="/etudiants/nouveau" element={<RequireAuth roles={['ADMIN']}><StudentFormPage /></RequireAuth>} />
        <Route path="/etudiants/:id" element={<RequireAuth roles={STAFF}><StudentDetailPage /></RequireAuth>} />
        <Route path="/etudiants/:id/modifier" element={<RequireAuth roles={['ADMIN']}><StudentFormPage /></RequireAuth>} />
        <Route path="/mon-espace" element={<RequireAuth roles={['STUDENT']}><StudentHomePage /></RequireAuth>} />
        <Route path="/ma-maturite" element={<RequireAuth roles={['STUDENT']}><MyMaturityPage /></RequireAuth>} />
        <Route path="/referentiel-cmm" element={<CmmModelPage />} />
        <Route path="/cours" element={<CatalogPage />} />
        <Route path="/cours/nouveau" element={<RequireAuth roles={['ADMIN']}><CourseFormPage /></RequireAuth>} />
        <Route path="/cours/:id" element={<CourseDetailPage />} />
        <Route path="/cours/:id/modifier" element={<RequireAuth roles={['ADMIN']}><CourseFormPage /></RequireAuth>} />
        <Route path="/mes-cours" element={<RequireAuth roles={['LECTURER']}><LecturerCoursesPage /></RequireAuth>} />
        <Route path="/mes-inscriptions" element={<RequireAuth roles={['STUDENT']}><MyEnrollmentsPage /></RequireAuth>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
