# CandyTune rebuild status

## Why this branch exists
The previous CandyTune Compose build failed in the user's phone: player expansion, actual playback, artwork and metadata were reported broken. Do not treat the earlier CI run as a successful phone test. This is a clean experimental fork of ViTune 1.2.7, GPL-3.0, with a distinct CandyTune applicationId; it preserves attribution and source license.

## Current base features from upstream (not yet device-tested as CandyTune)
ViTune source includes an Android media playback service, Media3 player/queue, library and online search screens by songs/albums/artists/videos/playlists, thumbnails, preferences and local metadata. These exist upstream. This branch has not yet proven a CandyTune APK builds or plays.

## CandyTune integration work still required
- Add explicit source-adapter interface and implementations for only SoundCloud, YouTube, YouTube Music, and PeerTube. Remove Audius, media.ccc.de and Bandcamp from active routes (not just hidden UI).
- Map source results to ViTune `MediaItem` metadata and image URLs; map a provider's playable stream/manifest URL to Media3's service resolver, with source-specific headers, expiry and retry handling. Never pass a watch-page URL as if it were media bytes.
- Keep search sections distinct by source; show unsupported type and failed sources honestly. Persist source preference only after a successful real-device test.
- Rebrand the UI to CandyTune with its candy material system after the base build; preserve third-party attribution, not upstream icon/artwork.
- Test build, unit tests, source searches, playback audible, image metadata, queue transitions, background/service/notification, Android 13+ permission paths and reopening player on a physical device.

## Safety gates before any delivery
CI is a compile/test gate, not proof of working audio. Do not send or call a binary a finished app until a physical Android test confirms launch, search results, artwork and audible playback for each adapter, queue/next, background controls and persistence. Keep `main` of CandyTune unchanged until the user explicitly approves integrating the branch.
