# The Other Side — Prototype 0.1

This is a playable, offline-first PWA proof of concept for the grounded action/life-simulation direction discussed in chat. It is not the finished game or a full 3D engine.

## Current playable slice
- Landscape-first Android touch layout, with a virtual movement stick and action buttons.
- A small fictional neighbourhood rendered locally with Canvas (no external libraries, images, fonts, CDNs, accounts, or runtime downloads).
- Free movement, a following camera composition, one contact NPC, one hostile NPC, basic pursuit and attack behaviour.
- Punch, kick, grapple and dodge actions with range/stamina constraints.
- Condition and injury states that affect stamina and are described rather than shown as a conventional health bar.
- A simple objective, time-of-day clock, wallet, interaction, rest/recovery loop, and local save.
- PWA manifest and service worker cache the app shell for offline play after the first successful visit.

## Offline and data use
The game makes no application network requests. The service worker caches the HTML, CSS, JavaScript, manifest and SVG icon. After the first load while online, repeat play is served from the device cache. Browser/OS installation itself may need a connection once. Clearing site storage removes the offline cache and local save.

## Controls
- Left virtual stick: move.
- DODGE: quick evasive step.
- PUNCH / KICK: strike when close.
- GRAB: close-range clinch/grapple action.
- ACT: speak to the contact, advance the objective, or rest when the conditions are met.
- Pause: pause, resume, or reset the local session.

## Deliberate limitations
The scene is a lightweight 2D canvas depth illusion, not true 3D. Character models, authored animations, robust collision, detailed grappling, persistent city simulation, vehicles, relationships, branching narrative, audio, and a custom native rendering engine are not implemented yet. This prototype is intended to validate the basic game loop and mobile interaction without large downloads.
