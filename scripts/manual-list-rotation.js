const admin = require("firebase-admin");

const SERVICE_ACCOUNT = process.env.FIREBASE_SERVICE_ACCOUNT;
const EXPECTED_FIREBASE_PROJECT = "pruebas-73346";
const ACTION = String(process.env.MANUAL_LIST_ACTION || "none").toLowerCase();
if (!SERVICE_ACCOUNT) throw new Error("Falta FIREBASE_SERVICE_ACCOUNT.");
if (!["active_to_monthly", "queue_to_active", "queue_append_active", "featured_to_queue", "merge_weekly_public_into_submissions", "annual_to_monthly", "weekly_rotation"].includes(ACTION)) {
  throw new Error("Acción de rotación manual no válida: " + ACTION);
}
const serviceAccount = JSON.parse(SERVICE_ACCOUNT);
const actualProject = String(serviceAccount.project_id || "").trim();
console.log("Firebase destino: " + (actualProject || "SIN project_id") + " | esperado: " + EXPECTED_FIREBASE_PROJECT);
if (actualProject !== EXPECTED_FIREBASE_PROJECT) {
  throw new Error("El secreto FIREBASE_SERVICE_ACCOUNT apunta a otro proyecto. No se ha modificado ninguna lista.");
}
admin.initializeApp({ credential: admin.credential.cert(serviceAccount), projectId: EXPECTED_FIREBASE_PROJECT });
const db = admin.firestore();
const now = Date.now();
const suffix = new Date(now).toISOString().replace(/[-:.TZ]/g, "");
function isoWeekKeyFromTimestamp(value) {
  const d = new Date(Number(value || now));
  const dateText = new Intl.DateTimeFormat("en-CA", { timeZone: "Europe/Madrid", year: "numeric", month: "2-digit", day: "2-digit" }).format(d);
  const x = new Date(dateText + "T12:00:00Z");
  const day = (x.getUTCDay() + 6) % 7;
  x.setUTCDate(x.getUTCDate() - day + 3);
  const first = new Date(Date.UTC(x.getUTCFullYear(), 0, 4));
  const firstDay = (first.getUTCDay() + 6) % 7;
  first.setUTCDate(first.getUTCDate() - firstDay + 3);
  return x.getUTCFullYear() + "-W" + String(1 + Math.round((x - first) / 604800000)).padStart(2, "0");
}

