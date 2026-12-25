# Family batteries

A small Android app that shares each phone's battery, heat, memory, storage and data use through a Firebase Realtime Database, and one page that shows them all. Statuses are encrypted with a family key before they leave the phone.

## Build

1. Create a Firebase project, then a Realtime Database in **locked mode**. No card needed.
2. Create `config.json` with `{"url": "https://<your-database-address>"}`.
3. Run `./build.sh`. The first run adds a family key to `config.json` and creates `batteries.keystore`. Back up both: without the same keystore, updates won't install over the old app.
4. Paste `out/database.rules.json` into the database's **Rules** tab and publish it.

The app and `out/dashboard.html` both contain the family key, so share them only with family.

## Set up a phone

1. Send `out/batteries.apk` to the phone, open it and allow the install.
2. Enter whose phone it is. Tick "Show everyone's phones" only on phones that should see the dashboard and get alerts.
3. Tap **Allow** for each item. If Android blocks data usage as a "restricted setting", open the phone's app info page for Family batteries, tap ⋮, then **Allow restricted settings**.
4. On Xiaomi, Oppo, Vivo, Realme and Samsung phones, also set the app's battery use to unrestricted and turn on auto-start if the phone has it.

## Limits

- Needs Android 8 or newer. Heat level needs Android 10. Android doesn't let apps read CPU usage.
- Phones report every 15 minutes, every 5 while charging, and a few seconds after being plugged in or unplugged.
- Alerts are checked when the alerted phone makes its own report, so they can be 15 minutes late or more.
