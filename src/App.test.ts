import { render, screen } from '@testing-library/svelte';
import userEvent from '@testing-library/user-event';
import { beforeEach, expect, it, vi } from 'vitest';
import { initialSession, defaultSettings } from './lib/types';
const mocks = vi.hoisted(() => ({
  bootstrap: vi.fn(),
  listen: vi.fn((_event: string, _callback: (value: unknown) => void) =>
    Promise.resolve(vi.fn()),
  ),
  recording: vi.fn(),
  quietSettings: vi.fn(),
  discard: vi.fn(),
  sound: vi.fn(),
  videos: vi.fn(),
  fileResults: vi.fn(),
  acknowledgeFileResult: vi.fn(),
}));
vi.mock('./lib/ipc', () => ({ ipc: mocks }));
import App from './App.svelte';
import { tick } from 'svelte';
const take = { generation: 7, start_sequence: 1, id: 'take-1' };
beforeEach(() => {
  vi.clearAllMocks();
  mocks.bootstrap.mockResolvedValue({
    settings: defaultSettings,
    errors: [],
    window_name: '',
    file_results: { revision: 0, now_ms: 0, notices: [], history: [] },
    jobs: [],
    check_at_startup: false,
    session: {
      ...initialSession,
      generation: 7,
      revision: 1,
      connected: true,
      observer_ready: true,
      foreground: true,
      video_mode: true,
      predicted: 'recording',
      observed: 'recording',
      command_sequence: 1,
      condition: 'ready',
      discard: {
        take,
        eligible: true,
        operation_id: null,
        reason: '',
        phase: 'tracking',
      },
    },
  });
  mocks.recording.mockResolvedValue({
    generation: 7,
    sequence: 2,
    predicted: 'idle',
  });
  mocks.discard.mockResolvedValue({
    generation: 7,
    take,
    operation_id: 'op-1',
  });
});
it('shows camera protection without changing focus or opening settings over the camera', async () => {
  const user = userEvent.setup();
  const { session } = await mocks.bootstrap();
  mocks.quietSettings.mockResolvedValue(undefined);
  render(App);
  const stop = await screen.findByRole('button', { name: 'Stop' });
  stop.focus();
  const update = mocks.listen.mock.calls.find(
    ([event]) => event === 'session-state',
  )![1];
  update({ ...session, revision: 2, quiet: 'active' });
  await tick();
  expect(screen.getByRole('banner')).toHaveTextContent(
    'Camera Do Not Disturb: Active',
  );
  expect(stop).toHaveFocus();
  expect(mocks.sound).not.toHaveBeenCalled();
  await user.click(screen.getByRole('button', { name: 'Settings' }));
  const name = 'Open Do Not Disturb access on phone';
  expect(screen.queryByRole('button', { name })).toBeNull();
  update({
    ...session,
    revision: 3,
    quiet: 'permission',
    foreground: false,
    predicted: 'unknown',
    observed: 'unknown',
  });
  await user.click(await screen.findByRole('button', { name }));
  expect(mocks.quietSettings).toHaveBeenCalledWith(7);
});
it('updates phone battery quietly and clears it across connections', async () => {
  const { session } = await mocks.bootstrap();
  render(App);
  const header = screen.getByRole('banner');
  expect(await screen.findByText(/Phone battery/)).toHaveTextContent(
    'Phone battery: Unavailable',
  );
  const update = mocks.listen.mock.calls.find(
    ([event]) => event === 'session-state',
  )![1];
  const stop = screen.getByRole('button', { name: 'Stop' });
  stop.focus();
  update({ ...session, revision: 2, battery_percent: 0 });
  await tick();
  expect(header).toHaveTextContent('Phone battery: 0%');
  expect(stop).toHaveFocus();
  expect(header.querySelector('[aria-live], [role="status"]')).toBeNull();
  expect(mocks.sound).not.toHaveBeenCalled();
  update({ ...initialSession, generation: 8 });
  await tick();
  expect(header).not.toHaveTextContent('Phone battery');
  update({ ...session, generation: 9 });
  update({ ...session, revision: 3, battery_percent: 70 });
  await tick();
  expect(header).toHaveTextContent('Phone battery: Unavailable');
});
it('shows the initial battery percentage left-to-right in Arabic', async () => {
  const initial = await mocks.bootstrap();
  mocks.bootstrap.mockResolvedValue({
    ...initial,
    settings: { ...initial.settings, language: 'ar' },
    session: { ...initial.session, battery_percent: 85 },
  });
  render(App);
  expect(await screen.findByText('85%')).toHaveAttribute('dir', 'ltr');
  expect(screen.getByRole('banner')).toHaveTextContent('بطارية الهاتف: 85%');
});
it('keeps the ordinary recording shortcut non-destructive even when checked', async () => {
  const user = userEvent.setup();
  render(App);
  const checkbox = await screen.findByRole('checkbox', {
    name: 'Delete this take',
  });
  await user.click(checkbox);
  screen.getByRole('button', { name: 'Stop and delete' }).focus();
  await user.keyboard('{Control>}{Shift>}R{/Shift}{/Control}');
  expect(mocks.recording).toHaveBeenCalledWith('stop', 7);
  expect(mocks.discard).not.toHaveBeenCalled();
});
it('sends the exact take token only from the confirmed primary button', async () => {
  const user = userEvent.setup();
  render(App);
  await user.click(
    await screen.findByRole('checkbox', { name: 'Delete this take' }),
  );
  await user.click(screen.getByRole('button', { name: 'Stop and delete' }));
  expect(mocks.discard).toHaveBeenCalledWith(take, 7);
  expect(mocks.recording).not.toHaveBeenCalled();
});
it('success_expires_from_notice_activity_and_expanded_job_surfaces', async () => {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'performance'] });
  const terminal = {
    id: 'copy-done',
    generation: 7,
    kind: 'mark',
    status: 'completed',
    name: 'clip.mp4',
    completed: 1,
    count: 1,
    message: '',
    results: [{ name: 'clip.mp4', status: 'completed', message: '' }],
  };
  const notice = {
    ...terminal,
    key: { generation: 7, owner: 'job', operation_id: terminal.id },
    revision: 1,
    outcome: 'completed',
    code: 'completed',
    warnings: [],
    expires_at_ms: 10000,
  };
  const initial = await mocks.bootstrap();
  mocks.bootstrap.mockResolvedValue({
    ...initial,
    jobs: [terminal],
    file_results: {
      revision: 1,
      now_ms: 0,
      notices: [notice],
      history: [notice],
    },
  });
  const { container } = render(App);
  try {
    for (let i = 0; i < 8; i++) await tick();
    expect(screen.getByRole('progressbar')).toHaveAttribute('value', '100');
    expect(container.querySelectorAll('.file-result-notice')).toHaveLength(1);
    expect(container.querySelector('details')?.open).toBe(false);
    vi.advanceTimersByTime(10000);
    await tick();
    expect(container.querySelectorAll('.file-result-notice')).toHaveLength(0);
    expect(screen.getByRole('progressbar')).toHaveAttribute('value', '0');
    expect(container.querySelector('.activity-panel')).toHaveTextContent(
      'Ready',
    );
    expect(container.querySelectorAll('details article')).toHaveLength(1);
    expect(container.querySelectorAll('article')).toHaveLength(1);
  } finally {
    vi.useRealTimers();
  }
});
