import { Fragment, useEffect, useState, type FormEvent, type ReactNode } from "react";
import { ApiError, api } from "./api";
import { TUNISIAN_CITIES, VEHICLE_TYPES, vehicleTypeLabel, type VehicleType } from "./data/transport";
import type {
  AdminReservation,
  ManagedTrip,
  PartnerAccount,
  PartnerBooking,
  Session,
} from "./types";

function partnerErrorMessage(cause: unknown, fallback: string) {
  if (cause instanceof ApiError && cause.status === 401) {
    return "Votre session a été invalidée ou a expiré. Déconnectez-vous puis reconnectez-vous avec votre compte partenaire.";
  }
  if (cause instanceof ApiError && cause.status === 403) {
    return "Cette session ne contient pas les droits partenaire attendus. Déconnectez-vous puis reconnectez-vous avec le compte partenaire. Si le problème persiste, demandez à l’administrateur de vérifier le compte.";
  }
  return cause instanceof Error ? cause.message : fallback;
}

type TripDraft = {
  origin: string;
  destination: string;
  departureAt: string;
  arrivalAt: string;
  price: number;
  vehicleType: VehicleType;
  capacity?: number;
};

function money(amount: number) {
  return new Intl.NumberFormat("fr-TN", {
    style: "currency",
    currency: "TND",
    maximumFractionDigits: 2,
  }).format(amount);
}

function dateTime(value: string) {
  return new Intl.DateTimeFormat("fr-TN", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(new Date(value));
}

function localDateTime(value?: string) {
  const date = value ? new Date(value) : new Date(Date.now() + 60 * 60 * 1000);
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset());
  return date.toISOString().slice(0, 16);
}

function tripPayload(draft: TripDraft) {
  return {
    ...draft,
    departureAt: new Date(draft.departureAt).toISOString(),
    arrivalAt: new Date(draft.arrivalAt).toISOString(),
  };
}

function Status({ state, children }: { state: string; children: ReactNode }) {
  return <span className={`status-pill status-${state.toLowerCase()}`}>{children}</span>;
}

function TripForm({
  trip,
  busy,
  onSave,
  onCancel,
}: {
  trip?: ManagedTrip;
  busy: boolean;
  onSave: (draft: TripDraft) => Promise<void>;
  onCancel?: () => void;
}) {
  const [vehicleType, setVehicleType] = useState<VehicleType>(trip?.vehicleType ?? "BUS");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const capacityValue = form.get("capacity");
    await onSave({
      origin: String(form.get("origin") ?? "").trim(),
      destination: String(form.get("destination") ?? "").trim(),
      departureAt: String(form.get("departureAt") ?? ""),
      arrivalAt: String(form.get("arrivalAt") ?? ""),
      price: Number(form.get("price")),
      vehicleType,
      ...(capacityValue === null ? {} : { capacity: Number(capacityValue) }),
    });
  }

  return (
    <form className="trip-editor" onSubmit={(event) => void submit(event)}>
      <label className="field">
        <span className="field-label">DÉPART</span>
        <select name="origin" defaultValue={trip?.origin ?? ""} required>
          <option value="" disabled>Choisir une ville</option>
          {TUNISIAN_CITIES.map((city) => <option key={city} value={city}>{city}</option>)}
          {trip?.origin && !TUNISIAN_CITIES.some((city) => city === trip.origin) && (
            <option value={trip.origin}>{trip.origin} (ville actuelle)</option>
          )}
        </select>
      </label>
      <label className="field">
        <span className="field-label">ARRIVÉE</span>
        <select name="destination" defaultValue={trip?.destination ?? ""} required>
          <option value="" disabled>Choisir une ville</option>
          {TUNISIAN_CITIES.map((city) => <option key={city} value={city}>{city}</option>)}
          {trip?.destination && !TUNISIAN_CITIES.some((city) => city === trip.destination) && (
            <option value={trip.destination}>{trip.destination} (ville actuelle)</option>
          )}
        </select>
      </label>
      <label className="field">
        <span className="field-label">DÉPART LE</span>
        <input name="departureAt" type="datetime-local" defaultValue={localDateTime(trip?.departureAt)} required />
      </label>
      <label className="field">
        <span className="field-label">ARRIVÉE LE</span>
        <input name="arrivalAt" type="datetime-local" defaultValue={localDateTime(trip?.arrivalAt)} required />
      </label>
      <label className="field">
        <span className="field-label">PRIX · TND</span>
        <input name="price" type="number" min="0" step="0.01" defaultValue={trip?.price ?? ""} required />
      </label>
      <label className="field">
        <span className="field-label">TYPE DE VÉHICULE</span>
        <select
          name="vehicleType"
          value={vehicleType}
          onChange={(event) => {
            const selected = VEHICLE_TYPES.find((option) => option.value === event.target.value);
            if (selected) setVehicleType(selected.value);
          }}
          required
        >
          {VEHICLE_TYPES.map((option) => (
            <option key={option.value} value={option.value}>{option.label}</option>
          ))}
        </select>
      </label>
      {trip ? (
        <p className="trip-capacity-note">Capacité fixée à {trip.capacity} places après publication.</p>
      ) : (
        <label className="field">
          <span className="field-label">CAPACITÉ</span>
          <input name="capacity" type="number" min="1" defaultValue="50" required />
        </label>
      )}
      <div className="trip-editor-actions">
        <button className="button button-primary" type="submit" disabled={busy}>
          {busy ? "Enregistrement…" : trip ? "Enregistrer" : "Publier le voyage"}
        </button>
        {onCancel && <button className="text-button" type="button" onClick={onCancel}>Annuler</button>}
      </div>
    </form>
  );
}

