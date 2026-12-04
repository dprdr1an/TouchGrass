# Quest illustrations

The 17 quest images and the fallback (`quest_default`) are original flat illustrations **drawn from code** in `scenes.py`. They use a shared palette and helpers in `lib.py`, the same greens, creams and warm yellows as the app.

- **No outside images:** no image-generation model, stock photo, remote URL, text or logo was used.
- **Size and placement:**
  - Each image is 960×540 WebP, about 8–16 KB (about 190 KB for all 18).
  - They live in `app/src/main/res/drawable-nodpi/`.
  - Every scene keeps its subject in the centre "safe area", so wide list cards and taller detail headers both crop cleanly (`centerCrop`).

| Image key (API `imageKey`) | Quest (slug) | Scene |
|---|---|---|
| `golden_hour` | golden-hour-walk | Walker on a park path at sunset, lamp post, river |
| `park_loop` | park-loop-challenge | Oval loop trail around a pond with joggers |
| `picnic` | picnic-with-friends | Two friends on a checked blanket with a basket under a tree |
| `sketch_park` | sketch-in-the-park | Open sketchbook and pencil on a park bench |
| `call_someone` | call-someone-you-miss | Person on a bench on a phone call, heart speech bubble |
| `tree_spotting` | tree-spotting | Five different tree species with garden labels |
| `bird_watch` | bird-watching | Three birds on a branch, binoculars on a lakeside fence |
| `bike_brunch` | bike-to-brunch | Cyclist on a harbour path by a café with pancakes |
| `hilltop_hike` | hilltop-hike | Zig-zag trail to a summit flag |
| `plant_something` | plant-something | Seedling in a pot, watering can, seed packet by a window |
| `no_phone_coffee` | no-phone-coffee | Café table: coffee, pastry, book, no phone in view |
| `farmers_market` | farmers-market-haul | Market stall with crates of produce under an awning |
| `sunrise_stretch` | sunrise-stretch | Person stretching on a mat at sunrise |
| `trail_run` | trail-run-5k | Runner on a forest dirt trail with a marker post |
| `frisbee` | frisbee-in-the-park | Friends throwing a frisbee on a field |
| `cloud_watch` | cloud-watching | Animal-shaped clouds above tall grass |
| `stargazing` | stargazing-session | Night sky, constellation, telescope at a lookout |
| *(anything else)* | — | `quest_default`: neutral park path (fallback) |

**To change or add an image:**
1. Edit or add a function in `scenes.py` and register it in `ALL`.
2. Run `python3 tools/quest-art/build.py <key>`.
3. Add the key to `QUEST_IMAGE_KEYS` in `backend/src/db/seed/data.ts` and to `Icons.questPhoto` in the app. The backend seed test and the app's `QuestImagesTest` check that these stay in sync.