async function snapshotCollections(names) {
  const snapshots = await Promise.all(names.map(name => db.collection(name).get()));
  const data = {};
  names.forEach((name, i) => {
    data[name] = snapshots[i].docs.map(doc => ({ id: doc.id, ...doc.data() }));
  });
  return data;
}
async function saveVerifiedBackup(data) {
  const ref = db.collection("backups").doc("manual_rotation_" + suffix);
  const payload = {
    scope: "manual_list_rotation",
    action: ACTION,
    timestamp: now,
    dateString: new Date(now).toLocaleString("es-ES", { timeZone: "Europe/Madrid" }),
    collections: data
  };
  await ref.set(payload, { merge: false });
  const saved = await ref.get();
  if (!saved.exists) throw new Error("No se pudo verificar la copia de seguridad.");
  const stored = saved.data().collections || {};
  for (const [name, records] of Object.entries(data)) {
    if (!Array.isArray(stored[name]) || stored[name].length !== records.length) {
      throw new Error("La copia de seguridad no coincide en " + name + ". No se modificarán las listas.");
    }
  }
  console.log("Copia de seguridad verificada: " + ref.id);
}
async function commitOperations(ops) {
  for (let i = 0; i < ops.length; i += 400) {
    const batch = db.batch();
    for (const op of ops.slice(i, i + 400)) {
      if (op.type === "set") batch.set(op.ref, op.data, { merge: false });
      else batch.delete(op.ref);
    }
    await batch.commit();
  }
}
async function updateWeeklyRotationProgress(requestId, status, step, message) {
  await db.collection("settings").doc("weeklyRotationProgress").set({
    requestId, status, step, message, updatedAt: Date.now(),
    updatedAtMadrid: new Date().toLocaleString("es-ES", { timeZone: "Europe/Madrid" })
  }, { merge: true });
}
async function runWeeklyRotation() {
  const requestId = String(process.env.ROTATION_REQUEST_ID || "").trim();
  if (!requestId) throw new Error("Falta el identificador de esta rotación semanal.");
  // Preflight: evitar iniciar una rotación que no pueda completarse por falta de tema destacado.
  const [activePreflight, editionSnap] = await Promise.all([
    db.collection("active_list").get(), db.collection("settings").doc("activeEdition").get()
  ]);
  if (activePreflight.empty) throw new Error("La lista activa está vacía. No se ha iniciado la rotación.");
  const edition = editionSnap.exists ? editionSnap.data() : {};
  const featuredUrl = String(edition.trackUrl || "").trim().split("?")[0];
  const featuredMatch = featuredUrl.match(/open\.spotify\.com\/(?:intl-[a-z]{2}\/)?track\/([A-Za-z0-9]{22})/);
  if (!featuredMatch) throw new Error("No hay un enlace válido guardado en Tema Destacado. No se ha movido ninguna lista.");
  const featuredTrackId = featuredMatch[1];
  await updateWeeklyRotationProgress(requestId, "running", 1, "Comprobaciones previas correctas. Guardando copia de seguridad y moviendo la lista activa a mensual.");
  console.log("ROTACIÓN SEMANAL · PASO 1/3: lista activa → mensual");
  await activeToMonthly();
  await updateWeeklyRotationProgress(requestId, "running", 2, "Lista activa archivada. Incorporando el tema destacado a la cola semanal.");
  console.log("ROTACIÓN SEMANAL · PASO 2/3: tema destacado → cola semanal");
  const [queueNow, publicNow] = await Promise.all([db.collection("submissions").get(), db.collection("weekly_public").get()]);
  const alreadyQueued = [...queueNow.docs, ...publicNow.docs].some(doc => String(doc.data().url || "").split("?")[0].includes(featuredTrackId));
  if (alreadyQueued) console.log("El tema destacado ya estaba en la cola semanal; se evita duplicarlo.");
  else await featuredToQueue();
  await updateWeeklyRotationProgress(requestId, "running", 3, "Tema destacado comprobado. Moviendo toda la cola semanal a la lista activa y verificando el resultado.");
  console.log("ROTACIÓN SEMANAL · PASO 3/3: cola semanal + destacado → lista activa");
  await queueToActive();
  const [activeFinal, queueFinal, publicFinal] = await Promise.all([db.collection("active_list").get(), db.collection("submissions").get(), db.collection("weekly_public").get()]);
  if (!queueFinal.empty || !publicFinal.empty || activeFinal.empty) throw new Error("La comprobación final no coincide: activa=" + activeFinal.size + ", cola=" + queueFinal.size + ", espejo público=" + publicFinal.size + ".");
  await updateWeeklyRotationProgress(requestId, "success", 3, "Rotación terminada. " + activeFinal.size + " temas en la lista activa; cola semanal vacía. Todas las comprobaciones correctas.");
  console.log("ROTACIÓN SEMANAL COMPLETADA: activa=" + activeFinal.size + ", submissions=0, weekly_public=0.");
}
async function activeToMonthly() {
  const data = await snapshotCollections(["active_list", "monthly_list", "annual_list"]);
  const active = data.active_list;
  if (!active.length) throw new Error("La lista activa está vacía. No hay temas que pasar a mensual.");
  await saveVerifiedBackup(data);

  const monthly = data.monthly_list.map(item => ({
    id: item.id,
    data: Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id"))
  }));
  for (const item of active) {
    monthly.push({
      id: "manual_" + suffix + "_" + item.id,
      data: {
        ...Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id")),
        weekKey: isoWeekKeyFromTimestamp(now)
      }
    });
  }
  monthly.sort((a, b) => Number(a.data.timestamp || 0) - Number(b.data.timestamp || 0));
  const annual = data.annual_list.map(item => ({
    id: item.id,
    data: Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id"))
  }));

  const ops = [];
  const monthlyRef = db.collection("monthly_list");
  const annualRef = db.collection("annual_list");
  const oldMonthlyIds = new Set(data.monthly_list.map(item => item.id));
  const newMonthlyIds = new Set(monthly.map(item => item.id));
  for (const item of monthly) ops.push({ type: "set", ref: monthlyRef.doc(item.id), data: item.data });
  for (const id of oldMonthlyIds) if (!newMonthlyIds.has(id)) ops.push({ type: "delete", ref: monthlyRef.doc(id) });
  for (const item of annual) {
    if (String(item.id).startsWith("manual_archive_")) {
      ops.push({ type: "set", ref: annualRef.doc(item.id), data: item.data });
    }
  }
  for (const item of active) ops.push({ type: "delete", ref: db.collection("active_list").doc(item.id) });
  await commitOperations(ops);

  const [activeCheck, monthlyCheck] = await Promise.all([
    db.collection("active_list").get(), db.collection("monthly_list").get()
  ]);
  const expectedMonthlyIds = new Set(monthly.map(item => item.id));
  const actualMonthlyIds = new Set(monthlyCheck.docs.map(doc => doc.id));
  const missingMonthly = [...expectedMonthlyIds].filter(id => !actualMonthlyIds.has(id));
  if (!activeCheck.empty || monthlyCheck.size !== monthly.length || missingMonthly.length) {
    throw new Error("La verificación posterior no coincide: activa=" + activeCheck.size + ", mensual=" + monthlyCheck.size + "/" + monthly.length + ", faltan=" + missingMonthly.length + ". Conserva la copia de seguridad y revisa Firebase.");
  }
  console.log("Correcto: " + active.length + " temas movidos a monthly_list. La lista activa queda vacía; el límite se controla por semanas, no por canciones.");
}


