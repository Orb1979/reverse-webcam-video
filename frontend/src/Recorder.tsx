import { useEffect, useRef, useState } from 'react';
import { useWebcam } from './useWebcam';

export function Recorder({ onRecorded }: { onRecorded: (take: Blob) => void }) {
  const { stream, error } = useWebcam();
  const preview = useRef<HTMLVideoElement>(null);
  const recorder = useRef<MediaRecorder | null>(null);
  const [recording, setRecording] = useState(false);

  useEffect(() => {
    if (preview.current) {
      preview.current.srcObject = stream;
    }
  }, [stream]);

  // Leaving the view while recording abandons that recording.
  useEffect(
    () => () => {
      if (recorder.current?.state === 'recording') {
        recorder.current.onstop = null;
        recorder.current.stop();
      }
    },
    [],
  );

  function start(source: MediaStream) {
    const chunks: Blob[] = [];
    const next = new MediaRecorder(source);
    next.ondataavailable = (event) => chunks.push(event.data);
    // The browser also stops a recorder by itself, for instance when the webcam is unplugged.
    next.onstop = () => {
      setRecording(false);
      onRecorded(new Blob(chunks, { type: next.mimeType || 'video/webm' }));
    };
    next.start();
    recorder.current = next;
    setRecording(true);
  }

  return (
    <section>
      {error && <p role="alert">{error}</p>}
      {/* Muted, or the microphone would feed back through the speakers. */}
      <video ref={preview} aria-label="Live preview" autoPlay muted playsInline />
      {recording ? (
        <button onClick={() => recorder.current?.stop()}>Stop recording</button>
      ) : (
        <button onClick={() => stream && start(stream)} disabled={!stream}>
          Start recording
        </button>
      )}
    </section>
  );
}
