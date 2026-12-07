export const TUNISIAN_CITIES = [
  "Ariana",
  "Béja",
  "Ben Arous",
  "Ben Gardane",
  "Bizerte",
  "Djerba",
  "Douz",
  "El Jem",
  "Gabès",
  "Gafsa",
  "Grombalia",
  "Hammam Sousse",
  "Hammamet",
  "Jendouba",
  "Kairouan",
  "Kasserine",
  "Kébili",
  "Kélibia",
  "Le Kef",
  "La Goulette",
  "La Marsa",
  "Mahdia",
  "Manouba",
  "Mateur",
  "Médenine",
  "Monastir",
  "Nabeul",
  "Sbeitla",
  "Sfax",
  "Sidi Bouzid",
  "Siliana",
  "Sousse",
  "Tabarka",
  "Tataouine",
  "Tozeur",
  "Tunis",
  "Zaghouan",
  "Zarzis",
] as const;

export const VEHICLE_TYPES = [
  { value: "BUS", label: "Autocar" },
  { value: "TRAIN", label: "Train" },
  { value: "PLANE", label: "Avion" },
  { value: "CAR", label: "Voiture" },
] as const;

export type VehicleType = (typeof VEHICLE_TYPES)[number]["value"];

const vehicleTypeLabels: Record<VehicleType, string> = {
  BUS: "Autocar",
  TRAIN: "Train",
  PLANE: "Avion",
  CAR: "Voiture",
};

export function vehicleTypeLabel(vehicleType: VehicleType) {
  return vehicleTypeLabels[vehicleType];
}
