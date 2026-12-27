# Companion bonds

Each mascot has a separate bond. Equip a mascot to earn XP for them. Open the bond label on Home or Studio to see that mascot’s progress. Opening another companion’s profile shows their own progress and gifts without equipping them.

| Level | Total Bond XP | Reward |
| --- | --- | --- |
| 1 | 0 | First companion title |
| 3 | 160 | Companion-colored signature ring around the Home portrait and profile picture |
| 4 | 240 | Second companion title |
| 8 | 560 | Final companion title |
| 10 | 720 | Living landscape on Home and Studio |

The first title is available immediately. Tap to claim later gifts. The red dot identifies a companion with unclaimed gifts. Claims, pinned titles and portrait preferences stay on this device, scoped to the account and mascot. The daily high-five coin bonus stays shared across the account.

## Upgrades and sync

Room 24 copies the previous shared XP, including partial levels, to Pip and the mascots in the existing inventory. On an older cloud backup the app takes the same snapshot from the saved ownership lists. Once the per-mascot field exists, later unlocks start at level 1 with zero XP. Tester builds use real saved progress too.

Cloud merges keep the higher XP for each mascot independently. The old scalar remains for older clients. Deploy the additive Firestore rules before distributing the app.
