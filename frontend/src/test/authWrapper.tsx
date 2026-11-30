import type { ReactNode } from 'react';
import { MemoryRouter } from 'react-router';
import {
  AuthContext,
  type AuthContextValue,
  type AuthState,
} from '../auth/AuthContext';

export function makeAuth(
  state: AuthState,
  overrides: Partial<AuthContextValue> = {},
): AuthContextValue {
  return {
    state,
    login: async () => 'ok',
    logout: async () => {},
    markLoggedOut: () => {},
    ...overrides,
  };
}

export function createWrapper(auth: AuthContextValue, initialEntries = ['/']) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return (
      <MemoryRouter initialEntries={initialEntries}>
        <AuthContext.Provider value={auth}>{children}</AuthContext.Provider>
      </MemoryRouter>
    );
  };
}

export const loggedInState: AuthState = {
  kind: 'loggedIn',
  user: { username: 'demo', displayName: 'Demo Investor' },
};
