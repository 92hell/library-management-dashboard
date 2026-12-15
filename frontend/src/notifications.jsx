import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api } from './api';

const POLL_INTERVAL_MS = 60_000;
const NotificationsContext = createContext({ unread: 0, refresh: () => {} });

/**
 * Keeps the unread notification count fresh: on mount, every minute, and when asked to refresh -
 * but only while the page is visible. A hidden tab does not poll, so a forgotten tab neither keeps
 * the session alive past its timeout nor keeps waking the (free, sleeping) demo server; when the tab
 * is shown again the count is refreshed at once and polling resumes.
 */
export function NotificationsProvider({ children }) {
  const [unread, setUnread] = useState(0);

  const refresh = useCallback(() => {
    api.get('/api/notifications/unread-count').then(
      (result) => setUnread(result?.count ?? 0),
      () => {}, // A failed poll is not worth interrupting the user for; the next one will retry.
    );
  }, []);

  useEffect(() => {
    let timer = null;
    const stop = () => {
      clearInterval(timer);
      timer = null;
    };
    const startIfVisible = () => {
      if (document.visibilityState === 'hidden') {
        stop();
      } else if (timer === null) {
        refresh();
        timer = setInterval(refresh, POLL_INTERVAL_MS);
      }
    };
    startIfVisible();
    document.addEventListener('visibilitychange', startIfVisible);
    return () => {
      document.removeEventListener('visibilitychange', startIfVisible);
      stop();
    };
  }, [refresh]);

  const value = useMemo(() => ({ unread, refresh }), [unread, refresh]);
  return <NotificationsContext.Provider value={value}>{children}</NotificationsContext.Provider>;
}

export function useNotifications() {
  return useContext(NotificationsContext);
}
