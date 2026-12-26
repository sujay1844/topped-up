# Topped Up

A small Android app that shares each phone's battery, heat, memory, storage and data use through a Firebase Realtime Database, and one page that shows them all. Statuses are encrypted before they leave the phone, with a key made from a 12-character family code.

https://github.com/user-attachments/assets/01977440-c995-4f45-9114-fd0299a4898b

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

## Why I made this

There are a lot of Android phones in my house. My parents, the older people in the family and the kids all use them, and I wanted to be sure every phone was charged without going round and checking each one.

I wanted to see each phone's battery level, whether it was charging and when it would be full. Temperature, memory, storage and data use were good to have too.

I looked at Home Assistant first, but I wanted something custom and much lighter, with no server to keep running at home. So each phone posts its own status to a free Firebase database, and the dashboard lives on my phone. Everyone else types in a code once and doesn't have to think about it again.

## Set up your family

You need the app file, `topped-up.apk`. See [Build](#build) to make one with your own database.

### Your phone, first

1. Install the app, open it and tap **Start a family**.
2. Enter your name. Leave **Show everyone's phones here and send me alerts** ticked and tap **Save**.
3. Tap **Allow** for each of the three items, then follow **Keep it running** for your brand of phone.
4. Tap **See everyone's phones**. From now on, the app opens on this dashboard.
5. Tap **Add a phone** to see your family code. You'll need it for every other phone.

### Your kid's phone

1. Install the app on their phone. If the phone uses Family Link, you may need to allow installs from unknown sources in the parent app first.
2. Type in the family code from your phone and tap **Join**.
3. Enter their name. Leave the box unticked, so they don't see everyone else's phones, and tap **Save**.
4. Tap **Allow** for each item and follow **Keep it running**. Kids' phones are often locked or in a bag, so don't skip this.
5. Back on your phone, tap **Check now** next to their name. You should see a reply within a few seconds.

### Your parents' and grandparents' phones

The steps are the same as for your kid's phone, and it's easiest to do them yourself. Nobody has to open the app again afterwards. You'll get a notification when their phone needs charging.

### Your partner's phone

Join with the code, but tick **Show everyone's phones here and send me alerts**. They'll get the dashboard and the alerts too, and can show the family code if you lose your phone.

If Android blocks data usage as a "restricted setting" on any phone, open the phone's app info page for Topped Up, tap ⋮, then **Allow restricted settings**.

## Build

1. Create a Firebase project, then a Realtime Database in **locked mode**. No card needed.
2. Create `config.json` with `{"url": "https://<your-database-address>"}`.
3. Run `./build.sh`. The first run adds a random room to `config.json` and creates `batteries.keystore`. Back up both: without the same keystore, updates won't install over the old app.
4. Paste `out/database.rules.json` into the database's **Rules** tab and publish it.

The app contains the database address but not the family code. Someone with only the app can't read any status, but could delete or overwrite them, so don't post it publicly.

## Limits

- Needs Android 8 or newer. Heat level needs Android 10. Android doesn't let apps read CPU usage.
- Phones report every 15 minutes, every 5 while charging, and a few seconds after being plugged in or unplugged.
- **Check now** asks a phone for a fresh status. No reply means it's off, offline, in deep sleep, or the app was stopped.
- Alerts: under 15% charge and not charging, battery at 45°C or severe heat, under 15% memory free, or silent for 45 minutes.
- Alerts are checked when the alerted phone makes its own report, so they can be 15 minutes late or more.
