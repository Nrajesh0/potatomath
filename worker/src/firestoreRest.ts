import { ApiError } from "./googleAuth";

export const SERVER_TIMESTAMP = { __serverTimestamp: true } as const;
export type DocData = Record<string, unknown>;

export interface FirestoreDocSnapshot {
  path: string;
  id: string;
  parentId: string;
  readonly createTime?: string;
  exists: boolean;
  data(): DocData | undefined;
}

export interface QueryFilter {
  field: string;
  op: "EQUAL" | "LESS_THAN" | "GREATER_THAN" | "LESS_THAN_OR_EQUAL" | "GREATER_THAN_OR_EQUAL";
  value: unknown;
}

type FirestoreValue =
  | { nullValue: null }
  | { booleanValue: boolean }
  | { integerValue: string }
  | { doubleValue: number }
  | { timestampValue: string }
  | { stringValue: string }
  | { arrayValue: { values?: FirestoreValue[] } }
  | { mapValue: { fields?: Record<string, FirestoreValue> } };

interface FirestoreRestDocument {
  createTime?: string;
  name: string;
  fields?: Record<string, FirestoreValue>;
}

interface FieldTransform {
  fieldPath: string;
  setToServerValue: "REQUEST_TIME";
}

interface FirestoreWrite {
  update?: { name: string; fields: Record<string, FirestoreValue> };
  delete?: string;
  updateMask?: { fieldPaths: string[] };
  updateTransforms?: FieldTransform[];
  currentDocument?: { exists?: boolean };
}

function escapeFieldSegment(seg: string): string {
  return /^[a-zA-Z_][a-zA-Z0-9_]*$/.test(seg) ? seg : `\`${seg.replace(/`/g, "\\`")}\``;
}