async function annualToMonthly() {
  const data = await snapshotCollections(["monthly_list", "annual_list"]);
  const monthly = data.monthly_list;
  const annual = data.annual_list;
  if (!annual.length) throw new Error("La lista anual está vacía. No hay temas que incorporar a mensual.");
  await saveVerifiedBackup(data);

  // Los temas que ya están en mensual conservan sus IDs. Los de anual reciben
  // IDs nuevos para impedir colisiones y garantizar que no se sobrescriba nada.
  const monthlyIds = new Set(monthly.map(item => item.id));
  const moved = annual.map(item => ({
    id: "annual_to_monthly_" + suffix + "_" + item.id,
    data: {
      ...Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id")),
      weekKey: item.weekKey || isoWeekKeyFromTimestamp(item.timestamp)
    }
  }));
  const monthlyRef = db.collection("monthly_list");
  const annualRef = db.collection("annual_list");
  const ops = [];
  for (const item of moved) {
    if (monthlyIds.has(item.id)) throw new Error("Colisión inesperada de ID al combinar mensual y anual: " + item.id);
    ops.push({ type: "set", ref: monthlyRef.doc(item.id), data: item.data });
  }
  for (const item of annual) ops.push({ type: "delete", ref: annualRef.doc(item.id) });
  await commitOperations(ops);

  const [monthlyCheck, annualCheck] = await Promise.all([
    monthlyRef.get(), annualRef.get()
  ]);
  const expectedCount = monthly.length + annual.length;
  const expectedIds = new Set([...monthly.map(item => item.id), ...moved.map(item => item.id)]);
  const actualIds = new Set(monthlyCheck.docs.map(doc => doc.id));
  const missing = [...expectedIds].filter(id => !actualIds.has(id));
  if (monthlyCheck.size !== expectedCount || !annualCheck.empty || missing.length) {
    throw new Error("Verificación fallida: mensual=" + monthlyCheck.size + "/" + expectedCount +
      ", anual restante=" + annualCheck.size + ", faltan=" + missing.length +
      ". La copia de seguridad está guardada; revisa Firebase.");
  }
  console.log("Correcto: " + annual.length + " temas de annual_list incorporados a monthly_list. Total mensual: " +
    monthlyCheck.size + ". annual_list queda vacía. Spotify no se ha modificado.");
}

