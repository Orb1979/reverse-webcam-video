import { NavLink, Route, Routes } from 'react-router';
import { JobsPage } from './JobsPage';
import { RecordPage } from './RecordPage';
import { useSubmission } from './useSubmission';
import { useTakes } from './useTakes';
import { VideosPage } from './VideosPage';

export function App() {
  // Held above the routes, so Takes and a Submission survive a visit to another view.
  const takes = useTakes();
  const submission = useSubmission();

  return (
    <>
      <nav>
        <NavLink to="/">Record</NavLink>
        <NavLink to="/videos">Videos</NavLink>
        <NavLink to="/jobs">Jobs</NavLink>
      </nav>
      <main>
        <Routes>
          <Route path="/" element={<RecordPage takes={takes} submission={submission} />} />
          <Route path="/videos" element={<VideosPage />} />
          <Route path="/jobs" element={<JobsPage />} />
        </Routes>
      </main>
    </>
  );
}
