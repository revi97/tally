# Tally — Feature Roadmap & Status

Tracking unique, offline-first features to differentiate **Tally** (`com.rev.onenumber`) while keeping the app minimal, distraction-free, ADHD-friendly, and 100% FOSS.

---

## Status Summary

| # | Feature | Permissions Added | Status | Notes |
| --- | --- | --- | --- | --- |
| 1 | **Offline UPI / Bank Notification Auto-Capture** | `BIND_NOTIFICATION_LISTENER_SERVICE` (opt-in) | **Released (`v1.1.0`)** | Local-only parser + Room `captured_drafts` + 1-tap Confirm/Edit/Dismiss (61/61 tests pass, 0 lint errors) |
| 2 | **ADHD "24-Hour Cooldown / Saved-Instead" Drawer** | None | **Planned** | Log impulse buys on hold without touching monthly total; confirm after 24h or mark skipped |
| 3 | **Smart Pace Guardrail & Month-End Forecast** | None | **Released (`v1.3.0`)** | Optional monthly cap, daily pace line, month-end forecast, zero-spend streak + widget guardrail (67/67 tests pass) |
| 4 | **Local Encrypted Auto-Backup + 1-Tap Presets** | None (SAF folder picker) | **Planned** | Scheduled AES-GCM `.tally` backup + single-line smart parser & pinned quick-spend chips |

---

## Feature Details

### 1. Offline UPI / Bank Notification Auto-Capture (Opt-In)
- **Goal:** Read incoming UPI, bank SMS, and card payment notifications completely offline on-device and stage clean pending entries for 1-tap review (`Confirm`, `Edit`, or `Dismiss`).
- **Scope:**
  - Opt-in toggle + Android Notification Access status/shortcut inside Settings.
  - Pure Kotlin offline parser for INR/USD/EUR/GBP/etc. debit and credit alerts, payment method detection (`UPI`, `Debit card`, `Credit card`, `Cash`), merchant/payee extraction, OTP/promo/payment-request filtering, and deduplication.
  - Room persistence (`captured_drafts` table, DB v6 migration) so captured alerts survive app restarts until reviewed.
  - Quiet pending-draft review bar + sheet on Home screen, plus optional prefill into `AddSpendScreen` when user wants to tweak details before saving.
- **Privacy Note (for F-Droid):** Works 100% offline; zero notification text is logged externally or sent over the network.

### 2. ADHD "24-Hour Cooldown / Saved-Instead" Drawer
- **Goal:** Help users pause on impulse purchases without guilt or spreadsheet overhead.
- **Scope:**
  - Lightweight "Hold / Thinking of buying" mode inside Add Spend (saved separately from `spends` so monthly spend isn't affected).
  - After 24h, quick actions to **Confirm as Spend** or **Skip & Count Saved** (rolling up a calm `"Saved by pausing"` stat).

### 3. Smart Pace Guardrail & Month-End Forecast
- **Goal:** Preserve the "one clear number" home screen while answering *"am I spending faster than usual this month?"*
- **Scope:**
  - Optional single monthly cap setting (no per-category budgets).
  - Subtle single-line pace summary on Home & Widget (daily burn pace, month-end projection, % under/over cap) + zero-spend day streak indicator.

### 4. Local Scheduled Encrypted Backups + 1-Tap Quick-Spend Presets
- **Goal:** Zero-friction daily entry and effortless local-only backup portability.
- **Scope:**
  - 2–3 user-pinned quick-spend preset chips + offline single-line smart parser (`"450 coffee upi"`) inside Add Spend.
  - Opt-in encrypted local auto-backup (AES-GCM passphrase) to a user-selected SAF directory.
