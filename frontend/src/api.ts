export type State = 'PENDING' | 'STARTED' | 'COMPLETED' | 'FAILED' | 'CANCELLED';

export interface Video {
  id: string;
  state: State;
  reversedUrl?: string;
}

/** An error whose message is fit to show to the user. */
export class ApiError extends Error {}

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

async function send(path: string, init: RequestInit, failure: string): Promise<Response> {
  const response = await fetch(new URL(path, window.location.origin), init).catch(() => {
    throw new ApiError(`${failure}: the API cannot be reached.`);
  });
  if (response.ok) {
    return response;
  }
  // Errors are problem details; anything else, such as a proxy's error page, has no detail to show.
  const problem: { detail?: string } | null = await response.json().catch(() => null);
  throw new ApiError(problem?.detail ?? `${failure} (HTTP ${response.status}).`);
}
