# Security Policy

## Supported versions

| Version | Supported |
| ------- | --------- |
| 1.4.x   | Yes       |
| < 1.4   | No        |

## Reporting a vulnerability

Please **do not** open a public issue for security problems.

Report privately to: **security@netgozar.top**

Include:
- affected version
- steps to reproduce
- impact
- proof of concept, if available

You will receive a response within 72 hours.

## Scope

In scope:
- Electron main/preload IPC
- update and core-download verification
- license / subscription handling
- PHP API authentication and uploads
- DNS / firewall / kill-switch command execution

Out of scope:
- third-party network blocking or ISP filtering
- social-engineering reports
- issues requiring physical device access

## Secret handling

Never commit:
- `api/config.php`
- database credentials
- `_auth_secret`
- bot tokens
- user serials or license files
- build artifacts containing embedded credentials

If a secret was ever committed, **rotate it immediately**.  
Rewriting Git history alone does not undo exposure.