function TripTable({
  trips,
  admin,
  editingId,
  retiringId,
  busy,
  onEdit,
  onRetire,
  onUpdate,
  onCancelEdit,
}: {
  trips: ManagedTrip[];
  admin: boolean;
  editingId: string | null;
  retiringId: string | null;
  busy: boolean;
  onEdit: (trip: ManagedTrip) => void;
  onRetire: (id: string) => void;
  onUpdate: (id: string, draft: TripDraft) => Promise<void>;
  onCancelEdit: () => void;
}) {
  if (trips.length === 0) {
    return <p className="dashboard-empty">Aucun voyage pour le moment. Les voyages publiés apparaîtront ici.</p>;
  }

  return (
    <div className="table-scroll">
      <table className="dashboard-table">
        <thead>
          <tr>
            <th scope="col">Voyage</th>
            {admin && <th scope="col">Partenaire</th>}
            <th scope="col">Véhicule</th>
            <th scope="col">Départ</th>
            <th scope="col">Places</th>
            <th scope="col">Tarif</th>
            <th scope="col">État</th>
            <th scope="col"><span className="visually-hidden">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          {trips.map((trip) => (
            <Fragment key={trip.id}>
              <tr>
                <td>
                  <strong>{trip.origin} → {trip.destination}</strong>
                  <span className="table-secondary">{trip.id}</span>
                </td>
                {admin && <td>{trip.partnerCode}</td>}
                <td>{vehicleTypeLabel(trip.vehicleType)}</td>
                <td>{dateTime(trip.departureAt)}</td>
                <td>{trip.availablePlaces} / {trip.capacity}</td>
                <td>{money(trip.price)}</td>
                <td><Status state={trip.active ? "confirmee" : "annulee"}>{trip.active ? "Publié" : "Retiré"}</Status></td>
                <td className="table-actions">
                  {trip.active && editingId !== trip.id && (
                    <>
                      <button className="text-button" type="button" onClick={() => onEdit(trip)}>Modifier</button>
                      {retiringId === trip.id ? (
                        <span className="confirm-retire">
                          Retirer ?
                          <button className="text-button danger-text" type="button" onClick={() => onRetire(trip.id)}>Oui</button>
                          <button className="text-button" type="button" onClick={() => onRetire("")}>Non</button>
                        </span>
                      ) : (
                        <button className="text-button danger-text" type="button" onClick={() => onRetire(trip.id)}>Retirer</button>
                      )}
                    </>
                  )}
                </td>
              </tr>
              {editingId === trip.id && (
                <tr>
                  <td colSpan={admin ? 8 : 7} className="editor-cell">
                    <TripForm
                      key={trip.id}
                      trip={trip}
                      busy={busy}
                      onSave={(draft) => onUpdate(trip.id, draft)}
                      onCancel={onCancelEdit}
                    />
                  </td>
                </tr>
              )}
            </Fragment>
          ))}
        </tbody>
      </table>
    </div>
  );
}

type AdminTab = "trips" | "reservations" | "partners";

