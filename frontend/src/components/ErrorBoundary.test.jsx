import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth';
import { setLanguage } from '../i18n';
import { librarian, signedInAs } from '../test/utils';
import Layout from './Layout';

function Broken() {
  throw new Error('page crashed');
}

function renderBrokenPage() {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={['/broken']}>
        <Routes>
          <Route element={<Layout />}>
            <Route path="/broken" element={<Broken />} />
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthProvider>,
  );
}

describe('A page that fails to render', () => {
  let reload;

  beforeEach(() => {
    signedInAs(librarian);
    vi.spyOn(console, 'error').mockImplementation(() => {});
    reload = vi.fn();
    vi.stubGlobal('location', { ...window.location, reload });
  });

  afterEach(() => {
    act(() => setLanguage('en'));
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('shows a message and a reload button inside the page, and keeps the menu', async () => {
    renderBrokenPage();

    const main = await screen.findByRole('main');
    expect(within(main).getByRole('alert')).toHaveTextContent('Something went wrong');
    expect(await screen.findByRole('navigation')).toBeInTheDocument();

    await userEvent.click(within(main).getByRole('button', { name: 'Reload page' }));
    expect(reload).toHaveBeenCalledOnce();
  });

  it('says the same in Bahasa Indonesia', async () => {
    act(() => setLanguage('id'));
    renderBrokenPage();

    const main = await screen.findByRole('main');
    expect(within(main).getByRole('alert')).toHaveTextContent('Terjadi kesalahan');
    expect(within(main).getByRole('button', { name: 'Muat ulang halaman' })).toBeInTheDocument();
  });
});
