import { z } from 'zod';

/** BCrypt reads at most 72 bytes; the backend checks the same limit in UTF-8 (docs/api.md). */
export const PASSWORD_MAX_BYTES = 72;

export const utf8Length = (text: string) => new TextEncoder().encode(text).length;

const email = z
  .string()
  .trim()
  .min(1, 'Podaj adres e-mail.')
  .max(255, 'Adres e-mail może mieć najwyżej 255 znaków.')
  .pipe(z.email({ message: 'Podaj poprawny adres e-mail, np. ty@example.com.' }));

/** Login only checks that both fields are filled in; the server answers for wrong credentials. */
export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Podaj hasło.'),
});

/** Registration (UC01), with the limits of `RegisterRequest`. */
export const registerSchema = z.object({
  displayName: z
    .string()
    .trim()
    .min(1, 'Podaj nazwę, którą zobaczą inni.')
    .max(100, 'Nazwa może mieć najwyżej 100 znaków.'),
  email,
  password: z
    .string()
    .min(8, 'Hasło musi mieć co najmniej 8 znaków.')
    .max(72, 'Hasło może mieć najwyżej 72 znaki.')
    .refine((p) => utf8Length(p) <= PASSWORD_MAX_BYTES, {
      message: 'Hasło jest za długie: polskie litery liczą się podwójnie, razem najwyżej 72.',
    }),
});

export type LoginValues = z.infer<typeof loginSchema>;
export type RegisterValues = z.infer<typeof registerSchema>;