export function AdminDashboard({ session }: { session: Session }) {
  const [tab, setTab] = useState<AdminTab>("trips");
  const [trips, setTrips] = useState<ManagedTrip[]>([]);
  const [reservations, setReservations] = useState<AdminReservation[]>([]);
  const [partners, setPartners] = useState<PartnerAccount[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [retiringId, setRetiringId] = useState<string | null>(null);

  async function refresh() {
    setLoading(true);
    setError("");
    try {
      const [tripRows, reservationRows, partnerRows] = await Promise.all([
        api.getManagedTrips(session.token),
        api.getAdminReservations(session.token),
        api.getPartnerAccounts(session.token),
      ]);
      setTrips(tripRows);
      setReservations(reservationRows);
      setPartners(partnerRows);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Impossible de charger l’administration.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void refresh();
  }, [session.token]);

  async function saveTrip(id: string, draft: TripDraft) {
    setBusy(true);
    setError("");
    try {
      await api.updateManagedTrip(id, tripPayload(draft), session.token);
      setEditingId(null);
      setNotice("Le voyage a été mis à jour.");
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Impossible de modifier le voyage.");
    } finally {
      setBusy(false);
    }
  }

  async function retireTrip(id: string) {
    if (!id) {
      setRetiringId(null);
      return;
    }
    setBusy(true);
    setError("");
    try {
      await api.retireManagedTrip(id, session.token);
      setRetiringId(null);
      setNotice("Le voyage a été retiré sans supprimer son historique.");
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Impossible de retirer le voyage.");
    } finally {
      setBusy(false);
    }
  }

  async function createPartner(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setBusy(true);
    setError("");
    try {
      await api.createPartner({
        prenom: String(form.get("firstName") ?? "").trim(),
        nom: String(form.get("lastName") ?? "").trim(),
        email: String(form.get("email") ?? "").trim(),
        password: String(form.get("password") ?? ""),
        partnerCode: String(form.get("partnerCode") ?? "").trim(),
      }, session.token);
      formElement.reset();
      setNotice("Le compte partenaire a été créé. Transmettez ses identifiants de manière sécurisée.");
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Impossible de créer le compte partenaire.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="content-page dashboard-page">
      <div className="dashboard-heading">
        <div>
          <h1>Administration<span className="hero-period">.</span></h1>
          <p>Suivez les voyages, les réservations et les comptes partenaires.</p>
        </div>
        <button className="button button-outline" type="button" onClick={() => void refresh()} disabled={loading}>
          {loading ? "Actualisation…" : "Actualiser"}
        </button>
      </div>
      {notice && <div className="notice" role="status">{notice}</div>}
      {error && <div className="error-banner" role="alert">{error}</div>}
      <div className="dashboard-summary" aria-label="Résumé de l’activité">
        <div><strong>{trips.filter((trip) => trip.active).length}</strong><span>voyages publiés</span></div>
        <div><strong>{reservations.length}</strong><span>réservations</span></div>
        <div><strong>{reservations.filter((reservation) => reservation.billet).length}</strong><span>billets émis</span></div>
        <div><strong>{partners.length}</strong><span>partenaires</span></div>
      </div>
      <nav className="dashboard-tabs" aria-label="Sections d’administration">
        <button className={tab === "trips" ? "dashboard-tab selected" : "dashboard-tab"} onClick={() => setTab("trips")}>Voyages</button>
        <button className={tab === "reservations" ? "dashboard-tab selected" : "dashboard-tab"} onClick={() => setTab("reservations")}>Réservations et billets</button>
        <button className={tab === "partners" ? "dashboard-tab selected" : "dashboard-tab"} onClick={() => setTab("partners")}>Partenaires</button>
      </nav>
      {loading && <p className="loading-copy">Chargement des données…</p>}
      {!loading && tab === "trips" && (
        <section className="dashboard-section">
          <div className="dashboard-section-heading">
            <h2>Tous les voyages</h2>
            <p>Les partenaires publient leurs voyages; l’administration peut les modifier ou les retirer.</p>
          </div>
          <TripTable
            trips={trips}
            admin
            editingId={editingId}
            retiringId={retiringId}
            busy={busy}
            onEdit={(trip) => setEditingId(trip.id)}
            onRetire={(id) => {
              if (!id) setRetiringId(null);
              else if (retiringId === id) void retireTrip(id);
              else setRetiringId(id);
            }}
            onUpdate={saveTrip}
            onCancelEdit={() => setEditingId(null)}
          />
        </section>
      )}
      {!loading && tab === "reservations" && (
        <section className="dashboard-section">
          <div className="dashboard-section-heading">
            <h2>Réservations et billets</h2>
            <p>Vue complète des voyageurs, statuts et billets émis.</p>
          </div>
          {reservations.length === 0 ? <p className="dashboard-empty">Aucune réservation enregistrée.</p> : (
            <div className="table-scroll">
              <table className="dashboard-table">
                <thead><tr>
                  <th scope="col">Voyageur</th><th scope="col">Voyage</th><th scope="col">Réservation</th>
                  <th scope="col">Places</th><th scope="col">Montant</th><th scope="col">État</th><th scope="col">Billet</th>
                </tr></thead>
                <tbody>{reservations.map((reservation) => (
                  <tr key={reservation.id}>
                    <td>
                      <strong>{reservation.voyageurPrenom} {reservation.voyageurNom}</strong>
                      <span className="table-secondary">{reservation.voyageurEmail}</span>
                    </td>
                    <td>{reservation.trajetId}</td>
                    <td><span className="table-secondary">{reservation.id}</span><span className="table-secondary">{dateTime(reservation.createdAt)}</span></td>
                    <td>{reservation.nbPlaces}</td>
                    <td>{money(reservation.montant)}</td>
                    <td><Status state={reservation.statut.toLowerCase()}>{reservation.statut.replace(/_/g, " ")}</Status></td>
                    <td>{reservation.billet ? (
                      <details className="ticket-details">
                        <summary>{reservation.billet.numero}</summary>
                        <code>{reservation.billet.qrCode}</code>
                      </details>
                    ) : "—"}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </section>
      )}
      {!loading && tab === "partners" && (
        <section className="dashboard-section">
          <div className="dashboard-section-heading">
            <h2>Comptes partenaires</h2>
            <p>Chaque compte est lié à un code partenaire unique.</p>
          </div>
          <form className="partner-create-form" onSubmit={(event) => void createPartner(event)}>
            <label className="field"><span className="field-label">PRÉNOM</span><input name="firstName" required minLength={2} maxLength={50} /></label>
            <label className="field"><span className="field-label">NOM</span><input name="lastName" required minLength={2} maxLength={50} /></label>
            <label className="field"><span className="field-label">E-MAIL</span><input name="email" type="email" required /></label>
            <label className="field"><span className="field-label">CODE PARTENAIRE</span><input name="partnerCode" required minLength={2} maxLength={128} pattern="[A-Za-z0-9][A-Za-z0-9_-]{1,127}" /></label>
            <label className="field"><span className="field-label">MOT DE PASSE TEMPORAIRE · 12 CARACTÈRES MINIMUM</span><input name="password" type="password" required minLength={12} maxLength={72} autoComplete="new-password" /></label>
            <button className="button button-primary" type="submit" disabled={busy}>{busy ? "Création…" : "Créer le compte"}</button>
          </form>
          {partners.length === 0 ? <p className="dashboard-empty">Aucun compte partenaire. Créez-en un avec le formulaire.</p> : (
            <div className="table-scroll">
              <table className="dashboard-table">
                <thead><tr><th scope="col">Partenaire</th><th scope="col">Code</th><th scope="col">E-mail</th></tr></thead>
                <tbody>{partners.map((partner) => (
                  <tr key={partner.id}>
                    <td><strong>{partner.prenom} {partner.nom}</strong></td>
                    <td>{partner.partnerCode}</td>
                    <td>{partner.email}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </section>
  );
}

type PartnerTab = "trips" | "bookings";

export function PartnerDashboard({ session }: { session: Session }) {
  const [tab, setTab] = useState<PartnerTab>("trips");
  const [trips, setTrips] = useState<ManagedTrip[]>([]);
  const [bookings, setBookings] = useState<PartnerBooking[]>([]);
  const [showCreate, setShowCreate] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [retiringId, setRetiringId] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  async function refresh() {
    setLoading(true);
    setError("");
    try {
      const tripRows = await api.getManagedTrips(session.token);
      const bookingRows = await Promise.all(
        tripRows.map((trip) => api.getTripBookings(trip.id, session.token)),
      );
      setTrips(tripRows);
      setBookings(bookingRows.flat());
    } catch (cause) {
      setError(partnerErrorMessage(cause, "Impossible de charger l’espace partenaire."));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void refresh();
  }, [session.token]);

  async function createTrip(draft: TripDraft) {
    if (draft.capacity === undefined) return;
    setBusy(true);
    setError("");
    try {
      await api.createManagedTrip({ ...tripPayload(draft), capacity: draft.capacity }, session.token);
      setShowCreate(false);
      setNotice("Votre voyage est publié et disponible à la réservation.");
      await refresh();
    } catch (cause) {
      setError(partnerErrorMessage(cause, "Impossible de publier le voyage."));
    } finally {
      setBusy(false);
    }
  }

  async function updateTrip(id: string, draft: TripDraft) {
    setBusy(true);
    setError("");
    try {
      await api.updateManagedTrip(id, tripPayload(draft), session.token);
      setEditingId(null);
      setNotice("Les informations du voyage ont été mises à jour.");
      await refresh();
    } catch (cause) {
      setError(partnerErrorMessage(cause, "Impossible de modifier le voyage."));
    } finally {
      setBusy(false);
    }
  }

  async function retireTrip(id: string) {
    if (!id) {
      setRetiringId(null);
      return;
    }
    setBusy(true);
    setError("");
    try {
      await api.retireManagedTrip(id, session.token);
      setRetiringId(null);
      setNotice("Le voyage a été retiré. Son historique et ses réservations sont conservés.");
      await refresh();
    } catch (cause) {
      setError(partnerErrorMessage(cause, "Impossible de retirer le voyage."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="content-page dashboard-page">
      <div className="dashboard-heading">
        <div>
          <h1>Espace partenaire<span className="hero-period">.</span></h1>
          <p>Publiez vos voyages et consultez les réservations qui vous concernent.</p>
        </div>
        <button className="button button-outline" type="button" onClick={() => void refresh()} disabled={loading}>
          {loading ? "Actualisation…" : "Actualiser"}
        </button>
      </div>
      {notice && <div className="notice" role="status">{notice}</div>}
      {error && <div className="error-banner" role="alert">{error}</div>}
      <div className="dashboard-summary" aria-label="Résumé des voyages">
        <div><strong>{trips.filter((trip) => trip.active).length}</strong><span>voyages publiés</span></div>
        <div><strong>{bookings.filter((booking) => booking.status === "CONFIRMEE").length}</strong><span>réservations confirmées</span></div>
        <div><strong>{trips.reduce((total, trip) => total + trip.availablePlaces, 0)}</strong><span>places disponibles</span></div>
      </div>
      <nav className="dashboard-tabs" aria-label="Sections partenaire">
        <button className={tab === "trips" ? "dashboard-tab selected" : "dashboard-tab"} onClick={() => setTab("trips")}>Mes voyages</button>
        <button className={tab === "bookings" ? "dashboard-tab selected" : "dashboard-tab"} onClick={() => setTab("bookings")}>Réservations</button>
      </nav>
      {!loading && tab === "trips" && (
        <section className="dashboard-section">
          <div className="dashboard-section-heading">
            <h2>Vos voyages</h2>
            {!showCreate && <button className="button button-primary" type="button" onClick={() => setShowCreate(true)}>Publier un voyage</button>}
          </div>
          {showCreate && (
            <div className="trip-form-section">
              <h3>Nouveau voyage</h3>
              <TripForm key="new-trip" busy={busy} onSave={createTrip} onCancel={() => setShowCreate(false)} />
            </div>
          )}
          <TripTable
            trips={trips}
            admin={false}
            editingId={editingId}
            retiringId={retiringId}
            busy={busy}
            onEdit={(trip) => { setShowCreate(false); setEditingId(trip.id); }}
            onRetire={(id) => {
              if (!id) setRetiringId(null);
              else if (retiringId === id) void retireTrip(id);
              else setRetiringId(id);
            }}
            onUpdate={updateTrip}
            onCancelEdit={() => setEditingId(null)}
          />
        </section>
      )}
      {!loading && tab === "bookings" && (
        <section className="dashboard-section">
          <div className="dashboard-section-heading">
            <h2>Réservations de vos voyages</h2>
            <p>Les coordonnées ne sont affichées qu’au partenaire du voyage.</p>
          </div>
          {bookings.length === 0 ? <p className="dashboard-empty">Aucune réservation associée à vos voyages.</p> : (
            <div className="table-scroll">
              <table className="dashboard-table">
                <thead><tr>
                  <th scope="col">Voyageur</th><th scope="col">Voyage</th><th scope="col">Référence</th>
                  <th scope="col">Places</th><th scope="col">Contact</th><th scope="col">État</th>
                </tr></thead>
                <tbody>{bookings.map((booking) => (
                  <tr key={booking.partnerReference}>
                    <td><strong>{booking.travelerFirstName} {booking.travelerLastName}</strong></td>
                    <td>{booking.tripId}</td>
                    <td>{booking.partnerReference}</td>
                    <td>{booking.numberOfPlaces}</td>
                    <td>
                      <a href={`mailto:${booking.travelerEmail}`}>{booking.travelerEmail}</a>
                      {booking.travelerPhone && <span className="table-secondary">{booking.travelerPhone}</span>}
                    </td>
                    <td><Status state={booking.status.toLowerCase()}>{booking.status}</Status></td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </section>
      )}
      {loading && <p className="loading-copy">Chargement de vos voyages…</p>}
    </section>
  );
}
