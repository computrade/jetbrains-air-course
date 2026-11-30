import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import LoginPage from './LoginPage';
import RequireAuth from './auth/RequireAuth';
import { AuthContext, type LoginResult } from './auth/AuthContext';
import { makeAuth, loggedInState } from './test/authWrapper';

function renderLogin(url: string, result: LoginResult) {
  const login = vi.fn().mockResolvedValue(result);
  render(
    <MemoryRouter initialEntries={[url]}>
      <AuthContext.Provider value={makeAuth({ kind: 'loggedOut' }, { login })}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/" element={<p>Home page</p>} />
          <Route path="/portfolio" element={<p>Portfolio page</p>} />
          <Route path="/evil.com" element={<p>Wrong place</p>} />
        </Routes>
      </AuthContext.Provider>
    </MemoryRouter>,
  );
  return login;
}

function submit(username = 'demo', password = 'secret') {
  fireEvent.change(screen.getByLabelText('Username'), {
    target: { value: username },
  });
  fireEvent.change(screen.getByLabelText('Password'), {
    target: { value: password },
  });
  fireEvent.click(screen.getByRole('button', { name: 'Log in' }));
}

describe('login page', () => {
  it('uses a password field', () => {
    renderLogin('/login', 'ok');
    expect(screen.getByLabelText('Password')).toHaveAttribute(
      'type',
      'password',
    );
  });

  it('shows the message on 401 and clears the password', async () => {
    renderLogin('/login', 'invalid');
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Invalid username or password',
    );
    expect(screen.getByLabelText('Password')).toHaveValue('');
  });

  it('shows a general message on other errors', async () => {
    renderLogin('/login', 'error');
    submit();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Something went wrong, please try again',
    );
  });

  it('goes to next after a successful login', async () => {
    const login = renderLogin('/login?next=/portfolio', 'ok');
    submit();
    expect(await screen.findByText('Portfolio page')).toBeInTheDocument();
    expect(login).toHaveBeenCalledWith('demo', 'secret');
  });

  it('goes to the portfolio when next points outside the app', async () => {
    renderLogin('/login?next=//evil.com', 'ok');
    submit();
    expect(await screen.findByText('Portfolio page')).toBeInTheDocument();
  });

  it('goes to the portfolio when there is no next', async () => {
    renderLogin('/login', 'ok');
    submit();
    expect(await screen.findByText('Portfolio page')).toBeInTheDocument();
  });
});

describe('route guard', () => {
  function renderGuard(state: Parameters<typeof makeAuth>[0]) {
    render(
      <MemoryRouter initialEntries={['/portfolio']}>
        <AuthContext.Provider value={makeAuth(state)}>
          <Routes>
            <Route path="/login" element={<p>Login page</p>} />
            <Route
              path="/portfolio"
              element={
                <RequireAuth>
                  <p>Secret portfolio</p>
                </RequireAuth>
              }
            />
          </Routes>
        </AuthContext.Provider>
      </MemoryRouter>,
    );
  }

  it('sends a logged-out visitor to the login page', async () => {
    renderGuard({ kind: 'loggedOut' });
    await waitFor(() =>
      expect(screen.getByText('Login page')).toBeInTheDocument(),
    );
  });

  it('shows nothing while loading', () => {
    renderGuard({ kind: 'loading' });
    expect(screen.queryByText('Login page')).not.toBeInTheDocument();
    expect(screen.queryByText('Secret portfolio')).not.toBeInTheDocument();
  });

  it('shows the page when logged in', () => {
    renderGuard(loggedInState);
    expect(screen.getByText('Secret portfolio')).toBeInTheDocument();
  });
});
