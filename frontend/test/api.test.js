import test from 'node:test';
import assert from 'node:assert/strict';
import { registerCompany, validateCompany } from '../src/api.js';

test('registration posts the exact backend DTO and reads its body field', async () => {
  const result = await registerCompany({ name: '  Acme  ', email: '  hr@acme.com  ' }, async (url, request) => {
    assert.equal(url, '/api/auth/register');
    assert.equal(request.method, 'POST');
    assert.equal(request.headers['Content-Type'], 'application/json');
    assert.deepEqual(JSON.parse(request.body), { name: 'Acme', email: 'hr@acme.com' });
    return new Response(JSON.stringify({ body: 'Registered successfully' }), { status: 200 });
  });
  assert.equal(result, 'Registered successfully');
});

test('backend duplicate errors are surfaced', async () => {
  await assert.rejects(registerCompany({ name: 'Acme', email: 'hr@acme.com' }, async () =>
    new Response(JSON.stringify({ body: 'A company with this email already exists.' }), { status: 409 })),
  error => error.status === 409 && /already exists/.test(error.message));
});

test('network and non-JSON server errors have actionable fallback messages', async () => {
  const company = { name: 'Acme', email: 'hr@acme.com' };
  await assert.rejects(registerCompany(company, async () => { throw new TypeError('Failed to fetch'); }), /Unable to reach/);
  await assert.rejects(registerCompany(company, async () => new Response('Bad Gateway', { status: 502 })), /temporarily unavailable/);
  await assert.rejects(registerCompany(company, async () => new Response('<html></html>', { status: 200 })), /unexpected response/);
});

test('form validates required fields and email format', () => {
  assert.deepEqual(validateCompany({ name: ' Acme ', email: 'hr@acme.com' }), {});
  assert.ok(validateCompany({ name: '  ', email: 'incorrect' }).name);
  assert.ok(validateCompany({ name: '  ', email: 'incorrect' }).email);
  assert.ok(validateCompany({ name: 'a'.repeat(256), email: 'hr@acme.com' }).name);
});
