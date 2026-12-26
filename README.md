# Topped Up

A small Android app that shares each phone's battery, heat, memory, storage and data use through a Firebase Realtime Database, and one page that shows them all. Statuses are encrypted before they leave the phone, with a key made from a 12-character family code.

## Build

1. Create a Firebase project, then a Realtime Database in **locked mode**. No card needed.
2. Create `config.json` with `{"url": "https://<your-database-address>"}`.
3. Run `./build.sh`. The first run adds a random room to `config.json` and creates `batteries.keystore`. Back up both: without the same keystore, updates won't install over the old app.
4. Paste `out/database.rules.json` into the database's **Rules** tab and publish it.

The app contains the database address but not the family code. Someone with only the app can't read any status, but could delete or overwrite them, so don't post it publicly.

## Set up a phone

1. Send `out/batteries.apk` to the phone, open it and allow the install.
2. On the first phone, tap **Start a family**. On the others, enter the code shown under **Add a phone** on the first phone's dashboard.
3. Enter whose phone it is. Tick "Show everyone's phones" only on phones that should see the dashboard, get alerts and add more phones.
4. Tap **Allow** for each item. If Android blocks data usage as a "restricted setting", open the phone's app info page for Topped Up, tap ⋮, then **Allow restricted settings**.
5. Follow **Keep it running** on the same page. It shows the background settings to change for that phone's brand.

## Limits

- Needs Android 8 or newer. Heat level needs Android 10. Android doesn't let apps read CPU usage.
- Phones report every 15 minutes, every 5 while charging, and a few seconds after being plugged in or unplugged.
- **Check now** asks a phone for a fresh status. No reply means it's off, offline, in deep sleep, or the app was stopped.
- Alerts: under 15% charge and not charging, battery at 45°C or severe heat, under 15% memory free, or silent for 45 minutes.
- Alerts are checked when the alerted phone makes its own report, so they can be 15 minutes late or more.
