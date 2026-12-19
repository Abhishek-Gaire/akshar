# Security Policy — Akshar (अक्षर)

**Akshar (अक्षर)** is an input method editor (keyboard) that processes sensitive user input. We treat security and privacy vulnerabilities with the highest priority.

---

## Supported Versions

Akshar is currently in **Phase 0 (pre-release development)**. Security fixes are applied directly to the `main` branch.

| Version / Branch | Supported |
| --- | --- |
| `main` (active development) | Yes |
| Tagged releases (once published) | Latest minor release |

---

## Reporting a Vulnerability

**Please DO NOT report security or privacy vulnerabilities through public GitHub issues, discussions, or pull requests.**

Instead, please report them privately using **GitHub Private Vulnerability Reporting (Security Advisories)**:

- https://github.com/Rajsitaula/akshar/security/advisories/new

*(A dedicated PGP-signed security email contact will be added here once an official project domain and security mailbox are formally established.)*

### What to Include
- Affected version / commit hash and Android (or iOS) version
- Description of the vulnerability and potential security/privacy impact
- Minimal reproduction steps (using **synthetic/dummy text only** — never include real passwords, OTPs, personal messages, or private data)
- Suggested mitigation or patch, if available

### What to Expect
- **Acknowledgment:** Within 72 hours of receipt
- **Triage & Severity Assessment:** Within 7 days
- **Coordinated Disclosure:** We work with reporters to verify a fix, credit researchers (if desired), and publish an advisory once a patched release is available.

---

## Security Scope & High-Priority Issues

We are especially attentive to:

- Any unauthorized network request or unexpected permission (especially `INTERNET` in the Strict Offline Edition)
- Keystroke, composing-buffer, or clipboard leakage into logs, crash reports, cloud backups, or external apps
- Failures to respect password fields, PIN fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, `EXTRA_IS_SENSITIVE`, or Incognito mode
- Path traversal (Zip-Slip), denial-of-service (Zip-Bomb), or unsafe parsing in `.flex` theme/extension or dictionary imports
- Exposed Android components, intents, content providers, or deep links (`ui://akshar/`)
- Vulnerabilities inherited from upstream FlorisBoard (which we also coordinate responsibly with upstream where appropriate)

For a comprehensive security analysis of Akshar's data flows and mitigations, see [docs/THREAT_MODEL.md](docs/THREAT_MODEL.md).
