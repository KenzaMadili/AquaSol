import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { getFarms } from "../services/farmApi";
import { getParcels } from "../services/parcelApi";
import { getIrrigationWaterConsumption } from "../services/waterApi";
import {
  cancelSchedule, createIrrigationSchedule, getIrrigationHistory, getPumps, getSchedules, startIrrigation, stopIrrigation,
} from "../services/irrigationApi";
import {
  applyRecommendation, generateRecommendation, getRecommendationDetails, getRecommendations,
} from "../services/recommendationApi";
import ConfirmDialog from "../components/ConfirmDialog";
import IrrigationControls from "../components/IrrigationControls";
import IrrigationSchedules from "../components/IrrigationSchedules";
import IrrigationHistory from "../components/IrrigationHistory";
import IrrigationAnalytics from "../components/IrrigationAnalytics";
import IrrigationRecommendations from "../components/IrrigationRecommendations";
import "./Irrigation.css";
import { getLocalDateTimeMinimum } from "../utils/dateTime";
import { SkeletonCards } from "../components/ui/Skeleton";

const emptyData = { farmId: null, parcelId: null, pumps: [], schedules: [], history: null, recommendations: [], waterConsumption: [], analyticsError: "", loadedAt: null };


function actionErrorMessage(error) {
  if (error?.status === 409) return error.message || "This operation conflicts with the current irrigation state. Refresh and try again.";
  if (error?.status === 404) return "The requested parcel, operation, or recommendation could not be found.";
  if (error?.status === 403) return "You do not have permission to perform this action.";
  return error?.message || "The request failed. No successful operation was confirmed by the server.";
}