function encodeValue(val: unknown): FirestoreValue {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    if (Number.isInteger(val) && Number.isSafeInteger(val)) {
      return { integerValue: String(val) };
    }
    return { doubleValue: Number.isFinite(val) ? val : 0 };
  }
  if (typeof val === "string") return { stringValue: val };
  if (val instanceof Date) return { timestampValue: val.toISOString() };
  if (Array.isArray(val)) {
    return { arrayValue: { values: val.map((item) => encodeValue(item)) } };
  }
  if (typeof val === "object") {
    const fields: Record<string, FirestoreValue> = {};
    for (const [k, v] of Object.entries(val as Record<string, unknown>)) {
      if (v !== undefined && v !== SERVER_TIMESTAMP) {
        fields[k] = encodeValue(v);
      }
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

function decodeValue(val: FirestoreValue | undefined): unknown {
  if (!val) return undefined;
  if ("nullValue" in val) return null;
  if ("booleanValue" in val) return val.booleanValue;
  if ("integerValue" in val) return Number(val.integerValue);
  if ("doubleValue" in val) return val.doubleValue;
  if ("timestampValue" in val) return Date.parse(val.timestampValue);
  if ("stringValue" in val) return val.stringValue;
  if ("arrayValue" in val) return (val.arrayValue.values ?? []).map((item) => decodeValue(item));
  if ("mapValue" in val) {
    const out: DocData = {};
    for (const [k, v] of Object.entries(val.mapValue.fields ?? {})) {
      out[k] = decodeValue(v);
    }
    return out;
  }
  return undefined;
}

function decodeDocFields(fields?: Record<string, FirestoreValue>): DocData {
  const out: DocData = {};
  for (const [k, v] of Object.entries(fields ?? {})) {
    out[k] = decodeValue(v);
  }
  return out;
}

function encodeDocumentWrite(
  fullName: string,
  data: DocData,
  mode: "create" | "set" | "merge" | "update"
): FirestoreWrite {
  const fields: Record<string, FirestoreValue> = {};
  const maskPaths: string[] = [];
  const transforms: FieldTransform[] = [];

  for (const [k, v] of Object.entries(data)) {
    if (v === undefined) continue;
    const escaped = escapeFieldSegment(k);
    if (v === SERVER_TIMESTAMP) {
      transforms.push({ fieldPath: escaped, setToServerValue: "REQUEST_TIME" });
    } else {
      fields[k] = encodeValue(v);
      if (mode === "merge" || mode === "update") {
        maskPaths.push(escaped);
      }
    }
  }

  const write: FirestoreWrite = {
    update: { name: fullName, fields },
  };
  if (mode === "merge" || mode === "update") {
    write.updateMask = { fieldPaths: maskPaths };
  }
  if (transforms.length > 0) {
    write.updateTransforms = transforms;
  }
  if (mode === "create") {
    write.currentDocument = { exists: false };
  } else if (mode === "update") {
    write.currentDocument = { exists: true };
  }
  return write;
}

function makeSnapshot(relPath: string, doc?: FirestoreRestDocument): FirestoreDocSnapshot {
  const parts = relPath.split("/");
  const id = parts[parts.length - 1] ?? "";
  const parentId = parts.length >= 2 ? parts[parts.length - 2] : "";
  const decoded = doc ? decodeDocFields(doc.fields) : undefined;
  return {
    path: relPath,
    id,
    parentId,
    exists: Boolean(doc),
    createTime: doc?.createTime,
    data: () => decoded,
  };
}

export class FirestoreTx {
  private readonly writes: FirestoreWrite[] = [];

  constructor(
    private readonly client: FirestoreRestClient,
    private readonly transactionId: string,
    initial: FirestoreDocSnapshot[] = []
  ) {
    for (const doc of initial) this.snapshots.set(doc.path, doc);
  }

  // A transaction reads a single snapshot, including the device guard.
  private readonly snapshots = new Map<string, FirestoreDocSnapshot>();

  async get(relPath: string): Promise<FirestoreDocSnapshot> {
    return (await this.getAll(relPath))[0];
  }

  async getAll(...relPaths: string[]): Promise<FirestoreDocSnapshot[]> {
    const missing = [...new Set(relPaths.filter(path => !this.snapshots.has(path)))];
    if (missing.length) {
      const docs = await this.client.batchGet(missing, this.transactionId);
      missing.forEach((path, i) => this.snapshots.set(path, docs[i]));
    }
    return relPaths.map(path => this.snapshots.get(path)!);
  }

  async query(
    collectionPath: string,
    filters: QueryFilter[],
    limit: number,
    descending: string[] = [],
    afterDocumentId?: string
  ): Promise<FirestoreDocSnapshot[]> {
    return this.client.queryCollection(collectionPath, filters, limit, this.transactionId, descending, afterDocumentId);
  }

  create(relPath: string, data: DocData): void {
    this.writes.push(encodeDocumentWrite(this.client.docResourceName(relPath), data, "create"));
  }

  set(relPath: string, data: DocData, options?: { merge?: boolean }): void {
    this.writes.push(
      encodeDocumentWrite(
        this.client.docResourceName(relPath),
        data,
        options?.merge ? "merge" : "set"
      )
    );
  }

  update(relPath: string, data: DocData): void {
    this.writes.push(encodeDocumentWrite(this.client.docResourceName(relPath), data, "update"));
  }

  delete(relPath: string): void {
    this.writes.push({ delete: this.client.docResourceName(relPath) });
  }

  getPendingWrites(): FirestoreWrite[] {
    return this.writes;
  }
}

export class FirestoreRestClient {
  // Per-client counters for this request, not billed units. Never collect paths or payloads.
  readonly usage = { dbMs:0, commitMs:0, aborts:0, requests: 0, lookups: 0, queries: 0, returnedRows: 0, committedWrites: 0, transactions: 0 };
  private readonly baseDocsPath: string;
  private readonly baseUrl: string;

  constructor(
    projectId: string,
    databaseId: string,
    private readonly getToken: () => Promise<string>,
    private readonly checkSession?: (tx: FirestoreTx) => Promise<void>
  ) {
    this.baseDocsPath = `projects/${projectId}/databases/${databaseId}/documents`;
    this.baseUrl = `https://firestore.googleapis.com/v1/${this.baseDocsPath}`;
  }

  docResourceName(relPath: string): string {
    const clean = relPath.replace(/^\/+/, "");
    return `${this.baseDocsPath}/${clean}`;
  }

  private relPathFromName(fullName: string): string {
    const prefix = `${this.baseDocsPath}/`;
    return fullName.startsWith(prefix) ? fullName.slice(prefix.length) : fullName;
  }

  private async requestJson<T>(url: string, init: RequestInit): Promise<T> {
    const started=Date.now();
    try { return await this.timedRequest<T>(url,init); }
    finally {
      const elapsed=Math.max(0,Date.now()-started);
      this.usage.dbMs+=elapsed;
      if(url.endsWith(":commit"))this.usage.commitMs+=elapsed;
    }
  }

  private async timedRequest<T>(url:string,init:RequestInit):Promise<T>{
    const token = await this.getToken();
    this.usage.requests++;
    const res = await fetch(url, {
      ...init,
      redirect: "manual",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
        ...(init.headers ?? {}),
      },
    });
    const text = await res.text();
    let parsed: unknown = {};
    if (text) {
      try {
        parsed = JSON.parse(text);
      } catch {
        if (res.ok) throw new ApiError("unavailable", "Invalid database response.");
        parsed = {};
      }
    }
    if (!res.ok) {
      const errObj = (parsed as { error?: { status?: string; message?: string } })?.error;
      const status = errObj?.status ?? "";
      const message = "Database request failed.";
      if (status === "ABORTED") {
        this.usage.aborts++;
        throw new ApiError("already-exists", "Database transaction aborted.", 409);
      }
      if (status === "ALREADY_EXISTS") {
        throw new ApiError("already-exists", message, 409);
      }
      if (status === "NOT_FOUND") {
        throw new ApiError("not-found", message, 404);
      }
      if (status === "FAILED_PRECONDITION") {
        throw new ApiError("failed-precondition", message, 412);
      }
      // Firestore receives the Worker's service credential, never the player's.
      // A rejected service credential must not tell a client it lost its device.
      if (res.status === 401 || res.status === 403 || res.status === 429 ||
          status === "PERMISSION_DENIED" || status === "UNAUTHENTICATED" ||
          status === "RESOURCE_EXHAUSTED" || status === "UNAVAILABLE") {
        throw new ApiError("unavailable", "Cloud storage is unavailable. Try again later.");
      }
      throw new ApiError("internal", `Firestore error (${status || res.status}): ${message}`);
    }
    if (!text || !parsed || typeof parsed !== "object" || "error" in parsed) {
      throw new ApiError("unavailable", "Incomplete database response.");
    }
    return parsed as T;
  }

  async getDoc(relPath: string): Promise<FirestoreDocSnapshot> {
    const snaps = await this.batchGet([relPath]);
    return snaps[0];
  }

  // Opt in per request when the first reads are known before checking the session.
  // Every retry obtains a new transaction and fresh snapshots.
  private initialPaths?: () => string[];
  startWithReads(paths: () => string[]) {
    this.initialPaths = paths;
  }

  async batchGet(relPaths: string[], transactionId?: string, begin?: (id:string)=>void): Promise<FirestoreDocSnapshot[]> {
    if (begin && (transactionId || !relPaths.length || relPaths.length > 100))
      throw new ApiError("internal", "Invalid initial read batch.");
    if (relPaths.length === 0) return [];
    const resultsByPath = new Map<string, FirestoreDocSnapshot>();

    const unique = [...new Set(relPaths)];
    for (let i = 0; i < unique.length; i += 100) {
      const chunk = unique.slice(i, i + 100);
      this.usage.lookups += chunk.length;
      const body: Record<string, unknown> = {
        documents: chunk.map((p) => this.docResourceName(p)),
      };
      if (begin) body.newTransaction = {readWrite:{}};
      else if (transactionId) body.transaction = transactionId;

      const entries = await this.requestJson<
        Array<{ found?: FirestoreRestDocument; missing?: string; transaction?: string }>
      >(`${this.baseUrl}:batchGet`, {
        method: "POST",
        body: JSON.stringify(body),
      });

      const outstanding = new Set(chunk.map(path => this.docResourceName(path)));
      if (!Array.isArray(entries)) throw new ApiError("unavailable", "Invalid database batch.");
      if (begin) {
        const first = entries[0];
        if (typeof first?.transaction !== "string" || !first.transaction.trim())
          throw new ApiError("unavailable", "Database transaction did not start.");
        begin(first.transaction);
        if (!first.found && !first.missing) entries.shift();
      }
      for (const entry of entries) {
        const name = entry?.found?.name ?? entry?.missing;
        if (!name || !outstanding.delete(name) || (entry.found && entry.missing)) {
          throw new ApiError("unavailable", "Unexpected database document.");
        }
        if (entry.found) {
          const rel = this.relPathFromName(entry.found.name);
          resultsByPath.set(rel, makeSnapshot(rel, entry.found));
        } else if (entry.missing) {
          const rel = this.relPathFromName(entry.missing);
          resultsByPath.set(rel, makeSnapshot(rel, undefined));
        }
      }
      if (outstanding.size) throw new ApiError("unavailable", "Incomplete database batch.");
    }

    return relPaths.map(p => resultsByPath.get(p)!);
  }

  // Aggregate on the server so admin totals never load raw purchase jobs.
  async pendingSafety(after:string):Promise<FirestoreDocSnapshot[]> {
    if(after&&!/^[A-Za-z0-9_-]{1,128}$/.test(after))throw Error("Invalid cursor");
    const structuredQuery={
      from:[{collectionId:"player_safety",allDescendants:true}],
      where:{fieldFilter:{field:{fieldPath:"pending"},op:"EQUAL",value:{booleanValue:true}}},
      orderBy:[{field:{fieldPath:"__name__"},direction:"ASCENDING"}],
      ...(after?{startAt:{before:false,values:[{referenceValue:this.docResourceName("users/"+after+"/player_safety/state")}]}}:{}),
      limit:11
    };
    this.usage.queries++;
    const rows=await this.requestJson<Array<{document?:FirestoreRestDocument}>>(this.baseUrl+":runQuery",
      {method:"POST",body:JSON.stringify({structuredQuery})});
    if(!Array.isArray(rows)||rows.some(row=>!row||"error" in row))throw Error("Incomplete queue");
    return rows.flatMap(row=>row.document?[makeSnapshot(this.relPathFromName(row.document.name),row.document)]:[]);
  }

  async countCollection(collectionId:string, filter?:QueryFilter, allDescendants=false):Promise<number> {
    if(!/^[a-z_]+$/.test(collectionId))throw Error("Invalid collection");
    const structuredQuery = {
      from:[{collectionId,allDescendants}],
      ...(filter ? {where:{fieldFilter:{field:{fieldPath:escapeFieldSegment(filter.field)},
        op:filter.op,value:encodeValue(filter.value)}}} : {})
    };
    this.usage.queries++;
    const rows=await this.requestJson<Array<{result?:{aggregateFields?:{total?:{integerValue?:string}}}}>>(
      this.baseUrl+":runAggregationQuery", {method:"POST",body:JSON.stringify({
        structuredAggregationQuery:{structuredQuery,aggregations:[{alias:"total",count:{}}]}
      })});
    if(!Array.isArray(rows)||rows.some(row=>!row||"error" in row))throw Error("Incomplete count");
    const results=rows.filter(row=>row.result);
    const raw=results[0]?.result?.aggregateFields?.total?.integerValue;
    if(results.length!==1||typeof raw!=="string"||!/^\d+$/.test(raw)||!Number.isSafeInteger(Number(raw)))throw Error("Invalid count");
    return Number(raw);
  }

  async queryCollection(
    collectionPath: string,
    filters: QueryFilter[],
    limit: number,
    transactionId?: string,
    descending: string[] = [],
    afterDocumentId?: string
  ): Promise<FirestoreDocSnapshot[]> {
    const parts = collectionPath.replace(/^\/+/, "").split("/");
    const collectionId = parts[parts.length - 1];
    const parentRel = parts.slice(0, -1).join("/");
    const parentUrl = parentRel ? `${this.baseUrl}/${parentRel}` : this.baseUrl;

    const fieldFilters = filters.map((f) => ({
      fieldFilter: {
        field: { fieldPath: escapeFieldSegment(f.field) },
        op: f.op,
        value: encodeValue(f.value),
      },
    }));

    const structuredQuery: Record<string, unknown> = {
      from: [{ collectionId }],
      limit,
    };
    if (afterDocumentId) {
      if (descending.length || afterDocumentId.includes("/")) throw new Error("Invalid document cursor");
      structuredQuery.orderBy = [{ field: { fieldPath: "__name__" }, direction: "ASCENDING" }];
      structuredQuery.startAt = { before: false, values: [
        { referenceValue: this.docResourceName(collectionPath + "/" + afterDocumentId) },
      ] };
    }
    if (descending.length) {
      structuredQuery.orderBy = descending.map(fieldPath => ({ field: { fieldPath }, direction: "DESCENDING" }));
    }
    if (fieldFilters.length === 1) {
      structuredQuery.where = fieldFilters[0];
    } else if (fieldFilters.length > 1) {
      structuredQuery.where = { compositeFilter: { op: "AND", filters: fieldFilters } };
    }

    const body: Record<string, unknown> = { structuredQuery };
    if (transactionId) body.transaction = transactionId;

    this.usage.queries++;
    const rows = await this.requestJson<Array<{ document?: FirestoreRestDocument }>>(
      `${parentUrl}:runQuery`,
      {
        method: "POST",
        body: JSON.stringify(body),
      }
    );

    if (!Array.isArray(rows) || rows.some(row => !row || "error" in row)) {
      throw new ApiError("unavailable", "Incomplete database query.");
    }
    this.usage.returnedRows += rows.filter(r => r.document).length;
    return rows
      .filter((r): r is { document: FirestoreRestDocument } => Boolean(r.document))
      .map((r) => makeSnapshot(this.relPathFromName(r.document.name), r.document));
  }

  async createDoc(relPath: string, data: DocData): Promise<void> {
    await this.commitWrites([encodeDocumentWrite(this.docResourceName(relPath), data, "create")]);
  }

  async setDoc(relPath: string, data: DocData, options?: { merge?: boolean }): Promise<void> {
    await this.commitWrites([
      encodeDocumentWrite(this.docResourceName(relPath), data, options?.merge ? "merge" : "set"),
    ]);
  }

  async updateDoc(relPath: string, data: DocData): Promise<void> {
    await this.commitWrites([encodeDocumentWrite(this.docResourceName(relPath), data, "update")]);
  }

  async deleteDocs(relPaths: string[]): Promise<void> {
    for (let i = 0; i < relPaths.length; i += 400) {
      const writes = relPaths.slice(i, i + 400).map((p) => ({ delete: this.docResourceName(p) }));
      await this.commitWrites(writes);
    }
  }

  async updateDocs(items: Array<{ path: string; data: DocData }>): Promise<void> {
    for (let i = 0; i < items.length; i += 400) {
      const writes = items
        .slice(i, i + 400)
        .map((item) => encodeDocumentWrite(this.docResourceName(item.path), item.data, "update"));
      await this.commitWrites(writes);
    }
  }

  async commitWrites(writes: FirestoreWrite[], transactionId?: string): Promise<void> {
    if (writes.length === 0 && !transactionId) return;
    const body: Record<string, unknown> = { writes };
    if (transactionId) body.transaction = transactionId;
    const result = await this.requestJson<{ writeResults?: unknown[] }>(`${this.baseUrl}:commit`, {
      method: "POST",
      body: JSON.stringify(body),
    });
    if (writes.length && (!Array.isArray(result.writeResults) || result.writeResults.length !== writes.length)) {
      // The outcome is unknown. Never replay the callback as a contention retry.
      throw new ApiError("unavailable", "Incomplete database commit response.");
    }
    this.usage.committedWrites += writes.length;
  }

  async runTransaction<T>(fn: (tx: FirestoreTx) => Promise<T>, options: { contentionBackoff?: boolean; deferContention?: boolean } = {}): Promise<T> {
    let attempt = 0;
    while (true) {
      attempt++;
      this.usage.transactions++;
      let txId = "";
      const previousAborts=this.usage.aborts;
      let committing=false;
      try {
        let initial: FirestoreDocSnapshot[] = [];
        if (this.initialPaths) {
          initial = await this.batchGet(this.initialPaths(), undefined, id => { txId = id; });
        } else {
          const beginRes = await this.requestJson<{ transaction: string }>(
            `${this.baseUrl}:beginTransaction`,
            { method: "POST", body: JSON.stringify({ options: { readWrite: {} } }) }
          );
          txId = beginRes.transaction;
        }
        if (typeof txId !== "string" || !txId.trim()) {
          throw new ApiError("unavailable", "Database transaction did not start.");
        }
        const tx = new FirestoreTx(this, txId, initial);
        await this.checkSession?.(tx);
        const result = await fn(tx);
        committing=true;
        await this.commitWrites(tx.getPendingWrites(), txId);
        return result;
      } catch (err) {
        // A definitive ABORTED commit has already ended the transaction.
        // Keep the existing cleanup for validation errors and ambiguous failures.
        const ended=this.initialPaths && committing && this.usage.aborts>previousAborts;
        if (!ended && typeof txId === "string" && txId.trim()) await this.requestJson(`${this.baseUrl}:rollback`, {
          method: "POST",
          body: JSON.stringify({ transaction: txId }),
        }).catch(() => undefined);

        const isRetryableAbort =
          err instanceof ApiError &&
          err.status === 409 && !options.deferContention &&
          /ABORTED|transaction/i.test(err.message) &&
          attempt < (options.contentionBackoff ? 5 : 3);
        if (isRetryableAbort) {
          // Both players and the settlement job can hold overlapping reads.
          // Stagger fresh transactions after rollback so one writer can finish.
          if (options.contentionBackoff) {
            const windowMs = 25 * 2 ** (attempt - 1);
            await new Promise(resolve => setTimeout(resolve, windowMs * (1 + Math.random())));
          }
          continue;
        }
        throw err;
      }
    }
  }

  // Deletion drains the first page, then lists again. Queries omit missing
  // parents even when their child records still exist.
  async listBackupParents(userPath: string): Promise<{ paths: string[]; more: boolean }> {
    const collection = userPath + "/backup_snapshots";
    const page = await this.requestJson<{ documents?: FirestoreRestDocument[]; nextPageToken?: string }>(
      this.baseUrl + "/" + collection + "?showMissing=true&pageSize=2",
      { method: "GET" }
    );
    const paths = (page.documents ?? []).map(doc => this.relPathFromName(doc.name));
    if (paths.some(path => path.slice(0, path.lastIndexOf("/")) !== collection)) {
      throw new Error("Unexpected backup parent path");
    }
    return { paths, more: Boolean(page.nextPageToken) };
  }

  async listCollectionIds(docRelPath: string, allowNextPage?: () => boolean): Promise<string[]> {
    const ids = new Set<string>();
    const tokens = new Set<string>();
    let pageToken: string | undefined;
    do {
      const page: { collectionIds?: string[]; nextPageToken?: string } = await this.requestJson(
        `${this.baseUrl}/${docRelPath}:listCollectionIds`,
        { method: "POST", body: JSON.stringify({ pageSize: 100, pageToken }) }
      );
      for (const id of page.collectionIds ?? []) {
        if (!id || id.includes("/")) throw new ApiError("unavailable", "Invalid collection ID.");
        ids.add(id);
      }
      pageToken = page.nextPageToken;
      if (pageToken) {
        if (tokens.has(pageToken)) throw new ApiError("unavailable", "Repeated database cursor.");
        tokens.add(pageToken);
        if (allowNextPage && !allowNextPage()) break;
      }
    } while (pageToken);
    return [...ids];
  }

  async recursiveDelete(docRelPath: string): Promise<void> {
    const subcollections = await this.listCollectionIds(docRelPath);
    for (const sub of subcollections) {
      const colPath = `${docRelPath}/${sub}`;
      while (true) {
        const snap = await this.queryCollection(colPath, [], 400);
        if (snap.length === 0) break;
        for (const child of snap) {
          await this.recursiveDelete(child.path);
        }
      }
    }
    await this.deleteDocs([docRelPath]);
  }
}