async function featuredToQueue() {
  const editionSnap = await db.collection("settings").doc("activeEdition").get();
  const edition = editionSnap.exists ? editionSnap.data() : {};
  const url = String(edition.trackUrl || "").trim().split("?")[0];
  const match = url.match(/open\.spotify\.com\/(?:intl-[a-z]{2}\/)?track\/([A-Za-z0-9]{22})/);
  if (!match) throw new Error("No hay un enlace válido guardado en Tema Destacado.");
  const trackId = match[1];
  const [queueSnap, publicSnap, activeSnap] = await Promise.all([
    db.collection("submissions").get(), db.collection("weekly_public").get(), db.collection("active_list").get()
  ]);
  if ([...queueSnap.docs, ...publicSnap.docs].some(d => String(d.data().url || "").split("?")[0].includes(trackId))) {
    throw new Error("El Tema Destacado ya está en la cola semanal. No se ha duplicado.");
  }
  const backupRef = db.collection("backups").doc("featured_queue_" + suffix);
  await backupRef.set({
    scope: "featured_track_to_weekly_queue", action: ACTION, timestamp: now,
    collections: {
      submissions: queueSnap.docs.map(d => ({id:d.id,...d.data()})),
      weekly_public: publicSnap.docs.map(d => ({id:d.id,...d.data()})),
      activeEdition: edition,
      active_list: activeSnap.docs.map(d => ({id:d.id,...d.data()}))
    }
  });
  const backup = await backupRef.get();
  if (!backup.exists || backup.data().collections.submissions.length !== queueSnap.size ||
      backup.data().collections.weekly_public.length !== publicSnap.size) {
    throw new Error("No se pudo verificar la copia de seguridad. No se añadirá el tema.");
  }
  const data = {
    artist: String(edition.featuredArtist || edition.trackArtist || activeSnap.docs.find(d => String(d.data().url || "").split("?")[0] === url)?.data().artist || "Tema destacado").trim(),
    title: String(edition.featuredTitle || edition.trackTitle || activeSnap.docs.find(d => String(d.data().url || "").split("?")[0] === url)?.data().title || "Tema destacado").trim(),
    url, email: "", timestamp: now,
    dateString: new Date(now).toLocaleString("es-ES", {timeZone:"Europe/Madrid"}),
    votes: 0, voters: [], source: "featured_track"
  };
  const id = "featured_" + trackId;
  const batch = db.batch();
  batch.set(db.collection("submissions").doc(id), data);
  batch.set(db.collection("weekly_public").doc(id), {
    artist:data.artist,title:data.title,url,timestamp:now,source:"featured_track"
  });
  await batch.commit();
  const [q,p] = await Promise.all([
    db.collection("submissions").doc(id).get(),
    db.collection("weekly_public").doc(id).get()
  ]);
  if (!q.exists || !p.exists) throw new Error("No se pudo verificar la incorporación.");
  console.log("Tema destacado añadido a la cola semanal interna. Spotify no se ha modificado.");
}

async function queueAppendActive() {
  const data = await snapshotCollections(["submissions", "active_list", "weekly_public"]);
  const queue = data.submissions.slice().sort((a,b) => Number(a.timestamp || 0) - Number(b.timestamp || 0));
  const active = data.active_list;
  if (!queue.length) throw new Error("La cola semanal está vacía.");
  await saveVerifiedBackup(data);

  const activeRef = db.collection("active_list");
  const existingUrls = new Set(active.map(x => String(x.url || "").split("?")[0]).filter(Boolean));
  const existingIds = new Set(active.map(x => x.id));
  const uniqueQueue = [];
  for (const item of queue) {
    const url = String(item.url || "").split("?")[0];
    if ((url && existingUrls.has(url)) || existingIds.has(item.id)) continue;
    uniqueQueue.push(item);
    if (url) existingUrls.add(url);
    existingIds.add(item.id);
  }
  if (!uniqueQueue.length) throw new Error("Todas las canciones de la cola ya están en ON AIR. No se ha añadido nada.");

  const maxTimestamp = active.reduce((max,item)=>Math.max(max,Number(item.timestamp)||0),now);
  const ops = [];
  uniqueQueue.forEach((item,index) => {
    const record = Object.fromEntries(Object.entries(item).filter(([key])=>key!=="id"));
    const id = item.id && !active.some(x=>x.id===item.id) ? item.id : "weekly_append_" + suffix + "_" + index;
    ops.push({type:"set",ref:activeRef.doc(id),data:{
      ...record,
      timestamp: maxTimestamp + index + 1,
      dateString: record.dateString || new Date(now).toLocaleString("es-ES",{timeZone:"Europe/Madrid"}),
      votes: 0,
      voters: []
    }});
  });
  await commitOperations(ops);
  const check = await activeRef.get();
  if (check.size !== active.length + uniqueQueue.length) {
    throw new Error("La verificación no coincide: ON AIR tiene " + check.size + " canciones; se esperaban " + (active.length + uniqueQueue.length) + ". La cola semanal se conserva y hay copia de seguridad.");
  }
  console.log("Correcto: " + uniqueQueue.length + " canciones añadidas al final de ON AIR. La cola semanal y las canciones que ya estaban activas se conservaron.");
}

