import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { State, Video } from './api';
import { App } from './App';
import { stubWebcam } from './test/media';
import { server } from './test/server';

const video = (id: string, state: State): Video => ({
  id,
  state,
  reversedUrl: state === 'COMPLETED' ? `/api/videos/${id}/reversed` : undefined,
});

/** Answers each request with the next list, then keeps repeating the last one. */
function serveVideos(...lists: Video[][]) {
  const requests = { count: 0 };
  server.use(
    http.get('*/api/videos', () => HttpResponse.json(lists[Math.min(requests.count++, lists.length - 1)])),
  );
  return requests;
}

function renderVideos() {
  render(
    <MemoryRouter initialEntries={['/videos']}>
      <App />
    </MemoryRouter>,
  );
}

const row = (id: string) => screen.getByRole('listitem', { name: `Video ${id}` });
const findRow = (id: string) => screen.findByRole('listitem', { name: `Video ${id}` });
const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

describe('Videos view', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    stubWebcam();
  });
  afterEach(() => void vi.useRealTimers());

  it('lists every Video with its State in the order the API gives, newest first', async () => {
    serveVideos([video('newest', 'PENDING'), video('older', 'STARTED'), video('oldest', 'COMPLETED')]);

    renderVideos();

    await findRow('newest');
    expect(screen.getAllByRole('listitem').map((item) => item.getAttribute('aria-label'))).toEqual([
      'Video newest',
      'Video older',
      'Video oldest',
    ]);
    expect(row('newest')).toHaveTextContent('PENDING');
    expect(row('older')).toHaveTextContent('STARTED');
    expect(row('oldest')).toHaveTextContent('COMPLETED');
  });

  it('says so when there are no Videos', async () => {
    serveVideos([]);

    renderVideos();

    expect(await screen.findByText('No Videos yet.')).toBeInTheDocument();
  });

  it('shows only Reversed Videos when filtered', async () => {
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    serveVideos([video('done', 'COMPLETED'), video('broken', 'FAILED')]);
    renderVideos();
    await findRow('done');

    await user.click(screen.getByRole('checkbox', { name: 'Only Reversed Videos' }));

    expect(screen.getAllByRole('listitem')).toHaveLength(1);
    expect(row('done')).toBeInTheDocument();
  });

  it('plays the Reversed Video of a COMPLETED Video only', async () => {
    serveVideos([video('done', 'COMPLETED'), video('waiting', 'PENDING')]);

    renderVideos();

    await findRow('done');
    expect(within(row('done')).getByLabelText('Reversed Video done')).toHaveAttribute(
      'src',
      '/api/videos/done/reversed',
    );
    expect(within(row('waiting')).queryByLabelText(/Reversed Video/)).not.toBeInTheDocument();
  });

  it.each([
    ['FAILED', 'The Reversal failed. Record a new Take to try again.'],
    ['CANCELLED', 'This Video was stopped, so there is no Reversed Video.'],
  ] as const)('says plainly what %s means', async (state, message) => {
    serveVideos([video('one', state)]);

    renderVideos();

    expect(await findRow('one')).toHaveTextContent(message);
  });

  it('refreshes until every Video is finished, then stops asking', async () => {
    const requests = serveVideos(
      [video('one', 'PENDING')],
      [video('one', 'STARTED')],
      [video('one', 'COMPLETED')],
    );
    renderVideos();
    await findRow('one');

    await wait(2000);
    expect(row('one')).toHaveTextContent('STARTED');
    await wait(2000);
    expect(row('one')).toHaveTextContent('COMPLETED');
    await wait(10000);

    expect(requests.count).toBe(3);
  });

  it('stops asking once the view is left', async () => {
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    const requests = serveVideos([video('one', 'STARTED')]);
    renderVideos();
    await findRow('one');

    await user.click(screen.getByRole('link', { name: 'Jobs' }));
    await wait(10000);

    expect(requests.count).toBe(1);
  });

  it('shows why the list could not be loaded and tries again', async () => {
    serveVideos([video('one', 'COMPLETED')]);
    server.use(http.get('*/api/videos', () => HttpResponse.error(), { once: true }));
    renderVideos();
    expect(await screen.findByRole('alert')).toHaveTextContent(/Videos could not be loaded/);

    await wait(2000);

    expect(await findRow('one')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
