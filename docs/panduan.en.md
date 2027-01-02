---
nama: AutoSync
ringkas: Automatically sync and mirror device folders one-way to Google Drive.
urutan: 1
---

## Install and Connect Google Drive

1. Download the installer from this page and open it to install.
2. Open **AutoSync** and tap **Connect Google Drive**.
3. Pick your Google account from the Android system dialog.
4. Approve access limited to files created or managed by the app.
5. Once connected, your active account email appears at the top of the home screen.

!!! info "Single Active Account"
    AutoSync displays one active Google account at a time. Access tokens are stored encrypted locally on your device.

## All Files Access Permission

On **Android 11 or newer**, AutoSync needs **All files access** to read subfolders inside `/storage/emulated/0/documents`.

1. When the permission banner appears, tap **Open All files access**.
2. Toggle access on for **AutoSync**, then return to the app.
3. Subfolders inside `documents` load automatically.

!!! warning "If Permission Is Revoked"
    If this permission is turned off while a schedule is active, AutoSync stops safely without changing or removing anything on Google Drive.

## How One-Way Mirroring Works

AutoSync runs as a **one-way mirror** from your **device to Google Drive** (not two-way).

| Item | Location | Notes |
| --- | --- | --- |
| Local source | `/storage/emulated/0/documents/<folder>` | Subfolders only are listed |
| Drive target | Google Drive → `documents/<folder>` | Created automatically on first sync |
| Direction | Device → Google Drive | Does not pull files back from Drive |
| Hidden entries | Leading dot (`.`) | Skipped automatically and counted in summary |

!!! note "No Loose Root Files"
    Files placed directly inside `documents/` outside a subfolder are not shown. Group files into subfolders to mirror them.

## Manual Sync and Weekly Schedule

Each subfolder row on the home screen provides two controls:

| Control | Function |
| --- | --- |
| **Sync now** | Starts immediate mirroring with live percentage (`%`) progress and summary counts |
| **Weekly schedule (calendar icon)** | Enables automatic background mirroring every **7 days** |

- Turning on the **weekly schedule** immediately queues one initial run when internet is available.
- If connectivity drops temporarily, background work retries automatically up to 3 times.
- Running a manual sync never disables an active weekly schedule.

## Changes, Conflicts, and Trash Rules

| Situation | AutoSync Action |
| --- | --- |
| Local and Drive files are identical | Skipped automatically to save data |
| New or modified local file | Previous Drive copy (if any) moves to **Trash**, then the local file uploads |
| File deleted inside a local folder | Matching Drive file moves to **Google Drive Trash** |
| Entire local subfolder deleted | Matching Drive folder moves to **Trash**; schedule stays ready if recreated |
| Parent `documents/` missing or access revoked | Sync stops and schedule disables without touching Google Drive |

!!! tip "Safe From Accidental Deletion"
    AutoSync sends removed items to **Google Drive Trash** instead of deleting permanently, so you can still restore them from Drive.

## Disconnect Account and Privacy

- Tap **Disconnect** beside your email and confirm in the dialog.
- Disconnecting only removes the local account entry and encrypted token; local folders and Google Drive files **remain intact**.
- AutoSync does not post background notifications; feedback appears inside the app via brief snackbar messages.

## Permissions, Theme, and Language

| Permission / Setting | Purpose | Status |
| --- | --- | --- |
| Internet & Network state | Connects to Google Drive and checks availability | Automatic |
| All files access | Reads subfolders inside `/storage/emulated/0/documents` | Automatic |
| Light / dark theme | Follows your system theme | Automatic |
| Language | Follows **Indonesian** or **English** automatically | Automatic |

## Troubleshooting

- **No internet connection message:** turn on Wi-Fi or mobile data and retry.
- **Empty folder list:** create at least one subfolder (without a leading dot) inside `/storage/emulated/0/documents`.
- **Google authorization failed or cancelled:** tap **Connect Google Drive** again and finish selecting your account.
- **Expired session:** disconnect and reconnect your account to refresh access.
- **Duplicate or invalid filenames:** check for duplicate names in the same folder or unsupported control characters.
