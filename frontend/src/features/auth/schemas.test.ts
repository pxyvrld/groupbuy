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
