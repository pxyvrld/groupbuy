import { zodResolver } from '@hookform/resolvers/zod';
import { ChevronLeft, ShoppingBag } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useForm, type FieldValues, type Path, type UseFormSetError } from 'react-hook-form';
import { Link, useLocation, useNavigate } from 'react-router';

import { useLogin, useRegister } from '../../api/auth';
import { ApiError } from '../../api/client';
import { sessionExpired, withoutReason } from '../../auth/redirect';
import { messageFor } from '../../i18n/errors';
import { serverFieldErrors } from '../../lib/serverErrors';
import { useTheme } from '../../theme/theme';
import { buttonClass } from '../../ui/button';
import { Field } from '../../ui/Field';
import { inputClass } from '../../ui/inputClasses';
import { InlineMessage } from '../../ui/Notice';
import { tabClass, tabsClass } from '../../ui/tabs';
import styles from './AuthPage.module.css';
import { loginSchema, registerSchema, type LoginValues, type RegisterValues } from './schemas';

/** Puts the server's field errors on the form; returns whether any field got one. */
function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
) {
  const errors = serverFieldErrors(error);
  let applied = false;
  for (const field of fields) {
    if (errors[field]) {
      setError(field, { message: errors[field] });
      applied = true;
    }
  }
  return applied;
}

function LoginForm() {
  const loginMutation = useLogin();
  const form = useForm<LoginValues>({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } });
  const { errors, isSubmitting } = form.formState;

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      await loginMutation.mutateAsync(values);
      // GuestOnly takes the user back to the page they came from.
    } catch (error) {
      applyServerErrors(error, form.setError, ['email', 'password']);
    }
  });

  return (
    <form className={styles.form} onSubmit={onSubmit} noValidate>
      <Field label="E-mail" error={errors.email?.message}>
        <input
          className={inputClass}
          type="email"
          autoComplete="email"
          inputMode="email"
          placeholder="ty@example.com"
          {...form.register('email')}
        />
      </Field>
      <Field label="Hasło" error={errors.password?.message}>
        <input className={inputClass} type="password" autoComplete="current-password" {...form.register('password')} />
      </Field>
      {loginMutation.isError &&
        !(loginMutation.error instanceof ApiError && loginMutation.error.code === 'VALIDATION_ERROR') && (
          <InlineMessage tone="error">{messageFor(loginMutation.error)}</InlineMessage>
        )}
      <button type="submit" className={buttonClass('accent', { size: 'large', block: true })} disabled={isSubmitting}>
        {isSubmitting ? 'Logowanie…' : 'Zaloguj się'}
      </button>
    </form>
  );
}

function RegisterForm() {
  const registerMutation = useRegister();
  const form = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { displayName: '', email: '', password: '' },
  });
  const { errors, isSubmitting } = form.formState;

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      await registerMutation.mutateAsync(values);
    } catch (error) {
      if (error instanceof ApiError && error.code === 'EMAIL_TAKEN') {
        form.setError('email', { message: messageFor(error) });
        return;
      }
      applyServerErrors(error, form.setError, ['displayName', 'email', 'password']);
    }
  });

  const error = registerMutation.error;
  const showError =
    registerMutation.isError &&
    !(error instanceof ApiError && (error.code === 'VALIDATION_ERROR' || error.code === 'EMAIL_TAKEN'));

  return (
    <form className={styles.form} onSubmit={onSubmit} noValidate>
      <Field
        label="Nazwa"
        hint="Widzą ją organizatorzy kampanii, do których dołączysz."
        error={errors.displayName?.message}
      >
        <input
          className={inputClass}
          type="text"
          autoComplete="nickname"
          placeholder="np. Anna K."
          {...form.register('displayName')}
        />
      </Field>
      <Field label="E-mail" error={errors.email?.message}>
        <input
          className={inputClass}
          type="email"
          autoComplete="email"
          inputMode="email"
          placeholder="ty@example.com"
          {...form.register('email')}
        />
      </Field>
      <Field label="Hasło" hint="Co najmniej 8 znaków." error={errors.password?.message}>
        <input className={inputClass} type="password" autoComplete="new-password" {...form.register('password')} />
      </Field>
      {showError && <InlineMessage tone="error">{messageFor(error)}</InlineMessage>}
      <button type="submit" className={buttonClass('accent', { size: 'large', block: true })} disabled={isSubmitting}>
        {isSubmitting ? 'Zakładanie konta…' : 'Załóż konto'}
      </button>
    </form>
  );
}

/** Login and registration (UC01, UC02; mockup mobile-login): one page with two tabs. */
export function AuthPage({ mode }: { mode: 'login' | 'signup' }) {
  const location = useLocation();
  const navigate = useNavigate();
  const [, toggleTheme] = useTheme();
  // Read once: the note explains why the user is here, it does not follow later changes. Each tab
  // is its own instance (keyed routes), so going to registration and back does not show it again.
  const [expired] = useState(() => sessionExpired(location.state));

  // The note is shown once: the reason leaves the history entry, so a reload does not bring it back.
  useEffect(() => {
    if (sessionExpired(location.state)) {
      void navigate(location.pathname + location.search, { replace: true, state: withoutReason(location.state) });
    }
  }, [location, navigate]);

  return (
    <section className={styles.page}>
      <Link to="/campaigns" className={styles.back}>
        <ChevronLeft size={16} aria-hidden="true" />
        Wróć do mapy
      </Link>

      <span className={styles.tile} aria-hidden="true">
        <ShoppingBag size={24} />
      </span>
      <h1 className={styles.title}>Kupujcie razem, odbierajcie po sąsiedzku</h1>
      <p className={styles.lead}>
        Przeglądać kampanie możesz bez konta. Konto jest potrzebne, żeby dołączyć albo założyć własną.
      </p>

      {expired && mode === 'login' && <InlineMessage tone="info">Sesja wygasła. Zaloguj się ponownie.</InlineMessage>}

      <nav className={tabsClass(true)} aria-label="Konto">
        <Link
          to="/login"
          replace
          state={location.state}
          className={tabClass}
          aria-current={mode === 'login' ? 'page' : undefined}
        >
          Zaloguj się
        </Link>
        <Link
          to="/signup"
          replace
          state={location.state}
          className={tabClass}
          aria-current={mode === 'signup' ? 'page' : undefined}
        >
          Załóż konto
        </Link>
      </nav>

      {mode === 'login' ? <LoginForm key="login" /> : <RegisterForm key="signup" />}

      <button type="button" className={`${buttonClass('link')} ${styles.theme}`} onClick={toggleTheme}>
        Zmień motyw
      </button>
    </section>
  );
}
