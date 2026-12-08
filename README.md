# AI RPG (Android, Jetpack Compose)

Worlds: The Drowned Crown (dark fantasy), Reborn in Elaris (isekai), plus your own.

## Build
- Android Studio: open this folder (JDK 17), Build > Build APK(s) > `app/build/outputs/apk/debug/app-debug.apk`.
- No PC: push to GitHub, run the "Build APK" workflow, download the artifact.

## Backend
1. `cd proxy`, set `CHAT_MODEL` / `IMAGE_MODEL` in `wrangler.toml`.
2. `wrangler secret put VENICE_API_KEY` and `wrangler secret put APP_TOKEN`.
3. `wrangler deploy`.
4. In the app: Settings > Proxy URL and App token (same string as APP_TOKEN).

## Streaming
Narration streams live when the proxy has the `/turn-stream` route (redeploy `proxy/worker.js`). If the route is missing or the stream fails, the app silently falls back to a normal request. Toggle in Settings.

## Create your own world
New Game > "+ Create your own world". Type a one-line idea and tap Generate to have the AI draft title, lore, characters, stats and art style, or fill the form by hand. Custom worlds can be edited or deleted from the world list (not while a save uses them). Each character shows the portrait filename to use.

## Portraits
Drop PNGs in `app/src/main/res/drawable/` named `portrait_<id>_<emotion>.png` (lowercase), e.g. `portrait_mira_angry.png`.
Emotions: neutral happy angry sad afraid surprised smug. Missing images fall back to neutral, then a letter badge.

## Saves
JSON files in the app's private storage, autosaved every turn. Scene art is cached per save.
