import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';

// Empty lists by default, for tests that only pass through the Videos or Jobs view.
export const server = setupServer(
  http.get('*/api/videos', () => HttpResponse.json([])),
  http.get('*/api/jobs', () => HttpResponse.json([])),
);