function Irrigation() {
  // ?farmId=&parcelId= : ouverture directe depuis le bouton « Irrigate » d'une parcelle.
  const [searchParams] = useSearchParams();
  const wantedFarmId = searchParams.get("farmId") ?? "";
  const wantedParcelId = searchParams.get("parcelId") ?? "";
  const [farms, setFarms] = useState([]);
  const [parcels, setParcels] = useState([]);
  const [farmId, setFarmId] = useState("");
  const [parcelId, setParcelId] = useState("");
  const [parcelsForFarm, setParcelsForFarm] = useState(null);
  const [loadingFarms, setLoadingFarms] = useState(true);
  const [loadErrors, setLoadErrors] = useState([]);
  const [data, setData] = useState(emptyData);
  const [refreshKey, setRefreshKey] = useState(0);
  const [notice, setNotice] = useState("");
  const [actionError, setActionError] = useState("");
  const [busy, setBusy] = useState(false);
  const [dialogAction, setDialogAction] = useState(null);
  const [selectedRecommendation, setSelectedRecommendation] = useState(null);
  const [scheduledApplyAt, setScheduledApplyAt] = useState("");
  const earliestApplyTime = getLocalDateTimeMinimum();

  useEffect(() => {
    let ignore = false;
    getFarms().then((items) => {
      if (ignore) return;
      setFarms(items ?? []);
      const wanted = items?.find((item) => String(item.id) === wantedFarmId);
      setFarmId((current) => current || (wanted ? String(wanted.id) : items?.[0] ? String(items[0].id) : ""));
    }).catch((error) => {
      if (!ignore) setLoadErrors([actionErrorMessage(error)]);
    }).finally(() => { if (!ignore) setLoadingFarms(false); });
    return () => { ignore = true; };
  }, [wantedFarmId]);

  useEffect(() => {
    if (!farmId) return undefined;
    let ignore = false;
    getParcels(farmId).then((items) => {
      if (ignore) return;
      setParcels(items ?? []);
      setParcelsForFarm(farmId);
      const wanted = items?.find((item) => String(item.id) === wantedParcelId);
      setParcelId(wanted ? String(wanted.id) : items?.[0] ? String(items[0].id) : "");
    }).catch((error) => {
      if (!ignore) { setParcels([]); setParcelsForFarm(farmId); setLoadErrors([actionErrorMessage(error)]); }
    });
    return () => { ignore = true; };
  }, [farmId, wantedParcelId]);

  const refresh = useCallback(() => setRefreshKey((value) => value + 1), []);
  useEffect(() => {
    if (!farmId || !parcelId) return undefined;
    let ignore = false;
    const requests = [
      getPumps(farmId),
      getSchedules(parcelId),
      getIrrigationHistory({ farmId, parcelId, size: 100 }),
      getRecommendations(parcelId),
      getIrrigationWaterConsumption(farmId),
    ];
    Promise.allSettled(requests).then((results) => {
      if (ignore) return;
      const errors = [];
      const values = results.map((result, index) => {
        if (result.status === "fulfilled") return result.value;
        if (index < 4) errors.push(actionErrorMessage(result.reason));
        return [[], [], null, []][index];
      });
      setData({ farmId, parcelId, refreshKey, loadedAt: Date.now(), pumps: values[0] ?? [], schedules: values[1] ?? [], history: values[2], recommendations: values[3] ?? [], waterConsumption: values[4] ?? [], analyticsError: results[4]?.status === "rejected" ? actionErrorMessage(results[4].reason) : "" });
      setLoadErrors(errors);
    });
    return () => { ignore = true; };
  }, [farmId, parcelId, refreshKey]);

  const currentData = data.farmId === farmId && data.parcelId === parcelId && data.refreshKey === refreshKey ? data : emptyData;
  const loadingParcels = Boolean(farmId && parcelsForFarm !== farmId);
  const loadingData = Boolean(farmId && parcelId && currentData === emptyData);
  const activeOperation = useMemo(() => {
    const activePump = currentData.pumps.find((pump) => String(pump.associatedParcelId) === String(parcelId) && pump.activeIrrigationId);
    if (activePump) return { irrigationId: activePump.activeIrrigationId };
    return currentData.history?.operations?.find((operation) => operation.status === "RUNNING" && operation.irrigationId) ?? null;
  }, [currentData, parcelId]);

  async function execute(action, successFallback, refreshAfterSync = false) {
    setBusy(true); setActionError(""); setNotice("");
    try {
      const result = await action();
      setNotice(result?.message || successFallback);
      setDialogAction(null);
      setSelectedRecommendation(null);
      refresh();
      if (refreshAfterSync) window.setTimeout(refresh, 2000);
      return true;
    } catch (error) {
      setActionError(actionErrorMessage(error));
      return false;
    } finally { setBusy(false); }
  }

  async function handleSchedule(values) {
    const succeeded = await execute(() => createIrrigationSchedule({ farmId, parcelId, ...values }), "Irrigation schedule created.");
    return succeeded;
  }

  async function handleGenerate() {
    await execute(() => generateRecommendation(parcelId), "Recommendation generated and saved.");
  }

  async function handleDetails(id) {
    if (!id) { setSelectedRecommendation(null); return; }
    setBusy(true); setActionError("");
    try { setSelectedRecommendation(await getRecommendationDetails(id)); }
    catch (error) { setActionError(actionErrorMessage(error)); }
    finally { setBusy(false); }
  }

  const confirmDialogAction = async () => {
    if (!dialogAction) return;
    const action = dialogAction;
    let request;
    let success;
    if (action.type === "start") {
      request = () => startIrrigation(farmId, parcelId);
      success = "Irrigation started.";
    } else if (action.type === "stop") {
      request = () => stopIrrigation(action.irrigationId);
      success = "Irrigation stopped.";
    } else if (action.type === "cancel") {
      request = () => cancelSchedule(action.scheduleId);
      success = "Irrigation schedule cancelled.";
    } else {
      if (action.executionMode === "SCHEDULED" && !scheduledApplyAt) {
        setActionError("Choose a date and time for the scheduled application.");
        return;
      }
      request = () => applyRecommendation(action.recommendation.id, {
        executionMode: action.executionMode,
        ...(action.executionMode === "SCHEDULED" ? { scheduledAt: new Date(scheduledApplyAt).toISOString() } : {}),
      });
      success = "Recommendation application confirmed by the server.";
    }
    await execute(request, success, action.type === "stop");
  };

  if (loadingFarms) return <main className="page-content"><SkeletonCards label="Loading farms…" role="status" count={2} /></main>;

  return (
    <main className="page-content irrigation-page">
      <section className="page-hero irrigation-hero" aria-label="Irrigation overview">
        <h1>Irrigation</h1>
        <button type="button" className="page-hero-button" onClick={refresh} disabled={loadingData || !parcelId}>{loadingData ? "Refreshing…" : "Refresh"}</button>
        {farms.length > 0 && (
          <div className="irrigation-hero-selects" aria-label="Farm and parcel selection">
          <label className="page-hero-select">Farm<select value={farmId} onChange={(event) => { setFarmId(event.target.value); setParcels([]); setParcelsForFarm(null); setParcelId(""); setLoadErrors([]); setNotice(""); }}>
            {farms.map((farm) => <option key={farm.id} value={farm.id}>{farm.name}</option>)}
          </select></label>
          <label className="page-hero-select">Parcel<select value={parcelId} onChange={(event) => { setParcelId(event.target.value); setNotice(""); }} disabled={loadingParcels || parcels.length === 0}>
            {parcels.map((parcel) => <option key={parcel.id} value={parcel.id}>{parcel.name}</option>)}
          </select></label>
        </div>
        )}
      </section>
      {loadErrors.map((message, index) => <div className="page-error irrigation-message" role="alert" key={`${index}-${message}`}>{message}</div>)}
      {notice && <div className="page-success irrigation-message" role="status">{notice}</div>}
      {actionError && !dialogAction && <div className="page-error irrigation-message" role="alert">{actionError}</div>}

      {farms.length === 0 ? <div className="empty-state"><h2>No farm available</h2><p>Create a farm and parcel before managing irrigation.</p></div> : <>
        {loadingParcels && <SkeletonCards label="Loading parcels…" role="status" count={2} />}
        {!loadingParcels && parcels.length === 0 && <div className="empty-state"><h2>No parcel in this farm</h2><p>Add a parcel to view its irrigation data.</p></div>}
        {parcelId && <>
          {loadingData && <SkeletonCards label="Loading irrigation data…" role="status" count={2} />}
          <div className="irrigation-top">
          <IrrigationControls farmId={farmId} parcelId={parcelId} pumps={currentData.pumps} activeOperation={activeOperation} busy={busy} onStart={() => { setActionError(""); setDialogAction({ type: "start" }); }} onStop={(irrigationId) => { setActionError(""); setDialogAction({ type: "stop", irrigationId }); }} onSchedule={handleSchedule} />
          <IrrigationRecommendations recommendations={currentData.recommendations} details={selectedRecommendation} busy={busy} onGenerate={handleGenerate} onDetails={handleDetails} onApply={(recommendation, executionMode) => {
            setActionError("");
            setScheduledApplyAt("");
            setDialogAction({ type: "apply", recommendation, executionMode });
          }} />
          </div>
          <div className="irrigation-grid">
            <IrrigationSchedules schedules={currentData.schedules} busy={busy} onCancel={(scheduleId) => { setActionError(""); setDialogAction({ type: "cancel", scheduleId }); }} />
            <IrrigationHistory history={currentData.history} waterConsumption={currentData.waterConsumption} waterConsumptionError={currentData.analyticsError} />
          </div>
          <IrrigationAnalytics history={currentData.history} consumption={currentData.waterConsumption} error={currentData.analyticsError} loadedAt={currentData.loadedAt} />
        </>}
      </>}
      {dialogAction && <ConfirmDialog
        title={dialogAction.type === "apply" ? "Apply this recommendation?" : dialogAction.type === "stop" ? "Stop this irrigation?" : dialogAction.type === "cancel" ? "Cancel this schedule?" : "Start irrigation?"}
        message={dialogAction.type === "apply" ? `Confirm ${dialogAction.executionMode === "IMMEDIATE" ? "immediate execution" : "scheduled execution"} for recommendation #${dialogAction.recommendation.id}. The backend will perform the availability and permission checks.` : dialogAction.type === "start" ? "The service will check permissions and pump availability before starting the operation." : dialogAction.type === "stop" ? "The running irrigation will be stopped only if the backend accepts this request." : "The scheduled operation will be cancelled only if the backend accepts this request."}
        confirmLabel={dialogAction.type === "apply" ? "Confirm application" : dialogAction.type === "stop" ? "Confirm stop" : dialogAction.type === "cancel" ? "Confirm cancellation" : "Confirm start"}
        busyLabel="Waiting for server…" busy={busy} error={actionError} onConfirm={confirmDialogAction}
        onCancel={() => { if (!busy) { setDialogAction(null); setActionError(""); } }}
      >
        {dialogAction.type === "apply" && dialogAction.executionMode === "SCHEDULED" && <label className="irrigation-dialog-date ui-fields">Execution date and time<input type="datetime-local" min={earliestApplyTime} value={scheduledApplyAt} onChange={(event) => setScheduledApplyAt(event.target.value)} /></label>}
      </ConfirmDialog>}
    </main>
  );
}

export default Irrigation;
