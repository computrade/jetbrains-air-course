import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { apiClient } from '../api/client';
import type { components } from '../api/generated/schema';

export type CurrentUser = components['schemas']['CurrentUser'];

export type AuthState =
  | { kind: 'loading' }
  | { kind: 'loggedOut' }
  | { kind: 'loggedIn'; user: CurrentUser };

export type LoginResult = 'ok' | 'invalid' | 'error';

export interface AuthContextValue {
  state: AuthState;
  login: (username: string, password: string) => Promise<LoginResult>;
  logout: () => Promise<void>;
  markLoggedOut: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>({ kind: 'loading' });

  useEffect(() => {
    let active = true;

    void apiClient
      .GET('/auth/me')
      .then(({ data }) => {
        if (active) {
          setState(
            data ? { kind: 'loggedIn', user: data } : { kind: 'loggedOut' },
          );
        }
      })
      .catch(() => {
        if (active) {
          setState({ kind: 'loggedOut' });
        }
      });

    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(
    async (username: string, password: string): Promise<LoginResult> => {
      try {
        const { data, response } = await apiClient.POST('/auth/login', {
          body: { username, password },
        });
        if (data) {
          setState({ kind: 'loggedIn', user: data });
          return 'ok';
        }
        return response.status === 401 ? 'invalid' : 'error';
      } catch {
        return 'error';
      }
    },
    [],
  );

  const logout = useCallback(async () => {
    try {
      await apiClient.POST('/auth/logout');
    } finally {
      setState({ kind: 'loggedOut' });
    }
  }, []);

  const markLoggedOut = useCallback(() => {
    setState({ kind: 'loggedOut' });
  }, []);

  const value = useMemo(
    () => ({ state, login, logout, markLoggedOut }),
    [state, login, logout, markLoggedOut],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside an AuthProvider.');
  }
  return context;
}
