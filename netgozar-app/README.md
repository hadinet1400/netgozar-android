# NetGozar

Secure anti-sanction client, DNS manager and gaming optimizer for Windows.

Built with Electron and the Xray core. The app reads its configuration, plans,
payment details, support channel and updates from the NetGozar website, so the
desktop app, the website and the Bale bot always show the same information.

## Features

- Xray-based tunnel client with automatic, hash-verified core download
- Smart routing for Iranian and sanctioned services
- System DNS manager with multi-method latency testing
- Gaming mode with regional latency probes
- Subscription and serial management tied to the website
- Usage reporting to the server so quotas match the panel
- In-app diagnostics with one-click fixes
- Persistent logs with rotation and export
- Persian and English interface with automatic RTL/LTR layout
- Responsive layout from 460 px to ultrawide

## Requirements

- Windows 10 / 11 x64
- Node.js 20+
- Administrator privileges for DNS, firewall and kill-switch

## Development

```bash
npm ci
npm start
```

## Checks

```bash
npm run preflight     # required files, syntax, secrets
node tools/csp.js     # refresh Content-Security-Policy hashes
```

## Build

Building the Windows installer is heavy; run it on your own machine:

```bash
npm run build         # NSIS installer + portable
```

## Configuration

The app talks to one API base, defined in `core/settings.js`:

```
https://netgozar.top/netgozar-api
```

Every module (`license`, `serial`, `telemetry`, `corefetch`, `extras`,
`notices`, `update`) uses this single source. To point the app at a staging
server, set `apiBase` in the user config.

Support chat, plans, payment details and the update manifest all come from
`routes/app-config.php` on the website.

## Releasing an update

1. Build the installer.
2. Upload it to your server over HTTPS.
3. In the admin panel → Settings → Version, fill in version, download URL and
   the SHA-256 of the file. The app refuses any update without a valid hash.

## Security

See [SECURITY.md](SECURITY.md).

## License

MIT
