# One Number: minimal money app spec

For Rev · Android · Version 1

## The one idea

The app answers one question: **“How much have I spent?”**

You only ever do one job: **log what you spend.** The app adds it up.

## Calm design rules

- One main number per screen.
- Logging a spend takes under 5 seconds.
- Only 4 categories (Food, Travel, Shopping, Other) and 3 payment types (UPI, Card, Cash).
- No charts, bank linking, login or ads.
- No red warnings or guilt messages.
- Big buttons, lots of empty space, light and dark mode.

## Screens

### 1. Home

```
┌──────────────────────────┐
│                      ⚙   │
│                          │
│     Spent this month     │
│         ₹ 7,120          │
│                          │
│        Today ₹ 120       │
│                          │
│     [  + I spent  ]      │
│                          │
│         History          │
└──────────────────────────┘
```

### 2. Add a spend

Type the amount, check the payment type, then tap a category. **UPI** is already selected, so change it only for card or cash. The category tap saves and goes Home, with an **Undo** button for 5 seconds.

```
┌──────────────────────────┐
│  ←          ₹ 120        │
│                          │
│     1      2      3      │
│     4      5      6      │
│     7      8      9      │
│            0      ⌫      │
│                          │
│ Paid by                  │
│ [●UPI]  [Card]  [Cash]   │
│                          │
│  [ Food ]    [ Travel ]  │
│  [Shopping]  [ Other  ]  │
└──────────────────────────┘
```

### 3. History

A plain list, newest first. Tap an entry to edit or delete it.

```
┌──────────────────────────┐
│  ←  History              │
│                          │
│  Today                   │
│  Food · UPI       ₹ 120  │
│                          │
│  Yesterday               │
│  Travel · Cash     ₹ 90  │
│  Other · Card     ₹ 200  │
└──────────────────────────┘
```

### 4. Settings

- Daily reminder at 9 PM, on or off: “Spent anything today?”
- Export to CSV

## The totals

**This month** = all spends since the 1st. **Today** = all spends since midnight.

- No budget or limit to set up. The app opens straight to Home.
- The month total starts again at ₹0 on the 1st. Older spends stay in History.
- All payment types count the same. A card spend counts on the day you buy, so don’t log the card bill payment again.

## Build details

- **Language and UI:** Kotlin, Jetpack Compose, Material 3
- **Storage:** Room (SQLite) for spends, DataStore for settings
- **Spend record:** id, amount in paise (whole number), category, payment type (UPI, Card or Cash), date and time
- **Reminder:** WorkManager with a local notification (timing may be approximate)
- **Privacy:** everything stays on the phone, with no internet permission
- **Release:** signed universal APK, Android 8.0 or newer, git commit for every change

## Build order

Finish and test one step before starting the next.

1. Home showing the two totals
2. Add a spend, with Undo
3. History with edit and delete
4. Settings, reminder and CSV export

## Done when

- [ ] A spend can be logged in under 5 seconds
- [ ] Adding, editing or deleting a spend updates both totals
- [ ] Data is still there after restarting the phone
- [ ] The app works in airplane mode

## Not in version 1

SMS reading, bank sync, charts, budgets or spending limits, cloud backup and AI. Use the app for two weeks before adding anything.
