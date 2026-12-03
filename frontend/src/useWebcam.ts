import { useEffect, useState } from 'react';

/** The webcam and microphone, held for as long as the calling component is shown. */
export function useWebcam() {
  const [stream, setStream] = useState<MediaStream | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let left = false;
    let opened: MediaStream | null = null;
    const release = () => opened?.getTracks().forEach((track) => track.stop());

    function lose() {
      release();
      setStream(null);
      setError('The camera or microphone was disconnected. Reconnect it and reload the page.');
    }

    async function open() {
      try {
        opened = await navigator.mediaDevices.getUserMedia({ video: true, audio: true });
        if (left) {
          release();
          return;
        }
        opened.getTracks().forEach((track) => track.addEventListener('ended', lose));
        setStream(opened);
      } catch (cause) {
        setError(describe(cause));
      }
    }

    open();
    return () => {
      left = true;
      release();
    };
  }, []);

  return { stream, error };
}

function describe(cause: unknown): string {
  if (cause instanceof DOMException && cause.name === 'NotAllowedError') {
    return 'Access to the camera and microphone was denied, so nothing can be recorded. Allow access in your browser and reload the page.';
  }
  return 'The camera and microphone could not be opened, so nothing can be recorded. Check that both are connected and not in use.';
}
