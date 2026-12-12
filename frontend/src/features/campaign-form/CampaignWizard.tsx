import { zodResolver } from '@hookform/resolvers/zod';
import { Check } from 'lucide-react';
import { useMemo, useRef, useState } from 'react';
import { FormProvider, useForm, useWatch, type FieldErrors, type Path } from 'react-hook-form';
import { Link } from 'react-router';

import { ApiError } from '../../api/client';
import { messageFor } from '../../i18n/errors';
import { serverFieldErrors } from '../../lib/serverErrors';
import { useNow } from '../../lib/useDebounced';
import { buttonClass } from '../../ui/button';
import { InlineMessage } from '../../ui/Notice';
import { CampaignCard } from '../nearby/CampaignCard';
import { previewSummary } from './convert';
import { campaignFormSchema, STEP_FIELDS, stepOfField, type CampaignFormValues } from './schema';
import { StepPickup, StepProduct, StepSummary, StepTiers } from './Steps';
import { useImageUpload } from './useImageUpload';
import styles from './CampaignWizard.module.css';

const STEPS = [
  { name: 'Produkt', title: 'Produkt', lead: 'Nazwa, opis i zdjęcie, które zobaczą uczestnicy.' },
  {
    name: 'Progi i limity',
    title: 'Progi cenowe i limity',
    lead: 'Im więcej uczestników, tym niższa cena dla wszystkich.',
  },
  {
    name: 'Punkt i termin odbioru',
    title: 'Punkt i termin odbioru',
    lead: 'Gdzie i kiedy uczestnicy odbiorą zamówienie.',
  },
  { name: 'Podsumowanie', title: 'Podsumowanie', lead: 'Sprawdź dane, zanim inni je zobaczą.' },
] as const;

const LAST = STEPS.length - 1;
const PHOTO_NOT_SENT = 'Zdjęcie nie zostało wysłane. Spróbuj ponownie albo usuń je, aby zapisać kampanię bez zdjęcia.';

function Preview({ mode, localPhoto }: { mode: 'create' | 'edit'; localPhoto: string | null }) {
  const values = useWatch<CampaignFormValues>() as CampaignFormValues;
  const now = useNow();
  const summary = useMemo(() => previewSummary(values, now, localPhoto), [values, now, localPhoto]);
  return (
    <aside className={styles.preview} aria-label="Podgląd karty kampanii">
      <h2 className={styles.previewTitle}>Tak zobaczą to inni</h2>
      <div className={styles.previewCard}>
        <CampaignCard campaign={summary} now={now} preview />
      </div>
      <p className={styles.hint}>
        {mode === 'create'
          ? 'Po utworzeniu kampania od razu pojawi się na mapie. Edytować ją możesz, dopóki nikt nie dołączy.'
          : 'Zmiany zobaczą wszyscy od razu po zapisaniu.'}
      </p>
    </aside>
  );
}

interface Props {
  mode: 'create' | 'edit';
  initialValues: CampaignFormValues;
  /** Sends the form; resolves when saved (the page then moves on), rejects with the API error. */
  onSubmit: (values: CampaignFormValues) => Promise<void>;
  /** Edit only: loads the campaign again after a version conflict (D05); `null` when it can no longer be edited. */
  onReload?: () => Promise<CampaignFormValues | null>;
  cancelTo: string;
}

