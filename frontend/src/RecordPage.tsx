import { Recorder } from './Recorder';
import type { Submission } from './useSubmission';
import type { Takes } from './useTakes';

interface Props {
  takes: Takes;
  submission: Submission;
}

export function RecordPage({ takes: { takes, selected, add, discard, select }, submission }: Props) {
  const { submitting, submitted, error, submit } = submission;

  return (
    <>
      <h1>Record</h1>
      <Recorder onRecorded={add} />
      <ul className="takes">
        {takes.map((take) => (
          <li key={take.number} aria-label={`Take ${take.number}`}>
            <video src={take.url} aria-label={`Take ${take.number} playback`} controls />
            <label>
              <input type="radio" name="take" checked={selected === take} onChange={() => select(take.number)} />
              Take {take.number}
            </label>
            <button onClick={() => discard(take)}>Discard</button>
          </li>
        ))}
      </ul>
      <button onClick={() => selected && submit(selected)} disabled={!selected || submitting}>
        Submit selected Take
      </button>
      {error && <p role="alert">{error}</p>}
      {submitted && (
        <p role="status">
          Take {submitted.take} submitted as Video <code>{submitted.video.id}</code>, State {submitted.video.state}.
        </p>
      )}
    </>
  );
}
