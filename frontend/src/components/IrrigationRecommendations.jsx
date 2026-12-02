import { BulbIcon } from "./dashboard/icons";
function IrrigationRecommendations({ recommendations, details, busy, onGenerate, onDetails, onApply }) {
  const renderItem = (recommendation) => (
    <li key={recommendation.id} className={recommendation.irrigationNeeded ? "is-needed" : ""}>
      <div>
        <strong>{recommendation.irrigationNeeded ? "Irrigation recommended" : "No irrigation recommended"}</strong>
        <span>{new Date(recommendation.generatedAt).toLocaleString()}</span>
        <p className="recommendation-reason">{recommendation.reason}</p>
      </div>
      <button type="button" className="secondary-button" onClick={() => onDetails(recommendation.id)}>Details</button>
    </li>
  );
  return (
    <section className="irrigation-card" aria-labelledby="irrigation-recommendations-title">
      <div className="irrigation-section-heading"><div className="irrigation-heading-title"><span className="irrigation-icon"><BulbIcon /></span><h2 id="irrigation-recommendations-title">Recommendations</h2></div><button type="button" className="secondary-button" disabled={busy} onClick={onGenerate}>Generate recommendation</button></div>
      {recommendations.length === 0 ? <p className="irrigation-muted">No recommendation yet.</p> : (
        <>
          {/* La plus récente en entier ; les précédentes repliées, pour garder la carte courte */}
          <ul className="irrigation-list recommendation-latest">{renderItem(recommendations[0])}</ul>
          {recommendations.length > 1 && (
            <details className="recommendation-older">
              <summary>{recommendations.length - 1} previous</summary>
              <ul className="irrigation-list">{recommendations.slice(1).map(renderItem)}</ul>
            </details>
          )}
        </>
      )}
      {details && <div className="recommendation-details" aria-label="Recommendation details">
        <div className="irrigation-section-heading"><h3>Recommendation #{details.id}</h3><button type="button" className="text-button" onClick={() => onDetails(null)}>Close</button></div>
        <p>{details.reason}</p>
        <dl className="irrigation-details-grid">
          <div><dt>Decision</dt><dd>{details.irrigationNeeded ? "Irrigation needed" : "Not needed"}</dd></div>
          <div><dt>Suggested duration</dt><dd>{details.suggestedDurationMinutes == null ? "Not available" : `${details.suggestedDurationMinutes} min`}</dd></div>
          <div><dt>Suggested water</dt><dd>{details.suggestedWaterVolumeLiters == null ? "Not available" : `${details.suggestedWaterVolumeLiters} L`}</dd></div>
          <div><dt>Soil moisture</dt><dd>{details.soilMoisturePercent == null ? "Not recorded" : `${details.soilMoisturePercent}%`}</dd></div>
          <div><dt>Soil measurement</dt><dd>{details.soilMeasurementAt ? new Date(details.soilMeasurementAt).toLocaleString() : "Not recorded"}</dd></div>
          <div><dt>Weather</dt><dd>{details.weatherSummary || "Not recorded"}</dd></div>
          <div><dt>Solar status</dt><dd>{details.solarStatus || "Not recorded"}</dd></div>
          <div><dt>Solar power</dt><dd>{details.solarCurrentPowerWatts == null ? "Not available" : `${Number(details.solarCurrentPowerWatts).toLocaleString()} W`}</dd></div>
          <div><dt>Solar energy (24 h)</dt><dd>{details.solarProducedEnergyWh == null ? "Not available" : `${Number(details.solarProducedEnergyWh).toLocaleString()} Wh`}</dd></div>
          <div><dt>Solar measurement</dt><dd>{details.solarMeasuredAt ? new Date(details.solarMeasuredAt).toLocaleString() : "Not recorded"}</dd></div>
          <div><dt>Status</dt><dd>{details.status}</dd></div>
          <div><dt>Generated</dt><dd>{new Date(details.generatedAt).toLocaleString()}</dd></div>
        </dl>
        {details.status === "READY" && details.irrigationNeeded && <div className="irrigation-apply-actions">
          <button type="button" className="primary-button" disabled={busy} onClick={() => onApply(details, "IMMEDIATE")}>Apply now…</button>
          <button type="button" className="secondary-button" disabled={busy} onClick={() => onApply(details, "SCHEDULED")}>Schedule…</button>
        </div>}
      </div>}
    </section>
  );
}

export default IrrigationRecommendations;