/** Campaign form in four steps (UC10–UC12; mockup desktop-create-campaign), also for editing. */
export function CampaignWizard({ mode, initialValues, onSubmit, onReload, cancelTo }: Props) {
  const schema = useMemo(() => campaignFormSchema(), []);
  const form = useForm<CampaignFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initialValues,
    mode: 'onTouched',
  });
  const [step, setStep] = useState(0);
  const [reached, setReached] = useState(mode === 'edit' ? LAST : 0);
  const [submitError, setSubmitError] = useState<{ text: string; conflict: boolean } | null>(null);
  const [reloading, setReloading] = useState(false);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const upload = useImageUpload((image) => {
    form.setValue('image', image, { shouldDirty: true });
    form.clearErrors('image');
    setSubmitError((current) => (current?.text === PHOTO_NOT_SENT ? null : current));
  });
  const image = useWatch({ control: form.control, name: 'image' });

  const goTo = (next: number) => {
    setStep(next);
    setReached((r) => Math.max(r, next));
    // The new step's heading gets the focus, so a screen reader announces where the user is.
    requestAnimationFrame(() => headingRef.current?.focus());
  };

  const next = async () => {
    const fields = STEP_FIELDS[step] as unknown as Path<CampaignFormValues>[];
    if (await form.trigger(fields, { shouldFocus: true })) {
      goTo(step + 1);
    }
  };

  const onValid = async (values: CampaignFormValues) => {
    setSubmitError(null);
    // A photo the server did not take must not disappear silently: the campaign would be saved without it.
    if (upload.state.status === 'failed') {
      setSubmitError({ text: PHOTO_NOT_SENT, conflict: false });
      goTo(0);
      return;
    }
    try {
      await onSubmit(values);
    } catch (error) {
      if (error instanceof ApiError && error.code === 'VALIDATION_ERROR') {
        const fields = serverFieldErrors(error);
        const paths = Object.keys(fields);
        paths.forEach((path) => {
          if (path) form.setError(path as Path<CampaignFormValues>, { message: fields[path] });
        });
        const firstStep = Math.min(LAST, ...paths.map(stepOfField));
        setSubmitError({ text: fields[''] ?? messageFor(error), conflict: false });
        if (firstStep < LAST) goTo(firstStep);
        return;
      }
      setSubmitError({
        text: messageFor(error),
        conflict: error instanceof ApiError && error.code === 'VERSION_CONFLICT',
      });
    }
  };

  // Fields checked only now (e.g. a deadline that passed while the form was open) take the user to their step.
  const onInvalid = (errors: FieldErrors<CampaignFormValues>) => {
    const first = Object.keys(errors)[0];
    if (first) goTo(Math.min(LAST, stepOfField(first)));
  };

  const reload = async () => {
    if (!onReload) return;
    setReloading(true);
    try {
      const values = await onReload();
      if (values) {
        upload.reset();
        form.reset(values);
        setSubmitError(null);
      }
    } finally {
      setReloading(false);
    }
  };

  const current = STEPS[step]!;
  const submitting = form.formState.isSubmitting;

  return (
    <FormProvider {...form}>
      <div className={styles.page}>
        <div className={styles.phoneTop}>
          <Link to={cancelTo} className={buttonClass('link')}>
            Anuluj
          </Link>
        </div>
        <h1 className={styles.title}>{mode === 'create' ? 'Nowa kampania' : 'Edycja kampanii'}</h1>

        <ol className={styles.steps} aria-label="Kroki">
          {STEPS.map((s, i) => (
            <li key={s.name}>
              <button
                type="button"
                className={styles.step}
                aria-current={i === step ? 'step' : undefined}
                data-done={i < step || (i <= reached && i !== step) || undefined}
                disabled={i > reached}
                onClick={() => goTo(i)}
              >
                <span className={styles.stepNumber} aria-hidden="true">
                  {i < step ? <Check size={14} /> : i + 1}
                </span>
                <span className={styles.stepName}>{s.name}</span>
              </button>
            </li>
          ))}
        </ol>

        <div className={styles.layout}>
          <form
            className={styles.card}
            noValidate
            onSubmit={(e) => {
              // Enter in a field moves to the next step; only the summary sends the form.
              if (step < LAST) {
                e.preventDefault();
                void next();
              } else {
                void form.handleSubmit(onValid, onInvalid)(e);
              }
            }}
          >
            <div className={styles.cardHead}>
              <h2 ref={headingRef} tabIndex={-1} className={styles.cardTitle}>
                <span className="visually-hidden">
                  Krok {step + 1} z {STEPS.length}:{' '}
                </span>
                {current.title}
              </h2>
              <p className={styles.lead}>{current.lead}</p>
            </div>

            {step === 0 && <StepProduct upload={upload} />}
            {step === 1 && <StepTiers />}
            {step === 2 && <StepPickup />}
            {step === 3 && <StepSummary goTo={goTo} photo={upload.preview ?? image?.thumbnailUrl ?? null} />}

            {submitError && (
              <InlineMessage tone="error">
                <span>{submitError.text}</span>
                {submitError.conflict && onReload && (
                  <button
                    type="button"
                    className={buttonClass('secondary', { size: 'small' })}
                    onClick={() => void reload()}
                    disabled={reloading}
                  >
                    {reloading ? 'Wczytywanie…' : 'Wczytaj kampanię ponownie'}
                  </button>
                )}
              </InlineMessage>
            )}

            <div className={styles.nav}>
              {step > 0 ? (
                <button
                  type="button"
                  className={buttonClass('secondary', { size: 'large' })}
                  onClick={() => goTo(step - 1)}
                >
                  Wstecz
                </button>
              ) : (
                <span />
              )}
              {/* Separate keys: reusing one element would turn "Dalej" into a submit button during its own click. */}
              {step < LAST ? (
                <button
                  key="next"
                  type="button"
                  className={buttonClass('accent', { size: 'large' })}
                  onClick={() => void next()}
                >
                  Dalej
                </button>
              ) : (
                <button
                  key="submit"
                  type="submit"
                  className={buttonClass('accent', { size: 'large' })}
                  disabled={submitting || upload.uploading}
                >
                  {upload.uploading
                    ? 'Wysyłanie zdjęcia…'
                    : submitting
                      ? 'Zapisywanie…'
                      : mode === 'create'
                        ? 'Utwórz kampanię'
                        : 'Zapisz zmiany'}
                </button>
              )}
            </div>
          </form>

          <Preview mode={mode} localPhoto={upload.preview} />
        </div>
      </div>
    </FormProvider>
  );
}
