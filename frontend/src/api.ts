export type State = 'PENDING' | 'STARTED' | 'COMPLETED' | 'FAILED' | 'CANCELLED';

export interface Job {
  videoId: string;
  state: Extract<State, 'PENDING' | 'STARTED'>;
  startedAt: string | null;
}

export interface Video {
  id: string;
  state: State;
  reversedUrl?: string;
}

/** An error whose message is fit to show to the user. */
export class ApiError extends Error {
  /** The HTTP status, absent when the API could not be reached. */
  readonly status?: number;

  constructor(message: string, status?: number) {
    super(message);
    this.status = status;
  }
}

export async function submitTake(take: Blob): Promise<Video> {
  const form = new FormData();
  form.append('file', take, 'take.webm');
  const response = await send('/api/videos', { method: 'POST', body: form }, 'The Take could not be submitted');
  return response.json();
}

export async function listVideos(): Promise<Video[]> {
  const response = await send('/api/videos', {}, 'The Videos could not be loaded');
  return response.json();
}

export async function listJobs(): Promise<Job[]> {
  const response = await send('/api/jobs', {}, 'The Jobs could not be loaded');
  return response.json();
}

export async function stopJob(videoId: string): Promise<void> {
  await send(`/api/jobs/${encodeURIComponent(videoId)}`, { method: 'DELETE' }, 'The Job could not be stopped');
}

async function send(path: string, init: RequestInit, failure: string): Promise<Response> {
  const response = await fetch(new URL(path, window.location.origin), init).catch(() => {
    throw new ApiError(`${failure}: the API cannot be reached.`);
  });
  if (response.ok) {
    return response;
  }
  // Errors are problem details; anything else, such as a proxy's error page, has no detail to show.
  const problem: { detail?: string } | null = await response.json().catch(() => null);
  throw new ApiError(problem?.detail ?? `${failure} (HTTP ${response.status}).`, response.status);
}
