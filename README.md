# Sheila — The Other Side PWA prototype

This branch repurposes this previously inactive repository for a lightweight, installable, offline-first Android game prototype.

## Publish with GitHub Pages
The included workflow publishes this branch to GitHub Pages whenever it changes. After the first successful Pages deployment, open the repository's **Settings → Pages** to find the live HTTPS URL. Open that URL in Chrome on Android and choose **Install app** or **Add to Home screen**. Rotate the phone to landscape.

## Offline play
The app shell is cached by its service worker after the first successful visit. Gameplay makes no runtime network requests and uses no remote assets, libraries, fonts, or APIs. After the cache is created, it runs offline and saves progress locally on the device. The first visit and initial installation require a connection.

## Prototype scope
See [GAME-DESIGN.md](./GAME-DESIGN.md) for the playable slice, controls, offline behaviour and limitations. This is a lightweight proof of concept, not the final 3D game.
