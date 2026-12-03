import { useJobs } from './useJobs';

export function JobsPage() {
  const { jobs, error, stopping, notice, stopError, stop } = useJobs();

  return (
    <>
      <h1>Jobs</h1>
      {error && <p role="alert">{error}</p>}
      {stopError && <p role="alert">{stopError}</p>}
      {notice && <p role="status">{notice}</p>}
      {!jobs && !error && <p>Loading…</p>}
      {jobs?.length === 0 && <p>There are no active Jobs.</p>}
      {jobs && jobs.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Video id</th>
              <th>State</th>
              <th>Started at</th>
              <th aria-label="Actions" />
            </tr>
          </thead>
          <tbody>
            {jobs.map(({ videoId, state, startedAt }) => (
              <tr key={videoId}>
                <td>
                  <code>{videoId}</code>
                </td>
                <td>{state}</td>
                <td>{startedAt && <time dateTime={startedAt}>{new Date(startedAt).toLocaleTimeString()}</time>}</td>
                <td>
                  <button onClick={() => stop(videoId)} disabled={stopping.includes(videoId)}>
                    Stop
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </>
  );
}
