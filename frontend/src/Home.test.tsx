import { fireEvent, render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createWrapper, loggedInState, makeAuth } from './test/authWrapper';
import Home from './Home';
import { apiClient } from './api/client';

vi.mock('./api/client', () => ({
  apiClient: {
    GET: vi.fn(),
  },
}));

const loggedOutWrapper = createWrapper(makeAuth({ kind: 'loggedOut' }));

describe('ping page', () => {
  beforeEach(() => {
    vi.mocked(apiClient.GET).mockReset();
  });

  it('shows loading before the ping response and then the backend status', async () => {
    vi.mocked(apiClient.GET).mockResolvedValue({
      data: { status: 'ok' },
      response: new Response(),
    });

    render(<Home />, { wrapper: loggedOutWrapper });

    expect(screen.getByRole('status')).toHaveTextContent(
      'Checking the backend',
    );
    expect(await screen.findByText('Backend: ok')).toBeInTheDocument();
    expect(apiClient.GET).toHaveBeenCalledWith('/ping');
  });

  it('links to the portfolio page', () => {
    vi.mocked(apiClient.GET).mockReturnValue(new Promise(() => {}));

    render(<Home />, { wrapper: loggedOutWrapper });

    expect(screen.getByRole('link', { name: 'My portfolio' })).toHaveAttribute(
      'href',
      '/portfolio',
    );
  });

  it('shows Log in when logged out', () => {
    vi.mocked(apiClient.GET).mockReturnValue(new Promise(() => {}));
    render(<Home />, { wrapper: loggedOutWrapper });

    expect(screen.getByRole('button', { name: 'Log in' })).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Log out' }),
    ).not.toBeInTheDocument();
  });

  it('shows the name and Log out when logged in, and logs out on click', async () => {
    vi.mocked(apiClient.GET).mockReturnValue(new Promise(() => {}));
    const logout = vi.fn().mockResolvedValue(undefined);
    render(<Home />, {
      wrapper: createWrapper(makeAuth(loggedInState, { logout })),
    });

    expect(screen.getByText('Demo Investor')).toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Log in' }),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Log out' }));
    expect(logout).toHaveBeenCalled();
  });

  it('shows an error when the backend request fails', async () => {
    vi.mocked(apiClient.GET).mockRejectedValue(new Error('Network error'));

    render(<Home />, { wrapper: loggedOutWrapper });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Backend unavailable',
    );
  });
});
