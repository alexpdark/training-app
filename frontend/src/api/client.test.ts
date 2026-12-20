import { beforeEach, describe, expect, it, vi } from 'vitest';

const auth = (accessToken: string, refreshToken: string) => new Response(JSON.stringify({
  accessToken, refreshToken, tokenType: 'Bearer', expiresAt: '2026-01-01T00:00:00Z', profileComplete: true,
}), { status: 200, headers: { 'Content-Type': 'application/json' } });

describe('API request client', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.resetModules();
  });

  it('refreshes once for concurrent 401 responses and retries both requests', async () => {
    let refreshCalls = 0;
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/auth/telegram')) return auth('access-old', 'refresh-old');
      if (url.endsWith('/auth/refresh')) {
        refreshCalls += 1;
        await new Promise((resolve) => setTimeout(resolve, 0));
        return auth('access-new', 'refresh-new');
      }
      const headers = new Headers(init?.headers);
      if (headers.get('Authorization') === 'Bearer access-old') return new Response(null, { status: 401 });
      return new Response(JSON.stringify({ ok: true }), { status: 200, headers: { 'Content-Type': 'application/json' } });
    });
    vi.stubGlobal('fetch', fetchMock);
    const { authenticate, request } = await import('./client');

    await authenticate('telegram-init-data');
    const [first, second] = await Promise.all([
      request<{ ok: boolean }>('/workouts/1', 'access-old'),
      request<{ ok: boolean }>('/workouts/2', 'access-old'),
    ]);

    expect(first.ok).toBe(true);
    expect(second.ok).toBe(true);
    expect(refreshCalls).toBe(1);
  });
});