async function queueToActive() {
  const data = await snapshotCollections(["submissions", "active_list", "weekly_public"]);
  const queue = data.submissions;
  const active = data.active_list;
  const publicWeekly = data.weekly_public;

  // La web pública lee weekly_public, mientras el administrador autenticado lee submissions.
  // Limpiamos también el espejo público de los temas que ya están en active_list.
  const activeUrls = new Set(active.map(x => String(x.url || "").split("?")[0]).filter(Boolean));
  const activeIds = new Set(active.map(x => x.id));
  const stalePublic = publicWeekly.filter(x =>
    activeIds.has(x.id) || (x.url && activeUrls.has(String(x.url).split("?")[0]))
  );

  if (!queue.length && !stalePublic.length) {
    throw new Error("La cola semanal ya está vacía y su espejo público está sincronizado.");
  }
  if (queue.length && active.length) {
    throw new Error("La lista activa todavía contiene " + active.length + " temas. Primero pásala a mensual para evitar sobrescribir canciones.");
  }
  await saveVerifiedBackup(data);

  const ops = [];
  const activeRef = db.collection("active_list");
  for (const item of queue) {
    const record = Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id"));
    ops.push({ type: "set", ref: activeRef.doc(item.id), data: {
      ...record,
      timestamp: Number(record.timestamp || now),
      dateString: record.dateString || new Date(now).toLocaleString("es-ES", { timeZone: "Europe/Madrid" }),
      votes: 0,
      voters: []
    }});
    ops.push({ type: "delete", ref: db.collection("submissions").doc(item.id) });
  }
  for (const item of publicWeekly) {
    const matchesMovedQueue = queue.some(q =>
      q.id === item.id || (q.url && item.url && String(q.url).split("?")[0] === String(item.url).split("?")[0])
    );
    if (matchesMovedQueue || stalePublic.some(x => x.id === item.id)) {
      ops.push({ type: "delete", ref: db.collection("weekly_public").doc(item.id) });
    }
  }
  await commitOperations(ops);

  const [activeCheck, queueCheck, publicCheck] = await Promise.all([
    db.collection("active_list").get(),
    db.collection("submissions").get(),
    db.collection("weekly_public").get()
  ]);
  if (queue.length && (activeCheck.size !== active.length + queue.length || queueCheck.size !== 0)) {
    throw new Error("La verificación posterior no coincide. Conserva la copia de seguridad manual y revisa Firebase.");
  }
  const remainingPublicStale = publicCheck.docs.filter(d => {
    const x = d.data(), url = String(x.url || "").split("?")[0];
    return activeIds.has(d.id) || (url && activeUrls.has(url));
  });
  if (remainingPublicStale.length) {
    throw new Error("La cola interna se movió, pero quedan entradas antiguas en weekly_public. Revisa Firebase.");
  }

  if (queue.length) {
    await db.collection("settings").doc("activeEdition").set({
      votingActive: true,
      votingReopenedAt: new Date(now).toLocaleString("es-ES", { timeZone: "Europe/Madrid" }),
      lastManualRotationAt: now
    }, { merge: true });
    console.log("Correcto: " + queue.length + " temas movidos de submissions a active_list y retirados de weekly_public.");
  } else {
    console.log("Correcto: " + stalePublic.length + " entradas antiguas retiradas de weekly_public. La lista activa se conserva intacta.");
  }
}


