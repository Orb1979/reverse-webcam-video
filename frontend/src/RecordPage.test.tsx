import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter } from 'react-router';
import { describe, expect, it } from 'vitest';
import { App } from './App';
import { stubWebcam } from './test/media';
import { server } from './test/server';

const user = userEvent.setup();

function renderApp() {
  return render(
    <MemoryRouter>
      <App />
    </MemoryRouter>,
  );
}

async function recordTake() {
  await user.click(await screen.findByRole('button', { name: 'Start recording' }));
  await user.click(screen.getByRole('button', { name: 'Stop recording' }));
}

const takes = () => screen.queryAllByRole('listitem', { name: /^Take / });
const take = (number: number) => screen.getByRole('listitem', { name: `Take ${number}` });
const submitButton = () => screen.getByRole('button', { name: 'Submit selected Take' });

/** Accepts Submissions and remembers the content of each file sent. */
function acceptSubmissions() {
  const sent: string[] = [];
  server.use(
    http.post('*/api/videos', async ({ request }) => {
      const file = (await request.formData()).get('file') as File;
      sent.push(await file.text());
      return HttpResponse.json({ id: 'video-1', state: 'PENDING' }, { status: 201 });
    }),
  );
  return sent;
}

describe('Record view', () => {
  it('previews the webcam with video and audio', async () => {
    const { getUserMedia } = stubWebcam();

    renderApp();

    expect(await screen.findByRole('button', { name: 'Start recording' })).toBeEnabled();
    expect(screen.getByLabelText('Live preview')).toBeInTheDocument();
    expect(getUserMedia).toHaveBeenCalledWith({ video: true, audio: true });
  });

  it('says clearly when access is denied', async () => {
    const { getUserMedia } = stubWebcam();
    getUserMedia.mockRejectedValue(new DOMException('no', 'NotAllowedError'));

    renderApp();

    expect(await screen.findByRole('alert')).toHaveTextContent(/access to the camera and microphone was denied/i);
    expect(screen.getByRole('button', { name: 'Start recording' })).toBeDisabled();
  });

  it('releases the webcam when leaving the view', async () => {
    const { track } = stubWebcam();
    renderApp();
    await screen.findByRole('button', { name: 'Start recording' });

    await user.click(screen.getByRole('link', { name: 'Videos' }));

    expect(track.stop).toHaveBeenCalled();
  });

  it('lists every recorded Take with playback, keeping them across views', async () => {
    stubWebcam();
    renderApp();

    await recordTake();
    await recordTake();
    await user.click(screen.getByRole('link', { name: 'Jobs' }));
    await user.click(screen.getByRole('link', { name: 'Record' }));

    expect(takes()).toHaveLength(2);
    expect(within(take(2)).getByLabelText('Take 2 playback')).toHaveAttribute('src', 'blob:take-2');
  });

  it('discards a Take without sending anything', async () => {
    const { revokeObjectURL } = stubWebcam();
    renderApp();
    await recordTake();
    await recordTake();

    await user.click(within(take(1)).getByRole('button', { name: 'Discard' }));

    expect(takes()).toHaveLength(1);
    expect(take(2)).toBeInTheDocument();
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:take-1');
  });

  it('submits only the selected Take and shows the Video', async () => {
    stubWebcam();
    const sent = acceptSubmissions();
    renderApp();
    await recordTake();
    await recordTake();
    await recordTake();
    expect(submitButton()).toBeDisabled();

    await user.click(within(take(1)).getByRole('radio'));
    await user.click(within(take(2)).getByRole('radio'));
    await user.click(submitButton());

    const result = await screen.findByRole('status');
    expect(result).toHaveTextContent('video-1');
    expect(result).toHaveTextContent('PENDING');
    expect(sent).toEqual(['recording 2']);
  });

  it('keeps a Submission and its outcome while another view is shown', async () => {
    stubWebcam();
    let answer = () => {};
    server.use(
      http.post('*/api/videos', async () => {
        await new Promise<void>((resolve) => (answer = resolve));
        return HttpResponse.json({ id: 'video-1', state: 'PENDING' }, { status: 201 });
      }),
    );
    renderApp();
    await recordTake();
    await user.click(within(take(1)).getByRole('radio'));
    await user.click(submitButton());

    await user.click(screen.getByRole('link', { name: 'Videos' }));
    await user.click(screen.getByRole('link', { name: 'Record' }));

    expect(submitButton()).toBeDisabled();
    answer();
    expect(await screen.findByRole('status')).toHaveTextContent('Take 1 submitted as Video video-1');
  });

  it('says so when the webcam is lost', async () => {
    const { track } = stubWebcam();
    renderApp();
    await screen.findByRole('button', { name: 'Start recording' });

    act(() => void track.dispatchEvent(new Event('ended')));

    expect(screen.getByRole('alert')).toHaveTextContent(/camera or microphone was disconnected/i);
    expect(screen.getByRole('button', { name: 'Start recording' })).toBeDisabled();
  });

  it('cannot submit once the selected Take is discarded', async () => {
    stubWebcam();
    renderApp();
    await recordTake();
    await user.click(within(take(1)).getByRole('radio'));

    await user.click(within(take(1)).getByRole('button', { name: 'Discard' }));

    expect(submitButton()).toBeDisabled();
  });

  it.each([
    [413, 'A Take may be at most 50 MB'],
    [415, 'The Take is not a video'],
  ])('shows why the API refused a Submission with %i', async (status, detail) => {
    stubWebcam();
    server.use(http.post('*/api/videos', () => HttpResponse.json({ status, detail }, { status })));
    renderApp();
    await recordTake();
    await user.click(within(take(1)).getByRole('radio'));

    await user.click(submitButton());

    expect(await screen.findByRole('alert')).toHaveTextContent(detail);
  });

  it('says so when the API cannot be reached', async () => {
    stubWebcam();
    server.use(http.post('*/api/videos', () => HttpResponse.error()));
    renderApp();
    await recordTake();
    await user.click(within(take(1)).getByRole('radio'));

    await user.click(submitButton());

    expect(await screen.findByRole('alert')).toHaveTextContent(/could not be submitted/i);
  });
});
