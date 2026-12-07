import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { PartnerDashboard } from "./ManagementDashboard";

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe("formulaire partenaire", () => {
  it("publie le trajet avec le type de véhicule choisi", async () => {
    let createdTrip: Record<string, unknown> | undefined;
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (String(input) === "/api/v1/partner/trips" && init?.method === "POST") {
        createdTrip = JSON.parse(String(init.body)) as Record<string, unknown>;
        return new Response(JSON.stringify({
          id: "trip-test",
          partnerCode: "TEST",
          origin: "Tunis",
          destination: "Sfax",
          departureAt: "2026-12-03T11:00:00Z",
          arrivalAt: "2026-12-03T12:30:00Z",
          price: 35,
          capacity: 5,
          availablePlaces: 5,
          active: true,
          vehicleType: "TRAIN",
        }), { status: 201, headers: { "Content-Type": "application/json" } });
      }

      return new Response("[]", { status: 200, headers: { "Content-Type": "application/json" } });
    });
    vi.stubGlobal("fetch", fetchMock);

    render(<PartnerDashboard session={{
      token: "partner-token",
      user: {
        id: "partner-id",
        email: "partner@example.test",
        nom: "Partenaire",
        prenom: "Test",
        roles: ["PARTNER"],
      },
    }} />);

    fireEvent.click(await screen.findByRole("button", { name: "Publier un voyage" }));
    fireEvent.change(screen.getByLabelText("DÉPART"), { target: { value: "Tunis" } });
    fireEvent.change(screen.getByLabelText("ARRIVÉE"), { target: { value: "Sfax" } });
    fireEvent.change(screen.getByLabelText("DÉPART LE"), { target: { value: "2026-12-03T11:00" } });
    fireEvent.change(screen.getByLabelText("ARRIVÉE LE"), { target: { value: "2026-12-03T12:30" } });
    fireEvent.change(screen.getByLabelText("PRIX · TND"), { target: { value: "35" } });
    fireEvent.change(screen.getByLabelText("CAPACITÉ"), { target: { value: "5" } });
    fireEvent.change(screen.getByLabelText("TYPE DE VÉHICULE"), { target: { value: "TRAIN" } });
    fireEvent.click(screen.getByRole("button", { name: "Publier le voyage" }));

    await waitFor(() => expect(createdTrip).toMatchObject({
      origin: "Tunis",
      destination: "Sfax",
      price: 35,
      capacity: 5,
      vehicleType: "TRAIN",
    }));
    expect(await screen.findByRole("status")).toHaveTextContent(/voyage est publié/i);
  });
});
