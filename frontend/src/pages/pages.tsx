import { Illustration } from '../ui/Illustration';
import { PlaceholderPage } from './PlaceholderPage';

export function NotFoundPage() {
  return (
    <PlaceholderPage title="Tej strony tu nie ma" illustration={<Illustration kind="notFound" />}>
      Link może być niepełny albo strona już zniknęła. Kampanie w okolicy są na mapie.
    </PlaceholderPage>
  );
}
