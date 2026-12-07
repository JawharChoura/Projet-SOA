import { useState, type FormEvent } from "react";
import { ApiError, api, readSession, saveSession } from "./api";
import { AdminDashboard, PartnerDashboard } from "./ManagementDashboard";
import { TUNISIAN_CITIES, vehicleTypeLabel } from "./data/transport";
import type { Reservation, Session, Ticket, TravelerProfile, Trip } from "./types";

type View = "search" | "reservations" | "profile" | "auth" | "admin" | "partner";
type AuthMode = "login" | "register";

function homeView(session: Session | null): View {
  if (session?.user.roles.includes("ADMIN")) return "admin";
  if (session?.user.roles.includes("PARTNER")) return "partner";
  return "search";
}

function tomorrow() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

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

function statusLabel(status: string) {
  const labels: Record<string, string> = {
    EN_ATTENTE: "En attente",
    CONFIRMEE: "Confirmée",
    ANNULEE: "Annulée",
    EXPIREE: "Expirée",
  };
  return labels[status] ?? status;
}

export default function App() {
  const [session, setSession] = useState<Session | null>(() => readSession());
  const [view, setView] = useState<View>(() => homeView(readSession()));
  const [authMode, setAuthMode] = useState<AuthMode>("login");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [origin, setOrigin] = useState("Tunis");
  const [destination, setDestination] = useState("Sfax");
  const [travelDate, setTravelDate] = useState(tomorrow);
  const [trips, setTrips] = useState<Trip[]>([]);
  const [searched, setSearched] = useState(false);
  const [selectedTrip, setSelectedTrip] = useState<Trip | null>(null);
  const [places, setPlaces] = useState(1);
  const [reservationId, setReservationId] = useState("");
  const [reservation, setReservation] = useState<Reservation | null>(null);
  const [ticket, setTicket] = useState<Ticket | null>(null);
  const [profile, setProfile] = useState<TravelerProfile | null>(null);

  async function perform(action: () => Promise<void>) {
    setLoading(true);
    setError("");
    setNotice("");
    try {
      await action();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Une erreur inattendue est survenue.");
    } finally {
      setLoading(false);
    }
  }

  async function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await perform(async () => {
      const results = await api.searchTrips({
        origine: origin.trim(),
        destination: destination.trim(),
        date: travelDate,
      });
      setTrips(results);
      setSearched(true);
      setSelectedTrip(null);
    });
  }

  async function authenticate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const email = String(form.get("email") ?? "").trim();
    const password = String(form.get("password") ?? "");

    await perform(async () => {
      const result = authMode === "register"
        ? await api.register({
          email,
          password,
          nom: String(form.get("nom") ?? "").trim(),
          prenom: String(form.get("prenom") ?? "").trim(),
          telephone: String(form.get("telephone") ?? "").trim() || undefined,
        })
        : await api.login({ email, password });
      const nextSession = { token: result.token, user: result.user };
      saveSession(nextSession);
      setSession(nextSession);
      setView(selectedTrip ? "reservations" : homeView(nextSession));
      setNotice(`Bienvenue${result.user.prenom ? `, ${result.user.prenom}` : ""} !`);
    });
  }

  async function chooseTrip(trip: Trip) {
    setSelectedTrip(trip);
    setPlaces(1);
    if (!session) {
      setAuthMode("login");
      setView("auth");
      setNotice("Connectez-vous pour réserver ce trajet.");
      return;
    }
    await perform(async () => {
      const availability = await api.getAvailability(trip.id);
      setSelectedTrip({ ...trip, placesDisponibles: availability.placesDisponibles });
      setView("reservations");
      if (availability.placesDisponibles === 0) {
        setError("Il n’y a plus de place disponible sur ce trajet.");
      }
    });
  }

  async function createReservation(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!session || !selectedTrip) return;

    await perform(async () => {
      const created = await api.createReservation({
        trajetId: selectedTrip.id,
        nbPlaces: places,
        nom: session.user.nom,
        prenom: session.user.prenom,
        telephone: session.user.telephone,
      }, session.token);
      setReservation(created);
      setReservationId(created.id);
      setTicket(null);
      setView("reservations");
      setNotice("Votre place est retenue pendant 10 minutes. Confirmez pour émettre le billet.");
    });
  }

  async function lookupReservation(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!session) {
      setAuthMode("login");
      setView("auth");
      setNotice("Connectez-vous pour consulter une réservation.");
      return;
    }

    await perform(async () => {
      const found = await api.getReservation(reservationId.trim(), session.token);
      setReservation(found);
      setTicket(null);
      if (found.statut === "CONFIRMEE") {
        setTicket(await api.getTicket(found.id, session.token));
      }
    });
  }

  async function confirmReservation() {
    if (!session || !reservation) return;
    await perform(async () => {
      const confirmed = await api.confirmReservation(reservation.id, session.token);
      setReservation(confirmed);
      setTicket(await api.getTicket(confirmed.id, session.token));
      setNotice("Réservation confirmée. Votre billet est prêt.");
    });
  }

  async function cancelReservation() {
    if (!session || !reservation) return;
    await perform(async () => {
      await api.cancelReservation(reservation.id, session.token);
      setReservation({ ...reservation, statut: "ANNULEE" });
      setTicket(null);
      setNotice("La réservation a été annulée.");
    });
  }

  async function showProfile() {
    setView("profile");
    setProfile(null);
    if (!session) {
      setAuthMode("login");
      setNotice("Connectez-vous pour consulter votre profil.");
      return;
    }
    await perform(async () => {
      try {
        setProfile(await api.getProfile(session.token));
      } catch (cause) {
        if (cause instanceof ApiError && cause.status === 404) {
          setProfile({
            id: "",
            userId: session.user.id,
            nom: session.user.nom,
            prenom: session.user.prenom,
            email: session.user.email,
            telephone: session.user.telephone,
          });
          setNotice("Votre profil voyageur sera complété lors de votre première réservation.");
          return;
        }
        throw cause;
      }
    });
  }

  function signOut() {
    saveSession(null);
    setSession(null);
    setProfile(null);
    setReservation(null);
    setTicket(null);
    setView("search");
    setNotice("Vous êtes déconnecté.");
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#" onClick={() => setView("search")} aria-label="Billetterie, accueil">
          <span className="brand-mark">B</span>
          <span>billetterie<span className="brand-dot">.</span></span>
        </a>
        <nav className="main-nav" aria-label="Navigation principale">
          <button className={view === "search" ? "nav-link active" : "nav-link"} onClick={() => setView("search")}>
            Explorer
          </button>
          {session?.user.roles.includes("ADMIN") ? (
            <button className={view === "admin" ? "nav-link active" : "nav-link"} onClick={() => setView("admin")}>
              Administration
            </button>
          ) : session?.user.roles.includes("PARTNER") ? (
            <button className={view === "partner" ? "nav-link active" : "nav-link"} onClick={() => setView("partner")}>
              Espace partenaire
            </button>
          ) : (
            <button
              className={view === "reservations" ? "nav-link active" : "nav-link"}
              onClick={() => { setView("reservations"); setError(""); }}
            >
              Mes réservations
            </button>
          )}
          {session && !session.user.roles.includes("ADMIN") && !session.user.roles.includes("PARTNER") && (
            <button className={view === "profile" ? "nav-link active" : "nav-link"} onClick={() => void showProfile()}>
              Mon profil
            </button>
          )}
        </nav>
        <div className="account-actions">
          {session ? (
            <>
              <span className="welcome-name">Bonjour, {session.user.prenom || session.user.email}</span>
              <button className="button button-outline button-small" onClick={signOut}>Déconnexion</button>
            </>
          ) : (
            <button className="button button-dark button-small" onClick={() => { setAuthMode("login"); setView("auth"); }}>
              Se connecter
            </button>
          )}
        </div>
      </header>

      <main>
        {view === "admin" && session?.user.roles.includes("ADMIN") && <AdminDashboard session={session} />}
        {view === "partner" && session?.user.roles.includes("PARTNER") && <PartnerDashboard session={session} />}
        {view === "search" && (
          <>
            <section className="hero">
              <div className="hero-copy">
                <span className="eyebrow"><span className="eyebrow-dot" /> VOS VOYAGES, EN TOUTE SIMPLICITÉ</span>
                <h1>La route vous<br />appartient<span className="hero-period">.</span></h1>
                <p>Le prochain départ vers vos envies est à portée de clic.</p>
                <div className="hero-proof">
                  <span><span className="proof-check">✓</span> Réservation simple</span>
                  <span><span className="proof-check">✓</span> Billet instantané</span>
                </div>
              </div>
              <div className="hero-art" aria-hidden="true">
                <div className="sun-disc" />
                <div className="route-line route-line-one" />
                <div className="route-line route-line-two" />
                <div className="hero-orbit"><span>✦</span></div>
                <div className="hero-ticket">
                  <span className="ticket-icon">↗</span>
                  <span className="ticket-mini-label">PROCHAIN VOYAGE</span>
                  <strong>Tunis <span>→</span> Sfax</strong>
                  <small>Votre aventure commence ici</small>
                </div>
                <span className="art-star star-one">✳</span>
                <span className="art-star star-two">✦</span>
              </div>
            </section>

            <section className="search-wrap" aria-label="Recherche de trajet">
              <form className="search-card" onSubmit={(event) => void search(event)}>
                <div className="search-heading">
                  <div>
                    <span className="section-kicker">PLANIFIEZ VOTRE DÉPART</span>
                    <h2>Où souhaitez-vous aller ?</h2>
                  </div>
                  <span className="search-step">01 <span>/</span> 03</span>
                </div>
                <div className="search-fields">
                  <label className="field">
                    <span className="field-label">DÉPART DE</span>
                    <span className="input-with-icon"><span className="field-icon">⌖</span>
                      <select value={origin} onChange={(event) => setOrigin(event.target.value)} required>
                        {TUNISIAN_CITIES.map((city) => <option key={city} value={city}>{city}</option>)}
                      </select>
                    </span>
                  </label>
                  <button
                    type="button"
                    className="swap-button"
                    aria-label="Inverser les villes"
                    onClick={() => { setOrigin(destination); setDestination(origin); }}
                  >⇄</button>
                  <label className="field">
                    <span className="field-label">ARRIVÉE À</span>
                    <span className="input-with-icon"><span className="field-icon">⌖</span>
                      <select value={destination} onChange={(event) => setDestination(event.target.value)} required>
                        {TUNISIAN_CITIES.map((city) => <option key={city} value={city}>{city}</option>)}
                      </select>
                    </span>
                  </label>
                  <label className="field date-field">
                    <span className="field-label">DATE DU VOYAGE</span>
                    <span className="input-with-icon"><span className="field-icon">▦</span>
                      <input type="date" value={travelDate} onChange={(event) => setTravelDate(event.target.value)} required />
                    </span>
                  </label>
                  <button className="button button-primary search-button" type="submit" disabled={loading}>
                    {loading ? "Recherche…" : "Rechercher"} <span aria-hidden="true">→</span>
                  </button>
                </div>
              </form>
            </section>

            {notice && <div className="notice" role="status">{notice}</div>}
            {error && <div className="error-banner" role="alert">{error}</div>}

            <section className="results-section">
              <div className="results-heading">
                <div>
                  <span className="section-kicker">{searched ? "VOS RÉSULTATS" : "PRENEZ LE TEMPS DE PARTIR"}</span>
                  <h2>{searched ? `${trips.length} trajet${trips.length === 1 ? "" : "s"} trouvé${trips.length === 1 ? "" : "s"}` : "Un voyage qui vous ressemble"}</h2>
                </div>
                {!searched && <span className="results-aside">Tunis · Sfax · Sousse · Monastir</span>}
              </div>
              {searched && trips.length === 0 && (
                <div className="empty-state">
                  <span className="empty-icon">⌕</span>
                  <h3>Aucun trajet pour cette recherche</h3>
                  <p>Essayez une autre date ou modifiez vos villes de départ et d’arrivée.</p>
                </div>
              )}
              {trips.length > 0 && (
                <div className="trip-list">
                  {trips.map((trip) => (
                    <article className="trip-card" key={trip.id}>
                      <div className="trip-time">
                        <strong>{new Intl.DateTimeFormat("fr-TN", { timeStyle: "short" }).format(new Date(trip.departAt))}</strong>
                        <span>{trip.origine}</span>
                      </div>
                      <div className="trip-route">
                        <span className="route-dot" />
                        <span className="route-connector" />
                        <span className="route-duration">TRAJET DIRECT</span>
                        <span className="route-dot route-dot-end" />
                      </div>
                      <div className="trip-time trip-arrival">
                        <strong>{new Intl.DateTimeFormat("fr-TN", { timeStyle: "short" }).format(new Date(trip.arriveeAt))}</strong>
                        <span>{trip.destination}</span>
                      </div>
                      <div className="trip-details">
                        <span>{dateTime(trip.departAt)}</span>
                        <span>{trip.placesDisponibles} places disponibles</span>
                        <span>{vehicleTypeLabel(trip.vehicleType)}</span>
                      </div>
                      <div className="trip-price">
                        <strong>{money(trip.prix)}</strong>
                        <span>par personne</span>
                      </div>
                      <button className="button button-dark reserve-button" onClick={() => void chooseTrip(trip)} disabled={loading}>
                        Choisir <span aria-hidden="true">→</span>
                      </button>
                    </article>
                  ))}
                </div>
              )}
              {!searched && (
                <div className="inspiration-grid">
                  <article className="inspiration-card inspiration-coast">
                    <span className="inspiration-label">ÉVASION CÔTIÈRE</span>
                    <strong>Le bleu vous attend.</strong>
                    <span className="inspiration-arrow">↗</span>
                  </article>
                  <article className="inspiration-card inspiration-city">
                    <span className="inspiration-label">NOUVEAUX HORIZONS</span>
                    <strong>Chaque ville a son histoire.</strong>
                    <span className="inspiration-arrow">↗</span>
                  </article>
                  <article className="inspiration-card inspiration-sunset">
                    <span className="inspiration-label">VOTRE PROCHAIN DÉPART</span>
                    <strong>Il commence ici.</strong>
                    <span className="inspiration-arrow">↗</span>
                  </article>
                </div>
              )}
            </section>
          </>
        )}

        {view === "auth" && (
          <section className="content-page auth-page">
            <div className="form-panel">
              <span className="section-kicker">{authMode === "login" ? "HEUREUX DE VOUS REVOIR" : "BIENVENUE À BORD"}</span>
              <h1>{authMode === "login" ? "Connectez-vous." : "Créez votre compte."}</h1>
              <p className="form-intro">Retrouvez vos voyages et gérez vos réservations en un seul endroit.</p>
              {notice && <div className="notice" role="status">{notice}</div>}
              {error && <div className="error-banner" role="alert">{error}</div>}
              <form className="stack-form" onSubmit={(event) => void authenticate(event)}>
                {authMode === "register" && (
                  <>
                    <label className="field"><span className="field-label">PRÉNOM</span><input name="prenom" required minLength={2} maxLength={50} autoComplete="given-name" /></label>
                    <label className="field"><span className="field-label">NOM</span><input name="nom" required minLength={2} maxLength={50} autoComplete="family-name" /></label>
                  </>
                )}
                <label className="field"><span className="field-label">ADRESSE E-MAIL</span><input name="email" type="email" required autoComplete="email" /></label>
                <label className="field"><span className="field-label">MOT DE PASSE</span><input name="password" type="password" required minLength={8} autoComplete={authMode === "login" ? "current-password" : "new-password"} /></label>
                {authMode === "register" && (
                  <label className="field"><span className="field-label">TÉLÉPHONE <span className="optional">(facultatif)</span></span><input name="telephone" type="tel" pattern="^\+?[0-9]{8,15}$" placeholder="+216 12 345 678" autoComplete="tel" /></label>
                )}
                <button className="button button-primary full-button" type="submit" disabled={loading}>
                  {loading ? "Veuillez patienter…" : authMode === "login" ? "Se connecter" : "Créer mon compte"} <span aria-hidden="true">→</span>
                </button>
              </form>
              <p className="form-switch">
                {authMode === "login" ? "Pas encore de compte ?" : "Vous avez déjà un compte ?"}
                <button onClick={() => { setAuthMode(authMode === "login" ? "register" : "login"); setError(""); }}>
                  {authMode === "login" ? "S’inscrire" : "Se connecter"}
                </button>
              </p>
            </div>
          </section>
        )}

        {view === "reservations" && (
          <section className="content-page">
            <div className="page-title">
              <span className="section-kicker">VOTRE ESPACE VOYAGEUR</span>
              <h1>Mes réservations<span className="hero-period">.</span></h1>
              <p>Retrouvez une réservation grâce à sa référence, confirmez-la ou téléchargez votre billet.</p>
            </div>
            {notice && <div className="notice" role="status">{notice}</div>}
            {error && <div className="error-banner" role="alert">{error}</div>}
            {selectedTrip && session && !reservation && (
              <form className="reservation-create-card" onSubmit={(event) => void createReservation(event)}>
                <div className="reservation-create-heading">
                  <div>
                    <span className="section-kicker">VOTRE TRAJET</span>
                    <h2>{selectedTrip.origine} <span>→</span> {selectedTrip.destination}</h2>
                    <p>{dateTime(selectedTrip.departAt)} · {money(selectedTrip.prix)} par personne</p>
                  </div>
                  <button type="button" className="text-button" onClick={() => { setSelectedTrip(null); setView("search"); }}>Modifier</button>
                </div>
                <label className="field places-field">
                  <span className="field-label">NOMBRE DE PLACES</span>
                  <input
                    type="number"
                    min={1}
                    max={Math.min(6, selectedTrip.placesDisponibles)}
                    value={places}
                    onChange={(event) => setPlaces(Math.max(1, Number(event.target.value)))}
                  />
                </label>
                <p className="muted-copy">{selectedTrip.placesDisponibles} places actuellement disponibles. Retenue pendant 10 minutes.</p>
                <button className="button button-primary" type="submit" disabled={loading || selectedTrip.placesDisponibles < 1}>
                  {loading ? "Réservation…" : "Réserver"} <span aria-hidden="true">→</span>
                </button>
              </form>
            )}
            <div className="lookup-card">
              <div className="lookup-copy">
                <span className="lookup-icon">⌁</span>
                <div>
                  <h2>Consulter une réservation</h2>
                  <p>Saisissez l’identifiant reçu après la réservation.</p>
                </div>
              </div>
              <form className="lookup-form" onSubmit={(event) => void lookupReservation(event)}>
                <input
                  aria-label="Identifiant de réservation"
                  value={reservationId}
                  onChange={(event) => setReservationId(event.target.value)}
                  placeholder="Ex. 8aa2…"
                  required
                />
                <button className="button button-dark" type="submit" disabled={loading}>Consulter <span aria-hidden="true">→</span></button>
              </form>
            </div>
            {reservation && (
              <article className="reservation-card">
                <div className="reservation-topline">
                  <span className="section-kicker">RÉSERVATION · {reservation.id}</span>
                  <span className={`status-pill status-${reservation.statut.toLowerCase()}`}>{statusLabel(reservation.statut)}</span>
                </div>
                <div className="reservation-summary">
                  <div><span className="field-label">TRAJET</span><strong>{reservation.trajetId}</strong></div>
                  <div><span className="field-label">VOYAGEURS</span><strong>{reservation.nbPlaces} place{reservation.nbPlaces > 1 ? "s" : ""}</strong></div>
                  <div><span className="field-label">MONTANT</span><strong>{money(reservation.montant)}</strong></div>
                  {reservation.statut === "EN_ATTENTE" && <div><span className="field-label">RETENUE JUSQU’À</span><strong>{dateTime(reservation.holdExpiresAt)}</strong></div>}
                </div>
                {reservation.statut === "EN_ATTENTE" && (
                  <div className="reservation-actions">
                    <p>La confirmation ci-dessous est une démonstration : aucun paiement réel n’est effectué.</p>
                    <button className="button button-primary" onClick={() => void confirmReservation()} disabled={loading}>
                      {loading ? "Confirmation…" : "Confirmer la réservation"} <span aria-hidden="true">→</span>
                    </button>
                    <button className="text-button danger-text" onClick={() => void cancelReservation()} disabled={loading}>Annuler</button>
                  </div>
                )}
                {reservation.statut === "CONFIRMEE" && ticket && (
                  <div className="ticket-card">
                    <div className="ticket-seal">✓</div>
                    <div className="ticket-copy">
                      <span className="section-kicker">BILLET ÉMIS</span>
                      <strong>{ticket.numero}</strong>
                      <span>Émis le {dateTime(ticket.emisLe)}</span>
                    </div>
                    <div className="ticket-code"><span>CODE BILLET</span><code>{ticket.qrCode}</code></div>
                  </div>
                )}
                {["EN_ATTENTE", "CONFIRMEE"].includes(reservation.statut) && reservation.statut !== "EN_ATTENTE" && (
                  <div className="reservation-actions">
                    <button className="text-button danger-text" onClick={() => void cancelReservation()} disabled={loading}>Annuler la réservation</button>
                  </div>
                )}
              </article>
            )}
          </section>
        )}

        {view === "profile" && (
          <section className="content-page">
            <div className="page-title">
              <span className="section-kicker">VOTRE COMPTE</span>
              <h1>Mon profil<span className="hero-period">.</span></h1>
              <p>Vos informations de voyageur.</p>
            </div>
            {notice && <div className="notice" role="status">{notice}</div>}
            {error && <div className="error-banner" role="alert">{error}</div>}
            {!session && (
              <div className="empty-state"><h3>Connectez-vous pour voir votre profil</h3><button className="button button-primary" onClick={() => { setView("auth"); setAuthMode("login"); }}>Se connecter</button></div>
            )}
            {session && profile && (
              <article className="profile-card">
                <div className="profile-avatar">{(profile.prenom || "V").charAt(0).toUpperCase()}</div>
                <div className="profile-details">
                  <h2>{profile.prenom} {profile.nom}</h2>
                  <p>{profile.email}</p>
                  <div className="profile-meta">
                    <span><span className="field-label">TÉLÉPHONE</span>{profile.telephone || "Non renseigné"}</span>
                    <span><span className="field-label">STATUT</span>Voyageur</span>
                  </div>
                </div>
              </article>
            )}
            {session && !profile && loading && <p className="loading-copy">Chargement de votre profil…</p>}
          </section>
        )}
      </main>

      <footer className="footer">
        <a className="brand footer-brand" href="#" onClick={() => setView("search")}><span className="brand-mark">B</span><span>billetterie<span className="brand-dot">.</span></span></a>
        <span>Le plaisir du voyage commence avant le départ.</span>
        <span className="footer-right">© 2026 Billetterie · Démonstration</span>
      </footer>
    </div>
  );
}
