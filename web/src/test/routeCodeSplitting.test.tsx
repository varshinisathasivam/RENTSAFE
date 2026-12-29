import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { AppRoutes } from '../App';
import { PageLoader } from '../components/PageLoader';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';

describe('PageLoader and lazy route splitting', () => {
  it('renders an accessible loading status with default and custom labels', () => {
    const { rerender } = render(<PageLoader />);
    expect(screen.getByRole('status')).toHaveAttribute('aria-busy', 'true');
    expect(screen.getByText('Loading page…')).toBeInTheDocument();

    rerender(<PageLoader label="Loading dashboard…" />);
    expect(screen.getByText('Loading dashboard…')).toBeInTheDocument();
  });

  it('resolves lazy-loaded public login route through Suspense', async () => {
    localStorage.clear();
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/login']}>
            <AppRoutes />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>
    );

    expect(await screen.findByRole('button', { name: /sign in/i })).toBeInTheDocument();
  });
});
