import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Job } from './api';
import { App } from './App';
import { stubWebcam } from './test/media';
import { server } from './test/server';

const job = (videoId: string, state: Job['state'] = 'STARTED'): Job => ({
  videoId,
  state,
  startedAt: '2026-01-01T10:00:00Z',
});

/** A stand-in for the API's active Jobs, which tests may change between polls. */
function serveJobs(...initial: Job[]) {
  const api = { jobs: initial, requests: 0, stopped: [] as string[] };
  server.use(
    http.get('*/api/jobs', () => {
      api.requests += 1;
      return HttpResponse.json(api.jobs);
    }),
    http.delete('*/api/jobs/:videoId', ({ params }) => {
      api.stopped.push(String(params.videoId));
      api.jobs = api.jobs.filter((active) => active.videoId !== params.videoId);
      return new HttpResponse(null, { status: 204 });
    }),
  );
  return api;
}

function renderJobs() {
  render(
    <MemoryRouter initialEntries={['/jobs']}>
      <App />
    </MemoryRouter>,
  );
}

const user = userEvent.setup({ advanceTimers: (ms) => vi.advanceTimersByTime(ms) });
const row = (videoId: string) => screen.getByRole('row', { name: new RegExp(videoId) });
const findRow = (videoId: string) => screen.findByRole('row', { name: new RegExp(videoId) });
const queryRow = (videoId: string) => screen.queryByRole('row', { name: new RegExp(videoId) });
const stopButton = (videoId: string) => within(row(videoId)).getByRole('button', { name: 'Stop' });
const wait = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

describe('Jobs view', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    stubWebcam();
  });
  afterEach(() => void vi.useRealTimers());

  it('shows each active Job with its Video id, State and start time', async () => {
    serveJobs(job('first', 'PENDING'), job('second'));

    renderJobs();

    expect(await findRow('first')).toHaveTextContent('PENDING');
    expect(row('second')).toHaveTextContent('STARTED');
    expect(row('second').querySelector('time')).toHaveAttribute('dateTime', '2026-01-01T10:00:00Z');
  });

  it('says so when there are no active Jobs', async () => {
    serveJobs();

    renderJobs();

    expect(await screen.findByText('There are no active Jobs.')).toBeInTheDocument();
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('refreshes every 2 seconds, also while there is nothing to show', async () => {
    const api = serveJobs();
    renderJobs();
    await screen.findByText('There are no active Jobs.');

    api.jobs = [job('later')];
    await wait(2000);
    expect(row('later')).toBeInTheDocument();
    api.jobs = [];
    await wait(2000);

    expect(queryRow('later')).not.toBeInTheDocument();
  });

  it('stops the chosen Job and updates the table without waiting for the next refresh', async () => {
    const api = serveJobs(job('keep'), job('unwanted'));
    renderJobs();
    await findRow('unwanted');
    const before = api.requests;

    await user.click(stopButton('unwanted'));

    await vi.waitFor(() => expect(queryRow('unwanted')).not.toBeInTheDocument(), { timeout: 500 });
    expect(api.stopped).toEqual(['unwanted']);
    expect(api.requests).toBe(before + 1);
    expect(row('keep')).toBeInTheDocument();
  });

  it('does not offer to Stop again while the stopped Job is still shown', async () => {
    serveJobs(job('unwanted'));
    renderJobs();
    await findRow('unwanted');
    // The refresh after the Stop never answers, so the old row stays.
    server.use(http.get('*/api/jobs', () => new Promise<never>(() => {})));

    await user.click(stopButton('unwanted'));
    await wait(100);

    expect(stopButton('unwanted')).toBeDisabled();
  });

  it('explains a Stop of a Job that had already finished', async () => {
    const api = serveJobs(job('done'));
    server.use(
      http.delete('*/api/jobs/:videoId', () => {
        api.jobs = [];
        return HttpResponse.json({ status: 404, detail: 'No active Job for Video done' }, { status: 404 });
      }),
    );
    renderJobs();
    await findRow('done');

    await user.click(stopButton('done'));

    expect(await screen.findByRole('status')).toHaveTextContent('had already finished');
    expect(await screen.findByText('There are no active Jobs.')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('keeps showing why a Stop failed after the table refreshes', async () => {
    serveJobs(job('stuck'));
    server.use(http.delete('*/api/jobs/:videoId', () => new HttpResponse(null, { status: 500 })));
    renderJobs();
    await findRow('stuck');

    await user.click(stopButton('stuck'));
    await wait(4000);

    expect(screen.getByRole('alert')).toHaveTextContent('The Job could not be stopped (HTTP 500).');
    expect(stopButton('stuck')).toBeEnabled();
  });

  it('stops refreshing once the view is left', async () => {
    const api = serveJobs(job('one'));
    renderJobs();
    await findRow('one');

    await user.click(screen.getByRole('link', { name: 'Record' }));
    const before = api.requests;
    await wait(10000);

    expect(api.requests).toBe(before);
  });
});
