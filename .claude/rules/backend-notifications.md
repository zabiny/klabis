---
paths:
  - "backend/src/main/java/com/klabis/notifications/**"
---

# Web Push (VAPID)

Web push is active only when both `KLABIS_VAPID_PUBLIC_KEY` and `KLABIS_VAPID_PRIVATE_KEY` are set; `KLABIS_VAPID_SUBJECT` (default `mailto:admin@example.org`) should be a real contact `mailto:`/`https:` URL.

- Generate a key pair once: `npx web-push generate-vapid-keys --json` (public key = base64url uncompressed P-256 point, private key = base64url 32 bytes). Store both as secrets.
- `runLocalEnvironment.sh` sets a fixed dev pair; never reuse it in a deployed environment.
- **Rotation invalidates every existing push subscription** (they are bound to the public key) — users must re-enable notifications on each device. Rotate only when the private key leaked.
