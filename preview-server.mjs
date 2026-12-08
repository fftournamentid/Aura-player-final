import http from "node:http";
import fs from "node:fs";
import path from "node:path";

const PORT = 3000;
const HOST = "0.0.0.0";
const ROOT_DIR = process.cwd();

const APK_CANDIDATES = [
  path.join(ROOT_DIR, "app", "build", "outputs", "apk", "debug", "app-debug.apk"),
  path.join(ROOT_DIR, ".build-outputs", "app-debug.apk"),
];

function getApkInfo() {
  for (const candidate of APK_CANDIDATES) {
    try {
      const stat = fs.statSync(candidate);
      if (stat.isFile() && stat.size > 0) {
        return {
          exists: true,
          filePath: candidate,
          relativePath: path.relative(ROOT_DIR, candidate),
          sizeBytes: stat.size,
          sizeMb: (stat.size / (1024 * 1024)).toFixed(1),
          modifiedIso: stat.mtime.toISOString(),
        };
      }
    } catch {
      // Try next candidate
    }
  }
  return {
    exists: false,
    filePath: null,
    relativePath: "app/build/outputs/apk/debug/app-debug.apk",
    sizeBytes: 0,
    sizeMb: "0.0",
    modifiedIso: null,
  };
}

function escapeHtml(value) {
  return String(value)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function renderHtml(apk) {
  const apkStatusBadge = apk.exists
    ? `<span class="badge badge-ok">APK Ready • ${escapeHtml(apk.sizeMb)} MB</span>`
    : `<span class="badge badge-warn">APK Not Built Yet</span>`;

  const downloadSection = apk.exists
    ? `<a class="btn-primary" href="/download/app-debug.apk" download="Aura-Player-debug.apk">
         Download Aura-Player-debug.apk (${escapeHtml(apk.sizeMb)} MB)
       </a>
       <p class="meta">Artifact: <code>${escapeHtml(apk.relativePath)}</code> • Updated ${escapeHtml(apk.modifiedIso)}</p>`
    : `<p class="meta">Run <code>./gradlew assembleDebug</code> to build the APK artifact.</p>`;

  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Aura Player — Personal Android APK Hub</title>
  <style>
    :root {
      color-scheme: dark;
      --bg: #080b14;
      --surface: #111626;
      --surface-elevated: #171e33;
      --border: rgba(0, 229, 255, 0.22);
      --border-subtle: rgba(148, 163, 184, 0.16);
      --text: #f1f5f9;
      --muted: #94a3b8;
      --cyan: #00e5ff;
      --blue: #3b82f6;
      --violet: #8b5cf6;
      --emerald: #10b981;
      --amber: #f59e0b;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
      background:
        radial-gradient(circle at 12% 10%, rgba(0, 229, 255, 0.13), transparent 40%),
        radial-gradient(circle at 88% 15%, rgba(139, 92, 246, 0.16), transparent 42%),
        var(--bg);
      color: var(--text);
      min-height: 100vh;
      line-height: 1.5;
    }
    .container {
      max-width: 960px;
      margin: 0 auto;
      padding: 28px 20px 56px;
    }
    .hero {
      background: linear-gradient(145deg, rgba(23, 30, 51, 0.94), rgba(14, 19, 34, 0.96));
      border: 1px solid var(--border);
      border-radius: 20px;
      padding: 26px 24px;
      box-shadow: 0 20px 50px rgba(0, 0, 0, 0.45);
    }
    .top-row {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 12px;
    }
    h1 {
      margin: 0;
      font-size: 1.75rem;
      letter-spacing: -0.02em;
      background: linear-gradient(90deg, #e0f7ff, var(--cyan), var(--violet));
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }
    .subtitle {
      margin: 0 0 20px;
      color: var(--muted);
      font-size: 0.95rem;
    }
    .badge {
      display: inline-flex;
      align-items: center;
      padding: 5px 12px;
      border-radius: 999px;
      font-size: 0.8rem;
      font-weight: 600;
    }
    .badge-ok {
      background: rgba(16, 185, 129, 0.16);
      color: #6ee7b7;
      border: 1px solid rgba(16, 185, 129, 0.4);
    }
    .badge-warn {
      background: rgba(245, 158, 11, 0.16);
      color: #fcd34d;
      border: 1px solid rgba(245, 158, 11, 0.4);
    }
    .btn-primary {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      background: linear-gradient(135deg, var(--cyan), var(--blue));
      color: #06101d;
      font-weight: 700;
      text-decoration: none;
      padding: 13px 22px;
      border-radius: 12px;
      font-size: 0.96rem;
      transition: transform 0.15s ease, filter 0.15s ease;
    }
    .btn-primary:hover {
      transform: translateY(-1px);
      filter: brightness(1.06);
    }
    .meta {
      margin: 12px 0 0;
      color: var(--muted);
      font-size: 0.82rem;
      word-break: break-all;
    }
    code {
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
      background: rgba(15, 23, 42, 0.9);
      border: 1px solid var(--border-subtle);
      padding: 2px 6px;
      border-radius: 6px;
      color: #7dd3fc;
      font-size: 0.85em;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(270px, 1fr));
      gap: 14px;
      margin-top: 20px;
    }
    .card {
      background: rgba(17, 22, 38, 0.92);
      border: 1px solid var(--border-subtle);
      border-radius: 16px;
      padding: 18px;
    }
    .card h2 {
      margin: 0 0 8px;
      font-size: 1rem;
      color: var(--cyan);
    }
    .card p, .card li {
      margin: 0;
      color: var(--muted);
      font-size: 0.88rem;
    }
    .card ul {
      margin: 8px 0 0;
      padding-left: 18px;
      display: flex;
      flex-direction: column;
      gap: 6px;
    }
    .pill-row {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      margin-top: 10px;
    }
    .chip {
      font-size: 0.78rem;
      padding: 4px 10px;
      border-radius: 8px;
      background: rgba(59, 130, 246, 0.14);
      border: 1px solid rgba(59, 130, 246, 0.3);
      color: #bfdbfe;
    }
  </style>
</head>
<body>
  <main class="container">
    <section class="hero">
      <div class="top-row">
        <h1>Aura Player — Android App</h1>
        ${apkStatusBadge}
      </div>
      <p class="subtitle">
        Personal local-first Android application (<code>applicationId: com.example</code>).
        Download the compiled debug APK directly to your Android phone below.
      </p>
      ${downloadSection}
      <div class="pill-row">
        <span class="chip">Kotlin + Jetpack Compose</span>
        <span class="chip">Room Local DB</span>
        <span class="chip">Sherpa-ONNX Offline KWS</span>
        <span class="chip">QR Studio Shortcut</span>
        <span class="chip">My Hisaab Ledger</span>
        <span class="chip">Google Drive PKCE Sync</span>
      </div>
    </section>

    <section class="grid">
      <article class="card">
        <h2>Included Modules</h2>
        <ul>
          <li><strong>More Settings Dashboard:</strong> Priority services at top (Drive Backup, P2P Transfer, AI Assistant, Hey Jarvis) + compact setting cards with three-dot overflow menus &amp; confirmations.</li>
          <li><strong>QR Code Studio:</strong> Solid &amp; gradient colors, HEX picker, 4 dot &amp; corner eye styles, custom center logo upload, 11 templates, 9 offline formats (including UPI &amp; WhatsApp), Save/Share &amp; offline scan.</li>
          <li><strong>Themes &amp; UI Polish:</strong> 7 simple light/dark themes + 15 signature dark themes, custom Aura Player app icon &amp; branding, fixed My Hisaab header, slim video title bar &amp; drag-to-dismiss floating bubble.</li>
          <li><strong>Playback &amp; Voice:</strong> Full video &amp; music seek/speed controls, Android MediaSession notification controls, system-respecting haptic feedback &amp; offline Sherpa-ONNX wake-word service.</li>
        </ul>
      </article>

      <article class="card">
        <h2>Google Drive Setup (Personal)</h2>
        <ul>
          <li>Create an <strong>Android OAuth 2.0 Client ID</strong> in Google Cloud Console for package <code>com.example</code>.</li>
          <li>Enable <strong>Google Drive API</strong> and use redirect URI <code>com.example:/oauth2redirect</code>.</li>
          <li>Enter the Client ID inside <strong>More → Google Drive Sync → Setup</strong>.</li>
          <li>Uses minimum <code>drive.appdata</code> scope by default + local pre-restore safety backups.</li>
        </ul>
      </article>

      <article class="card">
        <h2>Optional Gemini Assistant</h2>
        <ul>
          <li>All 17 music, notebook & accounting commands work offline in <strong>Local-Only Mode</strong>.</li>
          <li>Optionally enter your personal Gemini API key inside <strong>More → Aura AI Assistant</strong> (stored encrypted in Android Keystore).</li>
          <li>Every financial transaction requires explicit read-back confirmation before saving.</li>
        </ul>
      </article>
    </section>
  </main>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);

  if (url.pathname === "/health" || url.pathname === "/api/status") {
    const apk = getApkInfo();
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(JSON.stringify({ status: "ok", app: "Aura Player", apk }));
    return;
  }

  if (url.pathname === "/download/app-debug.apk") {
    const apk = getApkInfo();
    if (!apk.exists || !apk.filePath) {
      res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("APK not built yet. Run ./gradlew assembleDebug first.");
      return;
    }
    res.writeHead(200, {
      "Content-Type": "application/vnd.android.package-archive",
      "Content-Disposition": 'attachment; filename="Aura-Player-debug.apk"',
      "Content-Length": String(apk.sizeBytes),
      "Cache-Control": "no-store",
    });
    fs.createReadStream(apk.filePath).pipe(res);
    return;
  }

  const apk = getApkInfo();
  res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
  res.end(renderHtml(apk));
});

server.listen(PORT, HOST, () => {
  console.log(`Aura Player Android Companion server listening on http://${HOST}:${PORT}`);
});
