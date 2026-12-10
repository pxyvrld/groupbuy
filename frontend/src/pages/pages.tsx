import { PlaceholderPage } from './PlaceholderPage';

export function CampaignDetailsPage() {
  return (
    <PlaceholderPage title="Szczegóły kampanii">
      Tu zobaczysz progi cenowe, punkt odbioru na mapie i dołączysz do kampanii.
    </PlaceholderPage>
  );
}

export function DashboardPage() {
  return (
    <PlaceholderPage title="Moje kampanie">
      Tu znajdziesz kampanie, które organizujesz, i te, w których uczestniczysz.
    </PlaceholderPage>
  );
}

export function CreateCampaignPage() {
  return (
    <PlaceholderPage title="Utwórz kampanię">
      Tu założysz kampanię: produkt, progi cenowe, punkt i termin odbioru.
    </PlaceholderPage>
  );
}

export function LoginPage() {
  return (
    <PlaceholderPage title="Logowanie">
      Logowanie będzie dostępne wkrótce. Kampanie w okolicy przeglądasz bez konta.
    </PlaceholderPage>
  );
}

export function SignUpPage() {
  return (
    <PlaceholderPage title="Załóż konto">
      Rejestracja będzie dostępna wkrótce. Kampanie w okolicy przeglądasz bez konta.
    </PlaceholderPage>
  );
}

export function NotFoundPage() {
  return <PlaceholderPage title="Nie ma takiej strony">Sprawdź adres albo wróć do wyszukiwania.</PlaceholderPage>;
}
