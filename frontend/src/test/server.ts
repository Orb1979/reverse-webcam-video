import { http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';

// An empty list by default, for tests that only pass through the Videos view.
export const server = setupServer(http.get('*/api/videos', () => HttpResponse.json([])));
