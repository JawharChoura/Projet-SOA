import type { VehicleType } from "./data/transport";

export interface UserInfo {
  id: string;
  email: string;
  nom: string;
  prenom: string;
  roles: string[];
  telephone?: string;
}

export interface AuthResponse {
  token: string;
  type: string;
  expiresIn: number;
  user: UserInfo;
}

export interface Session {
  token: string;
  user: UserInfo;
}

export interface Trip {
  id: string;
  origine: string;
  destination: string;
  departAt: string;
  arriveeAt: string;
  prix: number;
  placesDisponibles: number;
  vehicleType: VehicleType;
}

export interface Reservation {
  id: string;
  voyageurId: string;
  trajetId: string;
  nbPlaces: number;
  statut: string;
  montant: number;
  holdExpiresAt: string;
  partnerRef?: string;
  createdAt: string;
}

export interface Ticket {
  id: string;
  reservationId: string;
  numero: string;
  qrCode: string;
  emisLe: string;
}

export interface TravelerProfile {
  id: string;
  userId: string;
  nom: string;
  prenom: string;
  email: string;
  telephone?: string;
}

export interface PartnerAccount {
  id: string;
  email: string;
  nom: string;
  prenom: string;
  partnerCode: string;
  roles: string[];
}

export interface ManagedTrip {
  id: string;
  partnerCode: string;
  origin: string;
  destination: string;
  departureAt: string;
  arrivalAt: string;
  price: number;
  capacity: number;
  availablePlaces: number;
  active: boolean;
  vehicleType: VehicleType;
}

export interface PartnerBooking {
  partnerReference: string;
  reservationId: string;
  tripId: string;
  numberOfPlaces: number;
  travelerLastName: string;
  travelerFirstName: string;
  travelerEmail: string;
  travelerPhone?: string;
  status: string;
  createdAt: string;
}

export interface AdminReservation {
  id: string;
  trajetId: string;
  nbPlaces: number;
  statut: string;
  montant: number;
  holdExpiresAt: string;
  partnerRef?: string;
  createdAt: string;
  voyageurNom: string;
  voyageurPrenom: string;
  voyageurEmail: string;
  voyageurTelephone?: string;
  billet: Ticket | null;
}
