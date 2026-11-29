import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter } from 'react-router';
import Home from './Home';
import { apiClient } from './api/client';

vi.mock('./api/client', () => ({
  apiClient: {
    GET: vi.fn(),
  },
}));

describe('ping page', () => {
  beforeEach(() => {
    vi.mocked(apiClient.GET).mockReset();
  });

  it('shows loading before the ping response and then the backend status', async () => {
    vi.mocked(apiClient.GET).mockResolvedValue({
      data: { status: 'ok' },
      response: new Response(),
    });

    render(<Home />, { wrapper: MemoryRouter });

    expect(screen.getByRole('status')).toHaveTextContent(
      'Checking the backend',
    );
    expect(await screen.findByText('Backend: ok')).toBeInTheDocument();
    expect(apiClient.GET).toHaveBeenCalledWith('/ping');
  });

  it('links to the portfolio page', () => {
    vi.mocked(apiClient.GET).mockReturnValue(new Promise(() => {}));

    render(<Home />, { wrapper: MemoryRouter });

    expect(screen.getByRole('link', { name: 'My portfolio' })).toHaveAttribute(
      'href',
      '/portfolio',
    );
  });

  it('shows an error when the backend request fails', async () => {
    vi.mocked(apiClient.GET).mockRejectedValue(new Error('Network error'));

    render(<Home />, { wrapper: MemoryRouter });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Backend unavailable',
    );
  });
});
