import { describe, expect, it } from 'vitest';

import { loginSchema, registerSchema, utf8Length } from './schemas';

const valid = { displayName: 'Anna K.', email: 'anna@example.com', password: 'TestHaslo123' };

function errorsOf(result: { success: boolean; error?: { issues: { path: PropertyKey[]; message: string }[] } }) {
  return Object.fromEntries((result.error?.issues ?? []).map((i) => [i.path.join('.'), i.message]));
}

describe('registerSchema', () => {
  it('accepts valid data and trims the name and the e-mail', () => {
    const result = registerSchema.safeParse({ ...valid, displayName: '  Anna K. ', email: ' anna@example.com ' });
    expect(result.success).toBe(true);
    expect(result.data).toEqual(valid);
  });

  it('rejects a blank name and a name over 100 characters', () => {
    expect(errorsOf(registerSchema.safeParse({ ...valid, displayName: '   ' }))).toHaveProperty('displayName');
    expect(registerSchema.safeParse({ ...valid, displayName: 'a'.repeat(100) }).success).toBe(true);
    expect(errorsOf(registerSchema.safeParse({ ...valid, displayName: 'a'.repeat(101) }))).toHaveProperty(
      'displayName',
    );
  });

  it('rejects an invalid or too long e-mail', () => {
    expect(errorsOf(registerSchema.safeParse({ ...valid, email: 'anna' }))).toHaveProperty('email');
    const long = `${'a'.repeat(244)}@example.com`;
    expect(long).toHaveLength(256);
    expect(errorsOf(registerSchema.safeParse({ ...valid, email: long }))).toHaveProperty('email');
  });

  it('needs 8 to 72 characters of password', () => {
    expect(errorsOf(registerSchema.safeParse({ ...valid, password: 'krotkie' }))).toHaveProperty('password');
    expect(registerSchema.safeParse({ ...valid, password: 'a'.repeat(8) }).success).toBe(true);
    expect(registerSchema.safeParse({ ...valid, password: 'a'.repeat(72) }).success).toBe(true);
    expect(errorsOf(registerSchema.safeParse({ ...valid, password: 'a'.repeat(73) }))).toHaveProperty('password');
  });

  it('counts Polish letters as two bytes, like BCrypt on the server', () => {
    expect(utf8Length('ąę')).toBe(4);
    const password = 'ą'.repeat(37); // 37 characters, 74 bytes
    expect(errorsOf(registerSchema.safeParse({ ...valid, password })).password).toMatch(/polskie litery/);
    expect(registerSchema.safeParse({ ...valid, password: 'ą'.repeat(36) }).success).toBe(true);
  });
});

describe('loginSchema', () => {
  it('needs an e-mail and any password', () => {
    expect(loginSchema.safeParse({ email: 'anna@example.com', password: 'x' }).success).toBe(true);
    expect(errorsOf(loginSchema.safeParse({ email: '', password: '' }))).toEqual({
      email: 'Podaj adres e-mail.',
      password: 'Podaj hasło.',
    });
  });
});

describe('schemas on long and unusual values', () => {
  // Each check must stay fast: a regular expression with catastrophic backtracking would take
  // seconds on these inputs and freeze the page while the user types.
  const BUDGET_MS = 50;

  function timed<T>(parse: () => T): { result: T; ms: number } {
    const start = performance.now();
    const result = parse();
    return { result, ms: performance.now() - start };
  }

  const names = [
    'Hub',
    'Ala',
    'Hubert',
    'H',
    'Łucja Żółć-Gęślą',
    'Zoë 🐝 O’Brien',
    'हिन्दी',
    '\u0000\u0007​',
    'a'.repeat(100),
    'ą'.repeat(100),
    '🐝'.repeat(50),
    ' '.repeat(10_000) + 'Hub' + ' '.repeat(10_000),
    'Hub'.repeat(100_000),
  ];

  it.each(names.map((name) => [name.length > 40 ? `${name.slice(0, 20)}… (${name.length})` : name, name]))(
    'checks the name %s quickly',
    (_label, displayName) => {
      const { ms } = timed(() => registerSchema.safeParse({ ...valid, displayName }));
      expect(ms).toBeLessThan(BUDGET_MS);
    },
  );

  it('accepts names with letters from any alphabet up to 100 characters', () => {
    for (const displayName of ['Hub', 'Łucja Żółć-Gęślą', 'Zoë 🐝 O’Brien', 'ą'.repeat(100)]) {
      expect(registerSchema.safeParse({ ...valid, displayName }).success).toBe(true);
    }
    expect(errorsOf(registerSchema.safeParse({ ...valid, displayName: 'Hub'.repeat(100_000) }))).toHaveProperty(
      'displayName',
    );
  });

  const emails = [
    `${'a'.repeat(240)}@`,
    `${'a'.repeat(120)}@${'a'.repeat(120)}`,
    `a@${'a.'.repeat(120)}`,
    `${'a.'.repeat(120)}@a.pl`,
    `${'-'.repeat(240)}@a.pl`,
    `a@${'a-'.repeat(120)}.pl`,
    `${'"'.repeat(120)}@${'['.repeat(120)}`,
    '@'.repeat(255),
    `${'a'.repeat(100_000)}@example.com`,
    `ł@${'ż'.repeat(200)}.pl`,
  ];

  it.each(emails.map((email) => [`${email.slice(0, 24)}… (${email.length})`, email]))(
    'checks the e-mail %s quickly',
    (_label, email) => {
      expect(timed(() => registerSchema.safeParse({ ...valid, email })).ms).toBeLessThan(BUDGET_MS);
      expect(timed(() => loginSchema.safeParse({ email, password: 'x' })).ms).toBeLessThan(BUDGET_MS);
    },
  );

  it('rejects malformed and too long e-mails', () => {
    for (const email of [emails[0]!, emails[2]!, emails[6]!, emails[7]!, emails[8]!]) {
      expect(errorsOf(registerSchema.safeParse({ ...valid, email }))).toHaveProperty('email');
    }
  });

  it('checks long and multi-byte passwords quickly', () => {
    expect(registerSchema.safeParse({ ...valid, password: 'Hub'.repeat(24) }).success).toBe(true);
    for (const password of ['a'.repeat(100_000), 'ż'.repeat(100_000), '🐝'.repeat(50_000), 'Hub'.repeat(25)]) {
      const { result, ms } = timed(() => registerSchema.safeParse({ ...valid, password }));
      expect(ms).toBeLessThan(BUDGET_MS);
      expect(errorsOf(result)).toHaveProperty('password');
    }
  });
});
