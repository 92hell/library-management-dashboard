import { act, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { NotificationsProvider, useNotifications } from './notifications';
import { mockFetch } from './test/utils';

const MINUTE = 60_000;
let visibility = 'visible';

function setVisibility(state) {
  visibility = state;
  document.dispatchEvent(new Event('visibilitychange'));
}

function Unread() {
  return <output data-testid="unread">{useNotifications().unread}</output>;
}

describe('Unread notification count', () => {
  let fetchMock;
  let count;
  const polls = () => fetchMock.mock.calls.filter(([url]) => String(url).includes('/api/notifications/unread-count')).length;

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['setInterval', 'clearInterval', 'setTimeout', 'clearTimeout'] });
    visibility = 'visible';
    vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
    vi.spyOn(document, 'hidden', 'get').mockImplementation(() => visibility !== 'visible');
    count = 0;
    fetchMock = mockFetch({ 'GET /api/notifications/unread-count': () => Response.json({ count }) });
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  async function renderProvider() {
    render(
      <NotificationsProvider>
        <Unread />
      </NotificationsProvider>,
    );
    await act(() => vi.advanceTimersByTimeAsync(0));
  }

  it('is fetched on opening and every minute while the page is visible', async () => {
    await renderProvider();
    expect(polls()).toBe(1);

    count = 4;
    await act(() => vi.advanceTimersByTimeAsync(MINUTE));

    expect(polls()).toBe(2);
    expect(screen.getByTestId('unread')).toHaveTextContent('4');
  });

  it('is not polled while the tab is hidden, so an idle tab neither keeps the session alive nor wakes the server', async () => {
    await renderProvider();
    act(() => setVisibility('hidden'));

    await act(() => vi.advanceTimersByTimeAsync(60 * MINUTE));

    expect(polls()).toBe(1);
  });

  it('is refreshed at once when the tab is shown again, then every minute', async () => {
    await renderProvider();
    act(() => setVisibility('hidden'));
    await act(() => vi.advanceTimersByTimeAsync(10 * MINUTE));

    count = 2;
    act(() => setVisibility('visible'));
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(polls()).toBe(2);
    expect(screen.getByTestId('unread')).toHaveTextContent('2');

    await act(() => vi.advanceTimersByTimeAsync(MINUTE));
    expect(polls()).toBe(3);
  });

  it('opened in a background tab, waits until the tab is shown', async () => {
    visibility = 'hidden';
    await renderProvider();
    expect(polls()).toBe(0);

    act(() => setVisibility('visible'));
    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(polls()).toBe(1);
  });
});
