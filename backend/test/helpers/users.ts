import type { FastifyInstance } from 'fastify';

let counter = 0;

export interface Session {
  userId: string;
  email: string;
  password: string;
  accessToken: string;
  refreshToken: string;
  auth: { authorization: string };
}

export async function registerUser(
  app: FastifyInstance,
  overrides: Partial<{ firstName: string; email: string; password: string; timezone: string }> = {},
): Promise<Session> {
  counter++;
  const body = {
    firstName: 'Sam',
    email: `user${counter}-${Date.now()}@example.com`,
    password: 'correct horse battery',
    timezone: 'Asia/Manila',
    ...overrides,
  };
  const res = await app.inject({ method: 'POST', url: '/api/v1/auth/register', payload: body });
  if (res.statusCode !== 201) throw new Error(`register failed: ${res.statusCode} ${res.body}`);
  const json = res.json();
  return {
    userId: json.user.id,
    email: json.user.email,
    password: body.password,
    accessToken: json.tokens.accessToken,
    refreshToken: json.tokens.refreshToken,
    auth: { authorization: `Bearer ${json.tokens.accessToken}` },
  };
}

/** Signs in again (e.g. after moving the test clock past the access-token lifetime). */
export async function relogin(app: FastifyInstance, s: Session): Promise<Session> {
  const res = await app.inject({ method: 'POST', url: '/api/v1/auth/login', payload: { email: s.email, password: s.password } });
  if (res.statusCode !== 200) throw new Error(`login failed: ${res.statusCode} ${res.body}`);
  const json = res.json();
  return { ...s, accessToken: json.tokens.accessToken, refreshToken: json.tokens.refreshToken, auth: { authorization: `Bearer ${json.tokens.accessToken}` } };
}

export async function questIdBySlug(app: FastifyInstance, slug: string): Promise<string> {
  const res = await app.inject({ method: 'GET', url: '/api/v1/quests?pageSize=50' });
  const q = res.json().items.find((i: { slug: string }) => i.slug === slug);
  if (!q) throw new Error(`no quest ${slug}`);
  return q.id;
}
