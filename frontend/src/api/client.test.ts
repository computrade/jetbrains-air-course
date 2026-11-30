import { afterEach, describe, expect, it } from 'vitest';
import { csrfMiddleware } from './client';

type OnRequest = NonNullable<typeof csrfMiddleware.onRequest>;

async function run(method: string): Promise<Request> {
  const request = new Request('http://localhost/api/x', { method });
  const result = await (csrfMiddleware.onRequest as OnRequest)({
    request,
  } as Parameters<OnRequest>[0]);
  return result as Request;
}

describe('csrf middleware', () => {
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
  });

  it('adds X-XSRF-TOKEN to a POST', async () => {
    document.cookie = 'XSRF-TOKEN=abc%3D123';
    const request = await run('POST');
    expect(request.headers.get('X-XSRF-TOKEN')).toBe('abc=123');
  });

  it('does not add it to a GET', async () => {
    document.cookie = 'XSRF-TOKEN=abc123';
    const request = await run('GET');
    expect(request.headers.has('X-XSRF-TOKEN')).toBe(false);
  });

  it('adds nothing when there is no cookie', async () => {
    const request = await run('POST');
    expect(request.headers.has('X-XSRF-TOKEN')).toBe(false);
  });
});
