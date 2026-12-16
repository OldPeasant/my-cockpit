# Launcher integration

The owner's custom launcher (a separate app) shows the dashboard's Today, Inbox, Upcoming events, Waiting For
overdue and [High prio](#high-prio) sections. This page is the contract between that launcher and the cockpit apps.

## Android: open a screen of the cockpit app

`MainActivity` is exported with this intent filter:

| | |
|---|---|
| Action | `ch.sonensei.cockpit.action.OPEN_SCREEN` |
| Category | `android.intent.category.DEFAULT` |
| Extra | `screen` (String), exactly one of the values below |
| Package | `ch.sonensei.cockpit` |

| `screen` | Opens (same target as the Android dashboard card) |
|---|---|
| `today` | Today |
| `inbox` | Inbox |
| `upcoming` | Calendar |
| `waitingOverdue` | Waiting |
| `mail` | Mail (the Inbox card's target when the GTD Inbox is empty but mail is unread) |
| `highPrio` | Next Actions, where high-prio tasks are listed first (**planned**, task `and-high-prio-dash-review`) |

Which screen to open for the Inbox section: the launcher decides itself from the counts it already has from the
[dashboard summary](#server-dashboard-summary-for-third-party-clients), like the Android dashboard's Inbox card.
The cockpit app loads no counts for the request, and `inbox` always opens the GTD Inbox.

```kotlin
val screen =
    if (inbox.tasks.available && inbox.unreadMail.available &&
        inbox.tasks.count == 0 && inbox.unreadMail.count > 0
    ) "mail" else "inbox"
```

That is: `inbox.tasks.count == 0 && inbox.unreadMail.count > 0` -> `mail`, otherwise `inbox`; when a part is
`available: false` (its count is 0 then, not the real number), use `inbox`.

Rules:

- Only these five values are accepted (case-sensitive). A missing or unknown value, any other extra, or a data URI
  makes the request invalid: the app then opens normally on its start screen (Dashboard), as from the home screen.
  The request never opens an item, and no other screen can be asked for.
- Nothing is returned to the caller (start it with `startActivity`, not for a result).
- If the user is not logged in, the login screen shows first and the screen opens after the login.
- If the app is already running it switches to the screen. The screen opens on top of the start screen, so Back
  returns to the Dashboard.
- A relaunch from Recents or a recreated activity (rotation, theme change) does not open the screen again.

Example (Kotlin, in the launcher):

```kotlin
fun openCockpitScreen(context: Context, screen: String) {
    val intent =
        Intent("ch.sonensei.cockpit.action.OPEN_SCREEN")
            .setPackage("ch.sonensei.cockpit")
            .putExtra("screen", screen) // "today" | "inbox" | "upcoming" | "waitingOverdue" | "mail"
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Cockpit app not installed.
    }
}
```

`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP` open the cockpit in its own task and
reuse the running activity (it gets the request through `onNewIntent`) instead of stacking a second one. On Android 11+
the launcher needs a `<queries>` entry for `ch.sonensei.cockpit` (or the intent action) to resolve the intent first;
`startActivity` itself works without it.

`MainActivity` is `singleTask`: there is only ever one instance, whether the app was started from its icon, by an
open-screen request or by a reminder notification, and a request while the app runs reaches the visible instance. The
screen is only opened by an activity that is visible (at least started); a request never lands in a hidden one.

Adb, to try it, with the launcher's flags (`0x34000000` = NEW_TASK | CLEAR_TOP | SINGLE_TOP):
`adb shell am start -f 0x34000000 -a ch.sonensei.cockpit.action.OPEN_SCREEN -p ch.sonensei.cockpit --es screen inbox`.
Without these flags, a running app may only be brought to the front without switching the screen. Check the
instances with `adb shell dumpsys activity activities | grep MainActivity`.

Implementation: `android/app/src/main/java/ch/sonensei/cockpit/launcher/ScreenOpenRequests.kt`.

## Server: dashboard summary for third-party clients

A custom Android launcher, a widget or any other client of your own can show the four dashboard
sections (SPEC.md §8.7: Today, Inbox, Upcoming events, Waiting For overdue) with **one read-only
call**: `GET /api/v1/dashboard/summary`. The full contract is in `api/openapi.yaml` (operation
`getDashboardSummary`, tag `Dashboard`).

### Get a device token

A client outside the browser authenticates with a device token (bearer token), like the Android app.

```sh
curl -s https://cockpit.example.org/api/v1/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"username":"owner","password":"…","totp":"123456","deviceName":"My launcher"}'
```

- Send exactly one of `totp` (the current code from the authenticator app) and `recoveryCode`.
- The answer has `accessToken` (valid 15 minutes), `refreshToken` (valid until it is used once or
  90 days without a refresh), their expiry times and the `deviceId`. No CSRF token is needed.
- Wrong credentials give 401, too many attempts 429 with `Retry-After`.
- Store the refresh token like a password (e.g. Android Keystore-backed encrypted storage).

When the access token has expired (401), rotate both tokens:

```sh
curl -s https://cockpit.example.org/api/v1/auth/token/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"…"}'
```

The old refresh token is invalid afterwards: always keep the newest pair. Sending a refresh token
again after it was rotated **revokes the whole device** (both tokens stop working). So refresh once
per expiry, one refresh at a time (serialize refreshes if a launcher and its widget share one
device), and store the new pair before using it. A 401 from the refresh means the device was
revoked or the token expired; log in again with step 1.

**Revoking:** the device appears under its `deviceName` in **Settings > Security** (heading
"Devices") of the web app. Revoking it there makes both its access token and its refresh token
invalid at once.

### Call the summary

```sh
curl -s 'https://cockpit.example.org/api/v1/dashboard/summary?limit=3&sections=today,inbox' \
  -H "Authorization: Bearer $ACCESS_TOKEN"
```

Query parameters (both optional):

| Parameter  | Default | Meaning |
|------------|---------|---------|
| `limit`    | 5       | Items per list (0-50; the totals always count everything). Out of range: 400. |
| `sections` | all     | Comma-separated: `today`, `inbox`, `upcoming`, `waitingOverdue`, `highPrio`. An unknown name: 400 Problem Details. Sections not asked for are `null`. |

Without a valid token (or web session) the answer is 401.

#### What the sections contain

"Today" and "now" are reckoned in the owner's time zone setting (`timeZone`, `date` in the answer),
not in the device's time zone. Contents are the same as on the web dashboard:

- `today.tasks`: open tasks due before today (`overdue: true`, listed first) and due today.
- `today.events`: today's event occurrences, all-day ones included, cancelled ones left out.
- `today.habits`: habits due today: `due`, `done` and the first of them with `doneToday`.
- `inbox.tasks`: number of open GTD Inbox tasks; `inbox.unreadMail`: unread cached messages in the
  Inbox folders of all mail accounts (0 when no account is set up).
- `upcoming`: event occurrences from now to midnight seven days ahead, cancelled ones left out.
- `waitingOverdue`: Waiting For tasks whose due date is before today.
- `highPrio`: all open high-prio tasks of any list, oldest flag first (see [High prio](#high-prio)).

Items carry ids, titles and dates only: no notes, no event descriptions, no mail contents. Timed
events have `start`/`end` (instants, UTC); all-day events have `allDay: true` and
`startDate`/`endDate` (end exclusive).

**Partial failure:** every part is read on its own. If a source fails (for example a mail account
cannot be read), that part has `available: false`, a count/total of 0 and no items, and the rest of
the answer is returned normally with 200. Show such a part as "unavailable", not as "0".

#### Example response

```json
{
  "generatedAt": "2026-03-04T08:00:00Z",
  "timeZone": "Europe/Zurich",
  "date": "2026-03-04",
  "today": {
    "tasks": {
      "total": 2,
      "available": true,
      "items": [
        { "id": "01950a3e-6c1a-7d2b-9f00-000000000001", "title": "Send tax documents", "list": "NEXT",
          "dueDate": "2026-03-02", "overdue": true, "projectId": null, "highPrioSince": null },
        { "id": "01950a3e-6c1a-7d2b-9f00-000000000002", "title": "Call the plumber", "list": "NEXT",
          "dueDate": "2026-03-04", "overdue": false, "projectId": null, "highPrioSince": null }
      ]
    },
    "events": {
      "total": 1,
      "available": true,
      "items": [
        { "eventId": "01950a3e-6c1a-7d2b-9f00-000000000010", "seriesId": null,
          "calendarId": "01950a3e-6c1a-7d2b-9f00-000000000020", "title": "Team meeting", "location": "Room 2",
          "allDay": false, "start": "2026-03-04T09:00:00Z", "end": "2026-03-04T10:00:00Z",
          "startDate": null, "endDate": null }
      ]
    },
    "habits": {
      "due": 2,
      "done": 1,
      "available": true,
      "items": [
        { "id": "01950a3e-6c1a-7d2b-9f00-000000000030", "name": "Stretch", "doneToday": true },
        { "id": "01950a3e-6c1a-7d2b-9f00-000000000031", "name": "Read", "doneToday": false }
      ]
    }
  },
  "inbox": {
    "tasks": { "count": 4, "available": true },
    "unreadMail": { "count": 0, "available": false }
  },
  "upcoming": null,
  "waitingOverdue": null,
  "highPrio": null
}
```

Here `sections=today,inbox` was asked for, and the mail part was unavailable.

### Polling

The summary is computed on every call. A launcher should refresh it when it comes to the foreground
and at most every few minutes otherwise; for live updates the web app uses the change events stream
(`/api/v1/events`), which a launcher normally does not need.

## High prio

SPEC.md §5.2 "High prio", §8.7. The server part is done (task `dash-review-high-prio-server`); the Android
open-screen target `highPrio` is still planned (task `and-high-prio-dash-review`). A server from before this section
answers `sections=highPrio` with 400 and its items have no `highPrioSince`: a launcher that should work with both can
ask without `sections` (all sections) and treat a missing `highPrio` key as "not available".

A task is "high prio" when the owner flagged it as above everything else. The flag is rare (normally 0-3 tasks).

**Section `highPrio`** in `GET /api/v1/dashboard/summary` (same shape as `waitingOverdue`, a task part):

- `highPrio.items`: all open (not completed, not deleted) high-prio tasks of any list, **oldest flag first**;
  `limit` applies, `total` counts all of them, `available: false` on a failure as for the other parts.
- Each item is the usual dashboard task item plus `highPrioSince` (instant, UTC): when it was flagged. Show its age
  ("High prio · 12 days") from that and the answer's `date`/`timeZone`.
- `highPrioSince` is also present on the task items of every other section (`today.tasks`, `waitingOverdue`):
  `null` for a task without the flag. So the launcher can mark high-prio tasks in its Today list too.

```json
"highPrio": {
  "total": 1,
  "available": true,
  "items": [
    { "id": "01950a3e-6c1a-7d2b-9f00-000000000003", "title": "Sign the lease", "list": "NEXT",
      "dueDate": null, "overdue": false, "projectId": null, "highPrioSince": "2026-03-01T07:30:00Z" }
  ]
}
```

**Display rule** (same as the cockpit apps): an icon plus the text "High prio" / "Hohe Priorität", not color only.

**Open from the launcher:** `OPEN_SCREEN` with `screen=highPrio` opens Next Actions. As for the other sections, a
request never opens a single task.
