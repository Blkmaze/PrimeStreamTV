# PrimeStream TV

A native Android / Fire TV Stick IPTV app — the same engine as StreamHub TV
(multi-server failover, bandwidth-adaptive playback, a "don't show me the
stall" live buffer cushion, in-app support chat) wearing a new tile-based
Home screen, a dynamic focus-following hero, and a new Live Guide screen with
category filters and a two-step preview-then-watch selection.

This is a **separate app** from StreamHub TV — different package ID
(`com.wm.primestream` vs `com.wm.streamhub`), different app name and icon —
so it installs side by side on the same Fire Stick instead of overwriting it.

## What's new here vs. StreamHub TV

- **Dynamic hero** on Home: the strip above the three columns updates live to
  whatever server / category / channel currently has D-pad focus.
- **Live Guide** screen (new nav rail icon): category chips, a real channel
  list pulled from whichever server is active on Home, and a two-step
  select — first OK previews the channel, second OK (or the on-screen
  button) commits to full-screen playback. The guide is honest about not
  having real schedule data until a server has an XMLTV/EPG URL set (see
  "Real EPG data" below) — it says so on screen rather than faking times.
- **Amber accent theme**, matching the redesign mockups this was built from.
- **Live buffer cushion**: live HLS channels now deliberately play a few
  seconds behind the true live edge (tunable per buffer profile in
  `AdaptiveEngine`), and a brief stall has a short grace period before any
  spinner appears on screen — so a dip the cushion can absorb never becomes
  visible. A stall that outlasts the grace period still shows the existing
  "Adjusting for your connection…" overlay; nothing is hidden that would
  leave you looking at a frozen picture with no explanation.

Everything else — servers, categories, channels, failover, the quality menu,
support chat — is unchanged from StreamHub TV.

## Real EPG data (not yet wired up)

The Guide screen shows real channels but placeholder "no guide data yet"
program info. `M3UParser` doesn't currently capture the `url-tvg` value from
a playlist's `#EXTM3U` header, and there's no XMLTV parser yet to turn that
URL into actual program listings. That's the natural next step if you want
real "what's on now" data in the Guide.

## Building

Push to `main` (or `master`) and GitHub Actions builds both a debug and a
release APK automatically (see `.github/workflows/build-apk.yml`) and
publishes them to a rolling `latest` release.

No signing keystore is required for a first build — without one, the release
APK falls back to the Android SDK's standard debug key, which is stable
across builds (it's not randomly regenerated per CI run), so updates still
install cleanly in place. For a properly signed release later, add these
repo secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`.

## Installing on Fire TV Stick

1. On the Stick: enable **Settings → My Fire TV → Developer options → Apps
   from Unknown Sources** and **ADB debugging**.
2. Install the **Downloader** app from the Fire TV app store.
3. Once GitHub Actions has produced a `latest` release, use the release
   asset URL (or a shortened version of it) as the address in Downloader.
4. Install, then open **PrimeStream TV** — it now sits next to StreamHub TV,
   not in place of it.
