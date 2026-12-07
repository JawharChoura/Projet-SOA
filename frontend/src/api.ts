import type {
  AuthResponse,
  AdminReservation,
  ManagedTrip,
  PartnerAccount,
  PartnerBooking,
  Reservation,
  Ticket,
  TravelerProfile,
  Trip,
  UserInfo,
} from "./types";
import type { VehicleType } from "./data/transport";

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  token?: string,
): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  const response = await fetch(path, { ...options, headers });
  const text = await response.text();
  let payload: unknown;

  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      if (response.ok) {
        throw new ApiError("Le serveur a renvoyé une réponse illisible.", response.status);
      }
    }
  }

  if (!response.ok) {
    const body = typeof payload === "object" && payload !== null
      ? payload as Record<string, unknown>
      : undefined;
    const message = [body?.message, body?.detail, body?.error]
      .find((value): value is string => typeof value === "string");
    throw new ApiError(message ?? `La requête a échoué (${response.status}).`, response.status);
  }

  return payload as T;
}

export const api = {
  searchTrips(params: { origine: string; destination: string; date: string }) {
    const query = new URLSearchParams(params);
    return request<Trip[]>(`/api/v1/trajets?${query.toString()}`);
  },

  getAvailability(tripId: string) {
    return request<{ trajetId: string; placesDisponibles: number }>(
      `/api/v1/trajets/${encodeURIComponent(tripId)}/places`,
    );
  },

  register(input: {
    email: string;
    password: string;
    nom: string;
    prenom: string;
    telephone?: string;
  }) {
    return request<AuthResponse>("/api/v1/auth/register", {
      method: "POST",
      body: JSON.stringify(input),
    });
  },

  login(input: { email: string; password: string }) {
    return request<AuthResponse>("/api/v1/auth/login", {
      method: "POST",
      body: JSON.stringify(input),
    });
  },

  createReservation(
    input: { trajetId: string; nbPlaces: number; nom: string; prenom: string; telephone?: string },
    token: string,
  ) {
    return request<Reservation>("/api/v1/reservations", {
      method: "POST",
      body: JSON.stringify(input),
    }, token);
  },

  getReservation(id: string, token: string) {
    return request<Reservation>(`/api/v1/reservations/${encodeURIComponent(id)}`, {}, token);
  },

  confirmReservation(id: string, token: string) {
    return request<Reservation>(`/api/v1/reservations/${encodeURIComponent(id)}/confirm`, {
      method: "POST",
      body: JSON.stringify({
        paymentMethod: "DEMO",
        paymentReference: `WEB-DEMO-${id}`,
      }),
    }, token);
  },

  cancelReservation(id: string, token: string) {
    return request<void>(`/api/v1/reservations/${encodeURIComponent(id)}`, {
      method: "DELETE",
    }, token);
  },

  getTicket(id: string, token: string) {
    return request<Ticket>(
      `/api/v1/reservations/${encodeURIComponent(id)}/billet`,
      {},
      token,
    );
  },

  getProfile(token: string) {
    return request<TravelerProfile>("/api/v1/voyageurs/me", {}, token);
  },

  getAdminReservations(token: string) {
    return request<AdminReservation[]>("/api/v1/admin/reservations", {}, token);
  },

  getPartnerAccounts(token: string) {
    return request<PartnerAccount[]>("/api/v1/admin/partners", {}, token);
  },

  createPartner(
    input: { email: string; password: string; nom: string; prenom: string; partnerCode: string },
    token: string,
  ) {
    return request<PartnerAccount>("/api/v1/admin/partners", {
      method: "POST",
      body: JSON.stringify(input),
    }, token);
  },

  getManagedTrips(token: string) {
    return request<ManagedTrip[]>("/api/v1/partner/trips", {}, token);
  },

  createManagedTrip(
    input: {
      origin: string;
      destination: string;
      departureAt: string;
      arrivalAt: string;
      price: number;
      capacity: number;
      vehicleType: VehicleType;
    },
    token: string,
  ) {
    return request<ManagedTrip>("/api/v1/partner/trips", {
      method: "POST",
      body: JSON.stringify(input),
    }, token);
  },

  updateManagedTrip(
    id: string,
    input: {
      origin: string;
      destination: string;
      departureAt: string;
      arrivalAt: string;
      price: number;
      vehicleType: VehicleType;
    },
    token: string,
  ) {
    return request<ManagedTrip>(`/api/v1/partner/trips/${encodeURIComponent(id)}`, {
      method: "PUT",
      body: JSON.stringify(input),
    }, token);
  },

  retireManagedTrip(id: string, token: string) {
    return request<void>(`/api/v1/partner/trips/${encodeURIComponent(id)}`, {
      method: "DELETE",
    }, token);
  },

  getTripBookings(id: string, token: string) {
    return request<PartnerBooking[]>(
      `/api/v1/partner/trips/${encodeURIComponent(id)}/bookings`,
      {},
      token,
    );
  },
};

export function readSession(): { token: string; user: UserInfo } | null {
  const saved = sessionStorage.getItem("billetterie-session");
  if (!saved) return null;

  try {
    const value: unknown = JSON.parse(saved);
    if (
      typeof value === "object"
      && value !== null
      && "token" in value
      && typeof value.token === "string"
      && "user" in value
      && typeof value.user === "object"
      && value.user !== null
      && "email" in value.user
      && typeof value.user.email === "string"
    ) {
      return value as { token: string; user: UserInfo };
    }
  } catch {
    sessionStorage.removeItem("billetterie-session");
  }

  return null;
}

export function saveSession(session: { token: string; user: UserInfo } | null) {
  if (session) {
    sessionStorage.setItem("billetterie-session", JSON.stringify(session));
  } else {
    sessionStorage.removeItem("billetterie-session");
  }
}
