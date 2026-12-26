# Topped Up

A small Android app that shares each phone's battery, heat, memory, storage and data use through a Firebase Realtime Database, and one page that shows them all. Statuses are encrypted before they leave the phone, with a key made from a 12-character family code.

<!-- Demo video: edit this file on github.com and drop topped-up-demo.mp4 on the line below -->

<table>
<tr>
<td><img src="docs/dashboard.png" width="200" alt="Dashboard with four phones. Grandma's, at 12%, is first and needs charging."></td>
<td><img src="docs/add-a-phone.png" width="200" alt="The family code shown under Add a phone."></td>
<td><img src="docs/check-now.png" width="200" alt="Check now, with the reply from Leo's phone."></td>
<td><img src="docs/keep-it-running.png" width="200" alt="Steps for keeping the app running on a Samsung phone."></td>
</tr>
<tr>
<td>Who needs charging</td>
<td>Add a phone with a code</td>
<td>Check a phone is working</td>
<td>Setup steps for each brand</td>
</tr>
</table>

## Build

1. Create a Firebase project, then a Realtime Database in **locked mode**. No card needed.
2. Create `config.json` with `{"url": "https://<your-database-address>"}`.
3. Run `./build.sh`. The first run adds a random room to `config.json` and creates `batteries.keystore`. Back up both: without the same keystore, updates won't install over the old app.
4. Paste `out/database.rules.json` into the database's **Rules** tab and publish it.

The app contains the database address but not the family code. Someone with only the app can't read any status, but could delete or overwrite them, so don't post it publicly.

### On GitHub

Every push is built. Without secrets the build is only a check: it uses a placeholder database and a throwaway key. To get an app you can install, keep the repository private and add two secrets:

```bash
gh secret set CONFIG_JSON < config.json
base64 -i batteries.keystore | gh secret set KEYSTORE_BASE64
```

Pushing a tag such as `v1.4` then also publishes the app as a release. Raise `versionCode` and `versionName` in `AndroidManifest.xml` first. Delete those releases and builds before making the repository public, because the app contains the database address.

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
