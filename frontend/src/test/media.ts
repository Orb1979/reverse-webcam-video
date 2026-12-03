import { vi } from 'vitest';

/** Stands in for the webcam and microphone, which the test DOM does not have. */
export function stubWebcam() {
  const track = Object.assign(new EventTarget(), { stop: vi.fn() });
  const stream = Object.assign(new MediaStream(), { getTracks: () => [track] });
  const getUserMedia = vi.fn().mockResolvedValue(stream);
  vi.stubGlobal('navigator', { ...navigator, userAgent: navigator.userAgent, mediaDevices: { getUserMedia } });

  let recordings = 0;
  class FakeMediaRecorder {
    mimeType = 'video/webm';
    state = 'inactive';
    ondataavailable: ((event: { data: Blob }) => void) | null = null;
    onstop: (() => void) | null = null;

    start() {
      this.state = 'recording';
    }

    stop() {
      this.state = 'inactive';
      recordings += 1;
      this.ondataavailable?.({ data: new Blob([`recording ${recordings}`]) });
      this.onstop?.();
    }
  }
  vi.stubGlobal('MediaRecorder', FakeMediaRecorder);

  let urls = 0;
  const revokeObjectURL = vi.fn();
  URL.createObjectURL = () => `blob:take-${++urls}`;
  URL.revokeObjectURL = revokeObjectURL;

  return { getUserMedia, track, revokeObjectURL };
}
