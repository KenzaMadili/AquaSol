// Libellés des statuts de section renvoyés par le dashboard-service (enum DataStatus).
export const STATUS_LABELS = {
  AVAILABLE: "Up to date",
  STALE: "Outdated",
  PARTIAL: "Partial",
  NO_DATA: "No data",
  UNAVAILABLE: "Unavailable",
};

// Codes "reason" connus → phrases pour l'utilisateur.
const REASON_MESSAGES = {
  TANK_NOT_FARM_SCOPED: "The water tank is not linked to this farm yet.",
  AVAILABILITY_NO_DATA: "Water availability has no data yet.",
  TIMEOUT: "The service took too long to answer.",
  UNREACHABLE: "The service could not be reached.",
  REFUSED: "Access to this service was refused.",
  ERROR: "The service returned an error.",
  SERVICE_NOT_DEPLOYED: "This service is not deployed yet.",
  NO_DATA_FROM_SERVICE: "The service has no data yet.",
  NO_INSTALLATION_FOR_FARM: "No solar installation is linked to this farm.",
  NO_MEASUREMENT: "No measurement has been received yet.",
  SOME_INSTALLATIONS_HAVE_INCOMPLETE_DATA: "Some installations have incomplete data.",
  ENERGY_INTERVALS_NOT_ALIGNED: "Installations were measured at different times, so energy is not totalled.",
  ONE_OR_MORE_IRRIGATION_INDICATORS_UNAVAILABLE: "Some irrigation indicators could not be loaded.",
};

// Le backend combine parfois plusieurs raisons avec "_AND_"
// (ex. "AVAILABILITY_UNREACHABLE_AND_TANK_NOT_FARM_SCOPED") : on traduit chaque morceau.
export function reasonMessages(reason) {
  if (!reason) return [];
  return reason.split("_AND_").map((part) => {
    if (REASON_MESSAGES[part]) return REASON_MESSAGES[part];
    const older = /^OLDER_THAN_(\d+)_MINUTES$/.exec(part);
    if (older) return `Data is older than ${older[1]} minutes.`;
    if (part.startsWith("AVAILABILITY_")) return "Water availability could not be loaded.";
    return "Some data could not be loaded."; // code inconnu : message générique, jamais le code brut
  });
}

// Une alerte critique déjà lue ou traitée reste dans l'historique, mais ne réclame plus d'attention.
export function isUnreadCritical(alert) {
  return alert?.severity === "CRITICAL" && (!alert.status || alert.status === "NEW");
}
