# AI RPG (Android, Jetpack Compose)

Worlds: The Drowned Crown (dark fantasy), Reborn in Elaris (isekai), plus your own.

## Build
- Android Studio: open this folder (JDK 17), Build > Build APK(s) > `app/build/outputs/apk/debug/app-debug.apk`.
- No PC: push to GitHub, run the "Build APK" workflow, download the artifact.

## Backend (OpenAI by default)
1. `cd proxy`. In `wrangler.toml`, check `CHAT_MODEL` and `IMAGE_MODEL` against OpenAI's current model list (IDs change). `PROVIDER = "venice"` switches back to Venice.
2. `wrangler secret put OPENAI_API_KEY` and `wrangler secret put APP_TOKEN` (any long random string).
3. `wrangler deploy`.
4. In the app: Settings > Proxy URL and App token (same string as APP_TOKEN).

Your OpenAI key lives only in the Cloudflare Worker, never in the APK. OpenAI's usage policies apply to both story and images; a refused image is simply skipped.

## Images and cost
Every image is billed by OpenAI. Settings has switches for scene art, character portraits and per-emotion portraits (off by default, since it can mean up to 7 images per character). `IMAGE_QUALITY` in `wrangler.toml` trades cost for detail.

## Streaming
Narration streams live when the proxy has the `/turn-stream` route (redeploy `proxy/worker.js`). If the route is missing or the stream fails, the app silently falls back to a normal request. Toggle in Settings.

## Create your own world
New Game > "+ Create your own world". Type a one-line idea and tap Generate to have the AI draft title, lore, characters, stats and art style, or fill the form by hand. Custom worlds can be edited or deleted from the world list (not while a save uses them). Each character shows the portrait filename to use.

## Portraits
Characters get an AI-drawn portrait the first time they speak. The game master describes each new character's look once and the app reuses it, so they stay consistent; it is drawn with the world's image style plus the Art direction in Settings. Tap a character on the Status screen to redraw them.

Hand-made portraits still work as a fallback: drop PNGs in `app/src/main/res/drawable/` named `portrait_<id>_<emotion>.png` (lowercase), e.g. `portrait_mira_angry.png`.
Emotions: neutral happy angry sad afraid surprised smug. Missing images fall back to neutral, then a letter badge.

## Progression
Level, XP (level x 100 per level), MP, gold, skills (including your isekai quirk or cheat ability) and faction standing are tracked on the Status screen. Level-ups restore HP and MP and show as System messages.

## Saves
JSON files in the app's private storage, autosaved every turn. Scene art is cached per save.
