import createClient, { type Middleware } from 'openapi-fetch';
import type { paths } from './generated/schema';

type ApiPaths = {
  [
    Path in keyof paths as Path extends `/api${infer Route}` ? Route : never
  ]: paths[Path];
};

const CSRF_METHODS = ['POST', 'PUT', 'PATCH', 'DELETE'];

function readCsrfCookie(): string | null {
  const match = document.cookie
    .split('; ')
    .find((cookie) => cookie.startsWith('XSRF-TOKEN='));
  if (!match) {
    return null;
  }
  return decodeURIComponent(match.substring('XSRF-TOKEN='.length));
}

export const csrfMiddleware: Middleware = {
  onRequest({ request }) {
    if (CSRF_METHODS.includes(request.method.toUpperCase())) {
      const token = readCsrfCookie();
      if (token) {
        request.headers.set('X-XSRF-TOKEN', token);
      }
    }
    return request;
  },
};

export const apiClient = createClient<ApiPaths>({ baseUrl: '/api' });
apiClient.use(csrfMiddleware);