async function mergeWeeklyPublicIntoSubmissions() {
  const cutoff = Date.parse("2026-12-18T00:00:00+01:00");
  const madridDateTime = new Date(now).toLocaleString("es-ES", { timeZone: "Europe/Madrid" });
  const [queueSnap, publicSnap] = await Promise.all([
    db.collection("submissions").get(),
    db.collection("weekly_public").get()
  ]);
  const queue = queueSnap.docs.map(doc => ({ id: doc.id, ...doc.data() }));
  const publicRows = publicSnap.docs.map(doc => ({ id: doc.id, ...doc.data() }));
  console.log("Antes de unificar: submissions=" + queue.length + ", weekly_public=" + publicRows.length);
  const normalizeUrl = value => String(value || "").trim().split("?")[0].replace(/\/$/, "");
  const queueById = new Map(queue.map(item => [item.id, item]));
  const queueByUrl = new Map();
  for (const item of queue) {
    const url = normalizeUrl(item.url);
    if (url && queueByUrl.has(url)) throw new Error("Hay canciones duplicadas por URL dentro de submissions. Se cancela sin cambios.");
    if (url) queueByUrl.set(url, item);
  }

  // weekly_public ya contiene la vista completa (43); importar solo las canciones
  // que realmente falten en submissions, comparando primero ID y después URL.
  const additions = [];
  const matchedPublicByQueueId = new Map();
  const seenPublicUrls = new Set();
  for (const item of publicRows) {
    const url = normalizeUrl(item.url);
    if (url && seenPublicUrls.has(url)) continue;
    if (url) seenPublicUrls.add(url);
    const match = queueById.get(item.id) || (url ? queueByUrl.get(url) : null);
    if (match) {
      matchedPublicByQueueId.set(match.id, item);
      continue;
    }
    additions.push({ id: item.id, data: Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id")) });
  }
  const finalCount = queue.length + additions.length;
  console.log("Unión sin duplicados: submissions=" + queue.length +
    ", nuevos desde weekly_public=" + additions.length + ", total=" + finalCount);
  if (finalCount !== 43) {
    throw new Error("La unión real produce " + finalCount + " canciones, no 43. No se ha modificado ninguna colección.");
  }

  const isBeforeCutoff = item => {
    let stamp = item.timestamp;
    if (stamp && typeof stamp.toMillis === "function") stamp = stamp.toMillis();
    stamp = Number(stamp || 0);
    if (stamp > 0) return stamp < cutoff;
    const raw = String(item.dateString || "").trim();
    const m = raw.match(/^(\d{1,2})[\/.-](\d{1,2})[\/.-](\d{4})/);
    if (m) return Date.UTC(Number(m[3]), Number(m[2])-1, Number(m[1])) < Date.UTC(2026,11,18);
    const parsed = Date.parse(raw);
    return Number.isFinite(parsed) && parsed < cutoff;
  };

  const adjustedDateIds = new Set();
  const finalRows = [...queue, ...additions].map(item => {
    const publicMatch = matchedPublicByQueueId.get(item.id) || {};
    const itemData = item.data && typeof item.data === "object" ? item.data : Object.fromEntries(Object.entries(item).filter(([key]) => key !== "id"));
    const data = { ...Object.fromEntries(Object.entries(publicMatch).filter(([key]) => key !== "id")), ...itemData };
    const publicDateIsOld = isBeforeCutoff(publicMatch);
    if (isBeforeCutoff(data) || publicDateIsOld) {
      adjustedDateIds.add(item.id);
      data.timestamp = now;
      data.dateString = madridDateTime;
    }
    return { id: item.id, data };
  });

  const backupRef = db.collection("backups").doc("weekly_queue_unification_" + suffix);
  await backupRef.set({
    scope: "weekly_queue_unification",
    action: ACTION,
    timestamp: now,
    dateString: madridDateTime,
    counts: { submissions: queue.length, weekly_public: publicRows.length, expectedFinal: 43 },
    collections: { submissions: queue, weekly_public: publicRows }
  }, { merge: false });
  const backupSnap = await backupRef.get();
  if (!backupSnap.exists ||
      backupSnap.data().collections.submissions.length !== queue.length ||
      backupSnap.data().collections.weekly_public.length !== publicRows.length) {
    throw new Error("La copia de seguridad no se ha verificado. No se ha modificado ninguna lista.");
  }
  console.log("Copia de seguridad verificada: " + backupRef.id);

  const oldPublicById = new Map(publicRows.map(item => [item.id, item]));
  const operations = [];
  const submissionsRef = db.collection("submissions");
  const publicRef = db.collection("weekly_public");
  const existingQueueIds = new Set(queue.map(item => item.id));
  for (const item of finalRows) {
    if (!existingQueueIds.has(item.id)) {
      operations.push({ type: "set", ref: submissionsRef.doc(item.id), data: item.data });
    } else {
      const original = queue.find(x => x.id === item.id);
      if (original && adjustedDateIds.has(item.id)) {
        operations.push({ type: "update", ref: submissionsRef.doc(item.id), data: {
          timestamp: item.data.timestamp, dateString: item.data.dateString
        }});
      }
    }
  }

  const privateKeys = new Set(["id", "email", "voters", "ip", "ipAddress", "userAgent"]);
  const safePublicData = value => Object.fromEntries(Object.entries(value).filter(([key]) => !privateKeys.has(key)));
  const publicRowsFinal = finalRows.map(item => {
    const previousPublic = oldPublicById.get(item.id) || {};
    return {
      id: item.id,
      data: { ...safePublicData(previousPublic), ...safePublicData(item.data) }
    };
  });
  const finalIds = new Set(publicRowsFinal.map(item => item.id));
  for (const item of publicRowsFinal) operations.push({ type: "set", ref: publicRef.doc(item.id), data: item.data });
  for (const item of publicRows) if (!finalIds.has(item.id)) {
    operations.push({ type: "delete", ref: publicRef.doc(item.id) });
  }

  for (let i = 0; i < operations.length; i += 400) {
    const batch = db.batch();
    for (const op of operations.slice(i, i + 400)) {
      if (op.type === "set") batch.set(op.ref, op.data, { merge: false });
      else if (op.type === "update") batch.update(op.ref, op.data);
      else batch.delete(op.ref);
    }
    await batch.commit();
  }

  const [queueCheck, publicCheck] = await Promise.all([submissionsRef.get(), publicRef.get()]);
  const queueIds = new Set(queueCheck.docs.map(doc => doc.id));
  const publicIds = new Set(publicCheck.docs.map(doc => doc.id));
  const mismatch = [...queueIds].some(id => !publicIds.has(id)) || [...publicIds].some(id => !queueIds.has(id));
  if (queueCheck.size !== 43 || publicCheck.size !== 43 || mismatch) {
    throw new Error("Verificación posterior fallida: submissions=" + queueCheck.size +
      ", weekly_public=" + publicCheck.size + ". La copia de seguridad está disponible: " + backupRef.id);
  }
  console.log("Correcto: submissions=43 y weekly_public=43, con los mismos IDs. Fechas anteriores al 18/12/2026 actualizadas al 20/12/2026. Correos excluidos del espejo público. Spotify y listas active/monthly/annual intactas.");
}

(async () => {
  if (ACTION === "weekly_rotation") await runWeeklyRotation();
  else if (ACTION === "active_to_monthly") await activeToMonthly();
  else if (ACTION === "annual_to_monthly") await annualToMonthly();
  else if (ACTION === "queue_to_active") await queueToActive();
  else if (ACTION === "queue_append_active") await queueAppendActive();
  else if (ACTION === "featured_to_queue") await featuredToQueue();
  else if (ACTION === "merge_weekly_public_into_submissions") await mergeWeeklyPublicIntoSubmissions();
  await db.collection("settings").doc("manualListRotation").set({
    lastAction: ACTION, lastRunAt: now, lastStatus: "success"
  }, { merge: true });
})().catch(async error => {
  console.error(error);
  try {
    if (ACTION === "weekly_rotation") await db.collection("settings").doc("weeklyRotationProgress").set({
      requestId: String(process.env.ROTATION_REQUEST_ID || "").trim(), status: "error", step: 0,
      message: String(error.message || error).slice(0, 700), updatedAt: Date.now()
    }, { merge: true });
    await db.collection("settings").doc("manualListRotation").set({
      lastAction: ACTION, lastRunAt: now, lastStatus: "error",
      lastError: String(error.message || error).slice(0, 500)
    }, { merge: true });
  } catch (_) {}
  process.exit(1);
});
