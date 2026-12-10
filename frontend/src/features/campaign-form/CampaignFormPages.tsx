import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';

import { useCampaign, useCreateCampaign, useUpdateCampaign } from '../../api/campaigns';
import { ApiError } from '../../api/client';
import type { CampaignDetails } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { buttonClass } from '../../ui/button';
import { Notice } from '../../ui/Notice';
import { CampaignWizard } from './CampaignWizard';
import styles from './CampaignWizard.module.css';
import { emptyForm, formFromDetails, toRequest } from './convert';

/** New campaign (UC10); after saving, its details page. */
export function CreateCampaignPage() {
  const navigate = useNavigate();
  const create = useCreateCampaign();
  const initialValues = useMemo(() => emptyForm(), []);

  return (
    <CampaignWizard
      mode="create"
      initialValues={initialValues}
      cancelTo="/campaigns"
      onSubmit={async (values) => {
        const details = await create.mutateAsync(toRequest(values));
        navigate(`/campaign/${details.id}`, { replace: true });
      }}
    />
  );
}

/**
 * Editing (UC12) with the same form. The version the form was filled from is kept apart from the
 * cached details, so a refetch in the background cannot hide someone else's change (D05).
 */
export function EditCampaignPage() {
  const { id } = useParams();
  const query = useCampaign(id);

  if (query.isPending) {
    return <div className={styles.page} aria-busy="true" />;
  }
  if (query.isError) {
    const notFound = query.error instanceof ApiError && query.error.code === 'NOT_FOUND';
    return (
      <div className={styles.page}>
        <Notice
          role="alert"
          title={notFound ? 'Nie ma takiej kampanii' : 'Nie udało się wczytać kampanii'}
          actions={
            <Link to="/dashboard?tab=organizing" className={buttonClass('primary')}>
              Moje kampanie
            </Link>
          }
        >
          <p>{messageFor(query.error)}</p>
        </Notice>
      </div>
    );
  }

  const details = query.data;
  if (!details.isEditable) {
    return (
      <div className={styles.page}>
        <Notice
          title="Tej kampanii nie można już edytować"
          actions={
            <Link to={`/campaign/${details.id}`} className={buttonClass('primary')}>
              Zobacz kampanię
            </Link>
          }
        >
          <p>
            {details.isOrganizer
              ? 'Edytować można tylko otwartą kampanię, do której nikt jeszcze nie dołączył.'
              : 'Edytować może tylko organizator kampanii.'}
          </p>
        </Notice>
      </div>
    );
  }

  return <EditForm key={details.id} details={details} reload={async () => (await query.refetch()).data ?? null} />;
}

function EditForm({ details, reload }: { details: CampaignDetails; reload: () => Promise<CampaignDetails | null> }) {
  const navigate = useNavigate();
  const update = useUpdateCampaign(details.id);
  // Taken once: a refetch of the details must not move the version under the form.
  const [version, setVersion] = useState(details.version);
  const [initialValues] = useState(() => formFromDetails(details));

  return (
    <CampaignWizard
      mode="edit"
      initialValues={initialValues}
      cancelTo={`/campaign/${details.id}`}
      onSubmit={async (values) => {
        await update.mutateAsync(toRequest(values, version));
        navigate(`/campaign/${details.id}`, { replace: true });
      }}
      onReload={async () => {
        const fresh = await reload();
        if (!fresh || !fresh.isEditable) {
          // The page shows why it can no longer be edited.
          return null;
        }
        setVersion(fresh.version);
        return formFromDetails(fresh);
      }}
    />
  );
}
