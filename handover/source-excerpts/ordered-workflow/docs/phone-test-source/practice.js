(() => {
  const database = new Promise((resolve, reject) => {
    const request = indexedDB.open('tradie-takeoff-workspace', 1);
    request.onupgradeneeded = () => request.result.createObjectStore('records');
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });

  async function read(key) {
    const db = await database;
    return new Promise((resolve, reject) => {
      const request = db.transaction('records').objectStore('records').get(key);
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
  }

  async function write(key, value) {
    const db = await database;
    return new Promise((resolve, reject) => {
      const transaction = db.transaction('records', 'readwrite');
      transaction.objectStore('records').put(value, key);
      transaction.oncomplete = resolve;
      transaction.onabort = () => reject(transaction.error);
    });
  }

  // Serialize metadata updates within this tab. PDF bytes live in separate records.
  let writes = Promise.resolve();
  function update(change) {
    const result = writes.then(async () => {
      const workspace = await read('workspace') ?? structuredClone(initial);
      const value = await change(workspace);
      await write('workspace', workspace);
      return value;
    });
    writes = result.catch(() => {});
    return result;
  }

  const stamp = () => new Date().toISOString();
  function projectDefaults() {
    return {
      clientName: '', siteAddress: '', trade: 'plumbing', projectType: 'residential',
      status: 'active', updatedAt: stamp(), description: '', notes: '', scope: '',
      specifications: '', wastePercentage: 0, measurements: [], stages: [],
      takeoffItems: [], assumptions: [], files: [], estimatedMaterialCost: 0,
    };
  }
  const initial = {
    projects: [{
      ...projectDefaults(), id: 'practice', name: 'Sample plumbing project',
      files: [{ id: 'practice-plan', projectId: 'practice', fileName: 'Practice plumbing plan.pdf',
        objectPath: '/objects/practice-plan.pdf', contentType: 'application/pdf',
        category: 'architectural', pageCount: 1, sizeBytes: 1700, uploadDate: stamp(), calibrations: [] }],
    }],
    sheets: {},
  };
  const fetchLive = window.fetch.bind(window);
  const respond = (value, status = 200) => Response.json(value, { status });
  const fail = (error, status = 400) => respond({ error }, status);
  const empty = () => new Response(null, { status: 204 });
  const validTypes = new Set(['application/pdf', 'image/jpeg', 'image/png']);
  const summary = ({id,name,clientName,siteAddress,trade,projectType,status,estimatedMaterialCost,updatedAt}) =>
    ({id,name,clientName,siteAddress,trade,projectType,status,estimatedMaterialCost,updatedAt});

  async function handle(input, options, url) {
    const method = options?.method ?? (input instanceof Request ? input.method : 'GET');
    const path = url.pathname;
    const body = async () => JSON.parse(options?.body ?? (input instanceof Request ? await input.clone().text() : '{}'));
    if (path === '/api/auth/user') return respond({ user: { id:'phone-test-user', firstName:'Test', lastName:'Workspace', email:'test@example.invalid' } });
    if (path === '/api/storage/objects/practice-plan.pdf') return fetchLive('/practice-plan.pdf', options);
    if (path === '/api/storage/uploads/request-url' && method === 'POST') {
      const metadata = await body();
      if (!validTypes.has(metadata.contentType) || !metadata.size || metadata.size > 50 * 1024 * 1024)
        return fail('Choose a PDF, JPEG or PNG up to 50 MB.');
      const id = crypto.randomUUID();
      return respond({ metadata, objectPath: '/objects/' + id, uploadURL: location.origin + '/api/local-upload/' + id });
    }
    const localUpload = /^\/api\/local-upload\/([a-f0-9-]+)$/.exec(path);
    if (localUpload && method === 'PUT') {
      const blob = options?.body instanceof Blob ? options.body : await input.blob();
      if (!blob.size || blob.size > 50 * 1024 * 1024) return fail('This drawing is empty or exceeds 50 MB.');
      const type = new Headers(options?.headers ?? (input instanceof Request ? input.headers : undefined)).get('Content-Type');
      await write('file:' + localUpload[1], blob.type || !type ? blob : blob.slice(0, blob.size, type));
      return empty();
    }
    const storage = /^\/api\/storage\/objects\/([a-f0-9-]+)$/.exec(path);
    if (storage && method === 'GET') {
      const blob = await read('file:' + storage[1]);
      if (!blob) return fail('This drawing is missing from this browser.', 404);
      return new Response(blob, { headers: { 'Content-Type': blob.type || 'application/pdf' } });
    }

    await writes;
    const workspace = await read('workspace') ?? structuredClone(initial);
    if (path === '/api/dashboard') {
      return respond({ totalProjects: workspace.projects.length,
        activeProjects: workspace.projects.filter(p => p.status === 'active').length,
        totalEstimatedCost: 0, recentProjects: workspace.projects.slice(0, 5).map(summary) });
    }
    if (path === '/api/projects') {
      if (method === 'GET') return respond(workspace.projects.map(summary));
      if (method === 'POST') {
        const data = await body();
        if (!data.name?.trim()) return fail('Enter a project name.');
        const project = { ...projectDefaults(), ...data, id: crypto.randomUUID() };
        return respond(await update(store => { store.projects.unshift(project); return project; }), 201);
      }
    }

    const projectPath = /^\/api\/projects\/([^/]+)(?:\/(.*))?$/.exec(path);
    if (projectPath) {
      const [, projectId, action] = projectPath;
      const project = workspace.projects.find(p => p.id === projectId);
      if (!project) return fail('Project not found in this browser.', 404);
      if (!action && method === 'GET') return respond(project);
      if (!action && ['PATCH','PUT'].includes(method)) {
        const data = await body();
        return respond(await update(store => {
          const target = store.projects.find(p => p.id === projectId);
          Object.assign(target, data, { id: projectId, updatedAt: stamp() });
          return target;
        }));
      }
      if (action === 'files' && method === 'POST') {
        const data = await body();
        const id = /^\/objects\/([a-f0-9-]+)$/.exec(data.objectPath)?.[1];
        const blob = id ? await read('file:' + id) : null;
        if (!blob || !validTypes.has(data.contentType) || data.sizeBytes !== blob.size)
          return fail('The drawing was not saved. Choose the file again.');
        let pageCount = null;
        if (data.contentType === 'application/pdf') {
          try {
            const pdf = await window.PDFLib.PDFDocument.load(await blob.arrayBuffer(), { updateMetadata: false });
            pageCount = pdf.getPageCount();
            if (!pageCount) return fail('This PDF has no pages.');
          } catch { return fail('Could not read this PDF. Use an unlocked PDF or a JPEG or PNG plan.'); }
        }
        return respond(await update(store => {
          const target = store.projects.find(p => p.id === projectId);
          const existing = target.files.find(file => file.id === id);
          if (existing) return existing;
          const file = { ...data, id, projectId, pageCount, uploadDate: stamp(), calibrations: [] };
          target.files.push(file);
          target.updatedAt = stamp();
          return file;
        }), 201);
      }
      if (action === 'analysis-runs' && method === 'GET') return respond([]);
    }

    const pagePath = /^\/api\/project-files\/([^/]+)\/pages\/(\d+)\/(.*)$/.exec(path);
    if (pagePath) {
      const [, fileId, page, action] = pagePath;
      const pageNumber = Number(page);
      const project = workspace.projects.find(p => p.files.some(f => f.id === fileId));
      const file = project?.files.find(f => f.id === fileId);
      if (!file || pageNumber < 1 || pageNumber > (file.pageCount ?? 1)) return fail('Drawing page not found.', 404);
      const key = fileId + '/' + page;
      const sheet = workspace.sheets[key] ?? {};
      const scale = file.calibrations.find(c => c.pageNumber === pageNumber);
      const identity = { projectFileId: fileId, pageNumber };
      const editSheet = change => update(store => {
        const target = store.projects.find(p => p.id === project.id).files.find(f => f.id === fileId);
        const record = store.sheets[key] ??= {};
        return change(record, target);
      });

      if (action === 'calibration') {
        if (method === 'GET') return respond(scale ?? null);
        if (method === 'DELETE') {
          await editSheet((record, target) => { target.calibrations = target.calibrations.filter(c => c.pageNumber !== pageNumber); });
          return empty();
        }
        if (method === 'PUT') {
          const value = await body();
          return respond(await editSheet((record, target) => {
            const previous = target.calibrations.find(c => c.pageNumber === pageNumber);
            const calibration = { ...value, ...identity, id: previous?.id ?? crypto.randomUUID(),
              revision: (previous?.revision ?? 0) + 1, createdAt: previous?.createdAt ?? stamp(), updatedAt: stamp() };
            target.calibrations = [...target.calibrations.filter(c => c.pageNumber !== pageNumber), calibration];
            return calibration;
          }));
        }
      }
      if (action === 'calibration/history' && method === 'GET') return respond([]);
      if (action === 'auto-route') {
        if (method === 'GET') return respond(sheet.route ?? { ...identity, id:null, proposal:null, updatedAt:null });
        if (method === 'PUT') {
          const { proposal } = await body();
          return respond(await editSheet(record => record.route = { ...identity,
            id: record.route?.id ?? crypto.randomUUID(), updatedAt: stamp(), proposal }));
        }
      }
      if (action === 'material-calculator') {
        const calibrationKey = scale ? [scale.id,scale.updatedAt,scale.mmPerCoordinateUnit,
          scale.coordinateSpaceWidth,scale.coordinateSpaceHeight,JSON.stringify(scale.scopeBounds ?? null)].join(':') : null;
        const envelope = { ...identity, id:null, revision:0, state:null, ...sheet.calculator, calibrationKey };
        if (method === 'GET') return respond(envelope);
        if (method === 'PUT') {
          const data = await body();
          const saved = await editSheet(record => {
            const revision = record.calculator?.revision ?? 0;
            if (data.revision !== revision) return null;
            return record.calculator = { ...identity, id:record.calculator?.id ?? crypto.randomUUID(),
              revision:revision + 1, calibrationKey, state:data.state };
          });
          return saved ? respond(saved) : fail('Drawing calculator changed. Reload it and try again.', 409);
        }
      }
      if (action === 'traces' && method === 'GET') return respond(sheet.traces ?? []);
      if (action === 'traces' && method === 'POST' && scale) {
        const data = await body();
        const length = data.points.slice(1).reduce((sum, point, index) => {
          const from = data.points[index];
          return sum + Math.hypot((point.x - from.x) * scale.coordinateSpaceWidth, (point.y - from.y) * scale.coordinateSpaceHeight);
        }, 0);
        if (!length) return fail('Mark at least two different points.');
        return respond(await editSheet(record => {
          const trace = { ...data, ...identity, projectId:project.id, calibrationId:scale.id,
            calibrationSnapshot:{ ...scale, calibrationId:scale.id, calibratedAt:scale.updatedAt }, coordinateLength:length,
            lengthMm:length * scale.mmPerCoordinateUnit, measurementId:crypto.randomUUID(),
            createdByUserId:'phone-test-user', createdAt:stamp(), updatedAt:stamp() };
          const list = record.traces ??= [];
          const previous = list.find(item => item.id === trace.id);
          if (previous) return previous;
          list.push(trace);
          return trace;
        }), 201);
      }
      const tracePath = /^traces\/([^/]+)$/.exec(action);
      if (tracePath && method === 'DELETE') {
        await editSheet(record => { record.traces = (record.traces ?? []).filter(trace => trace.id !== tracePath[1]); });
        return empty();
      }
      if (action === 'auto-trace' && method === 'GET') return respond({runs:[]});
    }
    if (/^\/api\/project-files\/[^/]+\/auto-trace$/.test(path) && method === 'GET') return respond({runs:[]});
    if (method === 'GET') return respond([]);
    return fail('This server-only action is unavailable in the phone test. Use the sheet tools and CSV to test your plan.');
  }

  window.fetch = async (input, options) => {
    const url = new URL(input instanceof Request ? input.url : String(input), location.href);
    if (url.origin !== location.origin || !url.pathname.startsWith('/api/')) return fetchLive(input, options);
    try { return await handle(input, options, url); }
    catch (error) {
      return fail(error?.name === 'QuotaExceededError'
        ? 'This device ran out of browser storage. Free up space and try again.'
        : 'Could not read or save the test workspace in this browser.', 500);
    }
  };

  // Old bookmarks from the previous viewer-only test still open the sample.
  if (location.pathname.startsWith('/projects/') && !location.hash) {
    history.replaceState(null, '', '/#' + location.pathname.replace(/\/$/, ''));
  }
  addEventListener('DOMContentLoaded', () => {
    const banner = document.createElement('aside');
    banner.className = 'test-toolbar';
    const home = document.createElement('a');
    home.href = '/#/';
    home.textContent = 'Test workspace';
    const note = document.createElement('span');
    note.textContent = 'Drawings stay on this device';
    banner.append(home, note);
    document.body.prepend(banner);
    const updateBanner = () => {
      const viewer = /^#\/projects\/[^/]+\/files\//.test(location.hash);
      banner.hidden = viewer;
      document.body.classList.toggle('phone-test-workspace', !viewer);
    };
    addEventListener('hashchange', updateBanner);
    updateBanner();
  });
})();
