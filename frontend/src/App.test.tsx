import { cleanup, fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import App from "./App";

beforeEach(() => {
  sessionStorage.clear();
  vi.restoreAllMocks();
  vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
    new Response("[]", { status: 200, headers: { "Content-Type": "application/json" } }),
  ));
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("interface voyageur", () => {
  it("affiche la recherche publique de trajets sans demander de connexion", () => {
    render(<App />);

    expect(screen.getByRole("heading", { name: /la route vous appartient/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /rechercher/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/départ de/i)).toHaveValue("Tunis");
    expect(within(screen.getByLabelText(/arrivée à/i)).getByRole("option", { name: "Sousse" })).toBeInTheDocument();
    expect(within(screen.getByLabelText(/arrivée à/i)).getByRole("option", { name: "Kairouan" })).toBeInTheDocument();
  });

  it("inverse les villes sélectionnées", () => {
    render(<App />);

    fireEvent.click(screen.getByRole("button", { name: /inverser les villes/i }));

    expect(screen.getByLabelText(/départ de/i)).toHaveValue("Sfax");
    expect(screen.getByLabelText(/arrivée à/i)).toHaveValue("Tunis");
  });

  it("affiche le type de véhicule dans les résultats de recherche", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
      new Response(JSON.stringify([{
        id: "trip-1",
        origine: "Tunis",
        destination: "Sfax",
        departAt: "2026-12-02T08:00:00Z",
        arriveeAt: "2026-12-02T11:30:00Z",
        prix: 45.5,
        placesDisponibles: 12,
        vehicleType: "TRAIN",
      }]), { status: 200, headers: { "Content-Type": "application/json" } }),
    ));

    render(<App />);
    fireEvent.click(screen.getByRole("button", { name: /rechercher/i }));

    expect(await screen.findByText("Train")).toBeInTheDocument();
  });

  it("ouvre l’espace admin pour un compte ADMIN", async () => {
    sessionStorage.setItem("billetterie-session", JSON.stringify({
      token: "admin-token",
      user: { id: "admin-id", email: "admin@example.com", nom: "Admin", prenom: "A", roles: ["ADMIN"] },
    }));

    render(<App />);

    expect(screen.getByRole("heading", { name: /administration/i })).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Réservations et billets" })).toBeInTheDocument();
  });

  it("ouvre l’espace partenaire pour un compte PARTNER", async () => {
    sessionStorage.setItem("billetterie-session", JSON.stringify({
      token: "partner-token",
      user: { id: "partner-id", email: "partner@example.com", nom: "Partenaire", prenom: "P", roles: ["PARTNER"] },
    }));

    render(<App />);

    expect(screen.getByRole("heading", { name: /espace partenaire/i })).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Publier un voyage" })).toBeInTheDocument();
  });

  it("explique comment rétablir l’accès partenaire après un refus 403", async () => {
    sessionStorage.setItem("billetterie-session", JSON.stringify({
      token: "partner-token",
      user: { id: "partner-id", email: "partner@example.com", nom: "Partenaire", prenom: "P", roles: ["PARTNER"] },
    }));
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: "Forbidden" }), {
        status: 403,
        headers: { "Content-Type": "application/json" },
      }),
    ));

    render(<App />);

    expect(await screen.findByRole("alert")).toHaveTextContent(/déconnectez-vous puis reconnectez-vous/i);
  });

  it("explique comment renouveler la session partenaire après un refus 401", async () => {
    sessionStorage.setItem("billetterie-session", JSON.stringify({
      token: "expired-partner-token",
      user: { id: "partner-id", email: "partner@example.com", nom: "Partenaire", prenom: "P", roles: ["PARTNER"] },
    }));
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: "Unauthorized" }), {
        status: 401,
        headers: { "Content-Type": "application/json" },
      }),
    ));

    render(<App />);

    expect(await screen.findByRole("alert")).toHaveTextContent(/session a été invalidée ou a expiré/i);
  });
});
