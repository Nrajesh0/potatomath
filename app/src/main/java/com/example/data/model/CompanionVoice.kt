package com.example.data.model

import java.util.Calendar

/**
 * Offline personality-driven companion voice engine.
 * Each mascot speaks with an unmistakable temperament and style:
 * - Rook (Spark Raccoon): Hyper, kinetic speedster
 * - Mochi (Cloud Bunny): Warm, dreamy cheerleader
 * - Kibo (Scholar Owl): Dry, analytical tactician
 * - Byte (8-Bit Bot): Chaotic retro arcade gamer
 * - Lumi (Starlight Axolotl): Neon bioluminescent axolotl with effortless main-character energy
 * - Freya (Lunar Rider) races the northern lights with Orbit, her snowy owl.
 * - Ella (Starlight Weaver): Graceful stargazer weaving golden constellations, comets & lunar crescents
 * - Aurelia (Solstice Blossom): Warm sunlit weaver summoning golden solar butterflies & blooming sun-lotuses
 * - Wukong (Great Sage Monkey King): Bold, playful, razor-sharp Monkey King surfing the Somersault Cloud
 */
object CompanionVoice {

    private fun resolveVisibleMascotId(mascotId: String): String = when {
        mascotId == "mascot_pebble" -> "mascot_pip"
        mascotId == GameCatalog.AURELIA_MASCOT_ID && !GameCatalog.isAureliaEventActive -> "mascot_pip"
        mascotId == GameCatalog.CINDERELLA_MASCOT_ID && !GameCatalog.isCinderellaEventActive -> "mascot_pip"
        mascotId == GameCatalog.RUNE_MASCOT_ID && !GameCatalog.unreleasedCompanionsEnabled -> "mascot_pip"
        mascotId == GameCatalog.REI_MASCOT_ID && !GameCatalog.unreleasedCompanionsEnabled -> "mascot_pip"
        mascotId == GameCatalog.VESPA_MASCOT_ID && !GameCatalog.unreleasedCompanionsEnabled -> "mascot_pip"
        mascotId == GameCatalog.RIO_MASCOT_ID && !GameCatalog.isRioEventActive -> "mascot_pip"
        mascotId == GameCatalog.AKARI_MASCOT_ID && !GameCatalog.isAkariEventActive -> "mascot_pip"
        mascotId == GameCatalog.WUKONG_MASCOT_ID && !GameCatalog.isWukongEventActive -> "mascot_pip"
        else -> mascotId
    }

    private fun timeOfDayGreeting(hour: Int): String = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Hey"
        in 17..21 -> "Evening"
        else -> "Late night"
    }

    fun homeGreeting(
        mascotId: String,
        userName: String,
        streak: Int,
        totalSolved: Int,
        hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): String {
        val visibleMascotId = resolveVisibleMascotId(mascotId)
        val greet = timeOfDayGreeting(hour)
        val firstName = userName.trim().ifEmpty { "friend" }
        if (streak >= 5 && totalSolved % 3 == 0) {
            return when (visibleMascotId) {
                "mascot_mochi" -> "$streak days together, $firstName! Soft & steady!"
                "mascot_kibo" -> "$streak-day cadence, $firstName. Statistically rare."
                "mascot_bloop" -> "${streak}X DAY STREAK!! DON'T DROP THE COMBO, ${firstName.uppercase()}!"
                "mascot_astro" -> "$streak-day glow streak, $firstName! Main character unlocked~"
                "mascot_frost_queen" -> "$streak days airborne, $firstName! Orbit is counting too."
                "mascot_cinderella" -> "$streak days shining across the cosmos, $firstName! Every constellation marks a new record!"
                "mascot_aurelia" -> "$streak sunlit days together, $firstName! Our golden butterflies shine brighter every morning!"
                GameCatalog.RUNE_MASCOT_ID -> "$streak days together, $firstName. Our pack is growing!"
                GameCatalog.REI_MASCOT_ID -> "$streak days, $firstName. Dot hasn’t missed a single orbit."
                GameCatalog.VESPA_MASCOT_ID -> "$streak days in a row, $firstName. Zip’s keeping count!"
                GameCatalog.RIO_MASCOT_ID -> "$streak days on the rails, $firstName!"
                GameCatalog.AKARI_MASCOT_ID -> "$streak days, $firstName! One more lantern for the river."
                "mascot_wukong" -> "$streak days riding the Somersault Cloud, $firstName! Not even the Jade Palace could stop this streak!"
                else -> "$streak-day streak, $firstName! Feet barely touching the ground!"
            }
        }

        return when (visibleMascotId) {
            "mascot_mochi" -> when (hour) {
                in 5..11 -> "Soft morning, $firstName~ Ready for a cozy round?"
                in 22..23, in 0..4 -> "Midnight clouds, $firstName. One gentle sprint?"
                else -> "Hiii $firstName! I saved us a lucky streak!"
            }
            "mascot_kibo" -> when (hour) {
                in 5..11 -> "$greet, $firstName. Sharp mind, zero wasted taps."
                in 22..23, in 0..4 -> "Late hours suit clear logic, $firstName."
                else -> "$greet, $firstName. Let's tighten reaction time."
            }
            "mascot_bloop" -> when (hour) {
                in 5..11 -> "BOOTING UP!! MORNING ${firstName.uppercase()}!"
                in 22..23, in 0..4 -> "LATE NIGHT ARCADE GRIND, ${firstName.uppercase()}!"
                else -> "PLAYER 1 READY!! LET'S SHRED THIS CLOCK!"
            }
            "mascot_astro" -> when (hour) {
                in 20..23, in 0..4 -> "Neon glow hours, $firstName! Let's cook a new PB~"
                else -> "Heyyy $firstName! Gills glowing, brain flowing!"
            }
            "mascot_frost_queen" -> when (hour) {
                in 5..11 -> "Morning, $firstName! Orbit’s up early. Race him?"
                in 12..16 -> "Hey $firstName, I saved you the front of the board."
                in 17..20 -> "There’s the first star, $firstName. Ready for takeoff?"
                else -> "Quiet skies tonight, $firstName. Let’s fly."
            }
            "mascot_cinderella" -> when (hour) {
                in 5..11 -> "Dawn stars fade into gold, $firstName! A calm mind beats any timer!"
                in 12..16 -> "Welcome to the observatory, $firstName~ Ready for a starlit run?"
                in 17..20 -> "Golden twilight across the cosmos, $firstName! Comets aligned and ready!"
                else -> "The crescent moon shines bright, $firstName — let's chart one more victory!"
            }
            "mascot_aurelia" -> when (hour) {
                in 5..11 -> "Golden sunrise, $firstName! Our sun-lotus petals are wide awake!"
                in 12..16 -> "Ooh, you're back, $firstName! Ready to chase a sparkling new record?"
                in 17..20 -> "Golden butterflies are rising at dusk, $firstName — let's make every answer glow!"
                else -> "Warm solstice blooms tonight, $firstName. One serene run?"
            }
            GameCatalog.RUNE_MASCOT_ID -> "One little step together, $firstName?"
            GameCatalog.REI_MASCOT_ID -> "One problem before my nap, $firstName?"
            GameCatalog.VESPA_MASCOT_ID -> "Hey $firstName, one warm-up lap before we go for a record?"
            GameCatalog.RIO_MASCOT_ID -> "Hey $firstName, Cap saved you a spot on the ramp."
            GameCatalog.AKARI_MASCOT_ID -> "I saved you a lantern, $firstName. What shall we wish for?"
            "mascot_wukong" -> when (hour) {
                in 5..11 -> "Morning mist over Flower-Fruit Peak, $firstName! Grab your staff — let's shatter the clock!"
                in 12..16 -> "Heh, right on time, $firstName! One leap on the Somersault Cloud and these numbers are ours!"
                in 17..20 -> "Crimson dusk over the Jade Gate, $firstName — ready to stir up some havoc?"
                else -> "Late-night training on the cloud, $firstName? My Fiery Golden Eyes never blink!"
            }
            else -> when (hour) {
                in 5..11 -> "Up already, $firstName?! Let's race the sunrise!"
                in 22..23, in 0..4 -> "Still awake, $firstName? Quick blitz before sleep!"
                else -> "C'mon $firstName! That clock isn't gonna beat itself!"
            }
        }
    }

    fun studioGreeting(
        mascotId: String,
        userName: String,
        hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): String {
        val visibleMascotId = resolveVisibleMascotId(mascotId)
        val firstName = userName.trim().ifEmpty { "friend" }
        return when (visibleMascotId) {
            "mascot_mochi" -> "Yay, wardrobe time, $firstName! Pastel mood today?"
            "mascot_kibo" -> "Select precision gear, $firstName."
            "mascot_bloop" -> "CHARACTER SELECT!! PICK MY SKIN, ${firstName.uppercase()}!"
            "mascot_astro" -> "Glow-up check, $firstName! Let's pick an iconic look~"
            "mascot_frost_queen" -> when (hour) {
                in 5..11 -> "Morning, $firstName! Which suit should we fly in?"
                in 20..23, in 0..4 -> "Orbit wants the sparkly one, $firstName. Your call."
                else -> "Goggles up, $firstName! Try a new flight suit."
            }
            "mascot_cinderella" -> when (hour) {
                in 5..11 -> "Morning light in the starlight atelier, $firstName! Shall we style our gown?"
                in 20..23, in 0..4 -> "Cosmic stardust fills the mirror, $firstName~ Tap me to cast a comet!"
                else -> "Welcome to the starlight atelier, $firstName! Pick our crescent crown or cosmos theme!"
            }
            "mascot_aurelia" -> when (hour) {
                in 5..11 -> "Sunlight through the garden studio, $firstName! Let's try a radiant look~"
                in 20..23, in 0..4 -> "Golden butterfly glow in the dressing room, $firstName! Pick something bright!"
                else -> "Welcome to my solstice atelier, $firstName! Tap me to see all 8 butterfly dances!"
            }
            GameCatalog.RUNE_MASCOT_ID -> "The wisps want to help pick my hoodie."
            GameCatalog.REI_MASCOT_ID -> "Dot picked the colors, $firstName. I was asleep."
            GameCatalog.VESPA_MASCOT_ID -> "Zip wants the helmet with wings. What do you think, $firstName?"
            GameCatalog.RIO_MASCOT_ID -> "Which hoodie goes with these wheels, $firstName?"
            GameCatalog.AKARI_MASCOT_ID -> "Pick a silk, $firstName. I’ll find a comb to match."
            "mascot_wukong" -> when (hour) {
                in 5..11 -> "Dragon Palace armory is open, $firstName! Pick my battle mail and let's fly!"
                in 20..23, in 0..4 -> "Golden armor gleams sharpest at midnight, $firstName — tap me to spin the Ruyi Staff!"
                else -> "Step into the Great Sage's armory, $firstName! Tap me to see all 8 cloud arts!"
            }
            else -> if (hour in 5..11) "Morning makeover, $firstName! Make me look fast!"
            else "Ooh, gear swap! Pick something electric, $firstName!"
        }
    }

    fun ambientThought(
        mascotId: String,
        userName: String,
        seed: Int,
        inStudio: Boolean
    ): String {
        val visibleMascotId = resolveVisibleMascotId(mascotId)
        val firstName = userName.trim().ifEmpty { "friend" }
        val pool = if (inStudio) {
            when (visibleMascotId) {
                "mascot_mochi" -> listOf(
                    "Do fluffy ears go with everything?",
                    "Cloud colors feel extra lucky today~",
                    "Thanks for hanging out, $firstName.",
                    "Sparkles + pastel = peak vibes!"
                )
                "mascot_kibo" -> listOf(
                    "29² = 841. Mental recall intact.",
                    "Form follows clarity.",
                    "Take your measure, $firstName.",
                    "A clean aesthetic lowers cognitive drag."
                )
                "mascot_bloop" -> listOf(
                    "ZERO ANTI-ALIASING!! PURE PIXELS!!",
                    "8-BIT DRIP INCREASES FPS BY +40%!",
                    "HEY $firstName, GOT ANY COINS FOR SKINS?",
                    "SCANLINES LOOKING EXTRA CRISPY!"
                )
                "mascot_astro" -> listOf(
                    "Bioluminescence hits different in dark mode~",
                    "47² = 2209. Effortless.",
                    "Wait, this color combo is actually iconic, $firstName!",
                    "Bubble check: immaculate."
                )
                "mascot_frost_queen" -> listOf(
                    "Orbit learned to count by tracking shooting stars.",
                    "My first moonflip ended in a snowbank.",
                    "Orbit keeps stealing my goggles. He has his own!",
                    "The trick to landing? Look where you want to go.",
                    "The Prism Crown doubles as a landing beacon.",
                    "My compass always points to the next challenge.",
                    "We’ve got a tailwind, $firstName!",
                    "Tap me to see a trick. Orbit’s been practicing!"
                )
                "mascot_cinderella" -> listOf(
                    "Every constellation connects the dots smoothly — just like mental shortcuts!",
                    "Starlight shimmer! Watch golden comets weave around our nebula gown~",
                    "Try Starlight Cosmos UI or Lunar Crescent UI in Themes — both transform the whole app!",
                    "Notice my floating crescent moon spinning above my palm? Tap me to launch a comet!",
                    "Poise in the first second makes every answer glide across the sky, $firstName.",
                    "Tap me again — I've charted 8 celestial dances just for this studio!"
                )
                "mascot_aurelia" -> listOf(
                    "Watch my golden sun-lotus glow — fresh solstice blossoms woven in just for today!",
                    "Every fluttering golden butterfly carries a tiny math wish, $firstName~",
                    "Try equipping Butterfly Dusk UI or Solstice Meadow UI in Themes — both are free gifts!",
                    "Tap me again! I practiced 8 whole butterfly dances with my sunfinch buddy!",
                    "Warm solar gold makes every silk wrap shimmer like noon sunlight.",
                    "A curious heart solves faster than a worried mind, $firstName!"
                )
                GameCatalog.RUNE_MASCOT_ID -> listOf("These sleeves are perfect for hiding.", "Who put stars on my ears?", "I like this one, $firstName.")
                GameCatalog.REI_MASCOT_ID -> listOf("Dot likes the stars.", "That one feels soft.", "Can we keep the sleeves long?")
                GameCatalog.VESPA_MASCOT_ID -> listOf(
                    "Zip, the helmet is not a parking spot.",
                    "Which color looks fastest in the dark?",
                    "The fins stay on for the next lap."
                )
                GameCatalog.RIO_MASCOT_ID -> listOf(
                    "Cap, we talked about spraying the laces.",
                    "Try the crown. It floats even when I land.",
                    "Mint or coral, $firstName?"
                )
                GameCatalog.AKARI_MASCOT_ID -> listOf(
                    "My tails keep borrowing my hairpins.",
                    "The first lantern is for the wish we almost forgot.",
                    "Try the jade silk under the lanterns, $firstName."
                )
                "mascot_wukong" -> listOf(
                    "13,500 jin of iron-gold staff and I still spin it with one finger, $firstName!",
                    "Phoenix-Feather Crown + Great Sage Mail? Even the Dragon King would applaud!",
                    "Try Havoc in Heaven UI or Flower-Fruit Peak UI in Themes — both transform the whole app!",
                    "72 Transformations, and mental math is my 73rd trick, $firstName!",
                    "One leap on the Somersault Cloud covers 108,000 li — let's fly through these drills!",
                    "Tap me again — I've got 8 legendary Monkey King techniques ready to show off!"
                )
                else -> listOf(
                    "Wait — does a visor make me 10% faster?",
                    "18 × 5 = 90! Bet I said it first!",
                    "Okay okay, less dressing, more sprinting!",
                    "Lightning bolt stays crisp, $firstName!"
                )
            }
        } else {
            when (visibleMascotId) {
                "mascot_mochi" -> listOf(
                    "Tiny breath in, crisp tap out~",
                    "Even 60 seconds blooms a streak!",
                    "You've got soft-speed magic, $firstName.",
                    "Ready whenever your thumbs are!"
                )
                "mascot_kibo" -> listOf(
                    "19 × 21 = 400 − 1 = 399. Instant.",
                    "Compute left-to-right; carry less.",
                    "Aim for 96% accuracy first. Speed follows.",
                    "Observe the last digit before multiplying."
                )
                "mascot_bloop" -> listOf(
                    "NO LAG DETECTED!! LET'S SPEEDRUN!",
                    "625 / 25 = 25!! CRIT HIT!",
                    "SMASH THAT FEVER BAR TO 100%!",
                    "INSERT FOCUS -> OUTPUT HIGH SCORE!"
                )
                "mascot_astro" -> listOf(
                    "48² = 2304! We didn't even blink~",
                    "Catch the wave and let the combos stack, $firstName!",
                    "Every tricky number has a shortcut hiding inside.",
                    "Your brain is literally glowing right now!"
                )
                "mascot_frost_queen" -> listOf(
                    "Breathe in stillness, strike at light speed, $firstName.",
                    "Refract the problem — let every answer crystallize instantly.",
                    "25² = 625. Effortless as bending a sunbeam.",
                    "Even the trickiest chain splits cleanly through a prism.",
                    "Cool nerves win tight timers — I've got your back, $firstName!",
                    "Let's paint the leaderboard in aurora light!",
                    "12.5% is simply dividing by 8 — clean as a cut prism.",
                    "A calm mind calculates twice as fast as a rushed one.",
                    "Our +25% reward boost is ready for takeoff!",
                    "Ready for a cascade of perfect streaks, $firstName?"
                )
                "mascot_cinderella" -> listOf(
                    "Race the shooting comets with crisp rhythmic taps, $firstName!",
                    "12² = 144 — twelve constellations across the golden zodiac~",
                    "A steady orbit keeps your focus smooth under pressure.",
                    "Every +25% coin and XP blessing adds cosmic stardust to your streak!",
                    "Connect each number like stars in the sky — one crisp step at a time, $firstName!",
                    "Starlight precision: zero panic, pure confidence!"
                )
                "mascot_aurelia" -> listOf(
                    "Follow the golden butterflies, $firstName — every step lights the next!",
                    "15 × 15 = 225! Bright as a blooming sun-lotus at noon~",
                    "Breathe easy, trust your spark, and watch those streaks bloom!",
                    "Every big number unfolds like soft petals when you look closely.",
                    "Your +25% solstice blessing is glowing — let's gather a meadow full of coins!",
                    "Ready to spread our wings and chase a brand-new personal best, $firstName?"
                )
                GameCatalog.RUNE_MASCOT_ID -> listOf("Four paws per wolf. Three wolves make twelve!", "Try splitting the pack into pairs.", "Take your time, $firstName.")
                GameCatalog.REI_MASCOT_ID -> listOf("Double it twice to multiply by four.", "Try ten groups, then take one away for nine.", "Take a breath, $firstName. Time can wait.")
                GameCatalog.VESPA_MASCOT_ID -> listOf(
                    "Four laps in 60 seconds. That’s 15 seconds a lap!",
                    "If the numbers look big, split them at the bend.",
                    "Clean lap first. Speed comes later, $firstName."
                )
                GameCatalog.RIO_MASCOT_ID -> listOf(
                    "Three tricks on each of four ramps. Twelve landings!",
                    "Break it into two smaller jumps.",
                    "Another round, $firstName?"
                )
                GameCatalog.AKARI_MASCOT_ID -> listOf(
                    "Nine tails, nine lanterns each. That’s 81 little lights.",
                    "Listen closely. Even a tiny wish makes a sound.",
                    "Take your time, $firstName. I’ll keep the light on."
                )
                "mascot_wukong" -> listOf(
                    "72 × 15 = 1080! Just like the 108,000 li of my Somersault Cloud, $firstName!",
                    "Fiery Golden Eyes locked on — no tricky digit can disguise itself from us!",
                    "Ruyi Staff ready! Strike the tens first, then sweep the ones clean!",
                    "Your +25% Great Sage blessing is blazing — let's raid the leaderboard for coins!",
                    "Stay loose, grin wide, and outsmart every boss bot in the arena, $firstName!",
                    "Too slow for a Monkey King? Never! Let's break your personal best right now!"
                )
                else -> listOf(
                    "17 × 4 = 68! Boom! Your turn!",
                    "Warm-up? Who needs a warm-up, GO!",
                    "Left-to-right addition shaves half a second!",
                    "Tap fast, trust the first flash!"
                )
            }
        }
        return pool[Math.floorMod(seed, pool.size)]
    }

    fun playfulReply(
        mascotId: String,
        userName: String,
        nonce: Int
    ): String {
        val visibleMascotId = resolveVisibleMascotId(mascotId)
        val firstName = userName.trim().ifEmpty { "friend" }
        val pool = when (visibleMascotId) {
            "mascot_mochi" -> listOf(
                "Eep! That tickles, $firstName~",
                "Sending marshmallow luck!",
                "You make math feel cozy!",
                "10/10 head-pat!"
            )
            "mascot_kibo" -> listOf(
                "Hoo. Reflexes verified, $firstName.",
                "Maintain composure.",
                "Noted. Ready for timed drills.",
                "Focus remains unbroken."
            )
            "mascot_bloop" -> listOf(
                "BLEEP-BLOOP!! TURBO BOOST!!",
                "BUTTON MASHING DETECTED!!",
                "9999 COMBO ENERGY!!",
                "OVERCLOCKED AND READY!!"
            )
            "mascot_astro" -> listOf(
                "Bloop~ gills at full neon!",
                "Stoppp, you're making me glow brighter, $firstName!",
                "Certified main-character boop!",
                "Let's go make the leaderboard sparkle!"
            )
            "mascot_frost_queen" -> listOf(
                "One moonflip, coming right up!",
                "Orbit! That’s my head, not a runway.",
                "Goggles down. Race you to the next star, $firstName!",
                "A perfect loop, Orbit! You’ve been practicing.",
                "Shh… just five more minutes.",
                "Catch that aurora, $firstName!",
                "Wing five! Nailed it.",
                "Make a wish, $firstName! I’ll catch the next one."
            )
            "mascot_cinderella" -> listOf(
                "A celestial pirouette across the starlight just for you, $firstName!",
                "Watch the golden crescent spin — every orbit brings good luck!",
                "Comet burst!! Golden shooting stars streaking through the cosmos~",
                "Constellation chart unlocked! Mapping your path to a new record!",
                "Glide through the nebula! Care to stargaze before our next sprint?",
                "Lunar resonance!! Silvery moonbeams and stardust ribbons!",
                "Star-orrery spin! Every planet aligned in perfect rhythm~",
                "Grand Comet Finale!! A whole meteor shower of golden triumph!"
            )
            "mascot_aurelia" -> listOf(
                "Make a wish, $firstName! Watch our golden butterflies flutter into twilight~",
                "Whoa — my sun-lotus is blooming! Warm solstice magic is wide awake!",
                "Spin with the golden petals, $firstName! The whole meadow is cheering!",
                "A sunlit curtsey for the brightest mind in the garden~",
                "Look! My tiny crowned sunfinch is fluttering right beside the butterflies!",
                "Sun-lotus pollen on the warm breeze — feels like a winning streak!",
                "I wove a golden butterfly spiral for your next personal best, $firstName!",
                "Solstice finale!! A dazzling swarm of golden butterflies just for you!"
            )
            GameCatalog.RUNE_MASCOT_ID -> listOf("Oh! Hi…", "Which ear was that?", "One little star for you.", "Come back, you two!", "Safe inside.", "I can howl too!", "Stay behind me, $firstName!", "All tucked in.")
            GameCatalog.REI_MASCOT_ID -> listOf("I was almost asleep…", "Gravity can take a break.", "Easy, Dot.", "Five more minutes.", "That crack was already there.", "Wrong portal!", "Eyes open, Dot.", "Goodnight, $firstName.")
            GameCatalog.VESPA_MASCOT_ID -> listOf(
                "Front wheel up!",
                "One spin… caught it!",
                "Knuckles, Zip!",
                "Tuck in. Here comes the straight!",
                "Visor clear. Thanks, Zip!",
                "That’s my starting grid song!",
                "Just resting my eyes…",
                "We took the flag, $firstName!"
            )
            GameCatalog.RIO_MASCOT_ID -> listOf(
                "Two stripes. Stick the landing!",
                "One last stroke… there!",
                "Even Cap knows the beat.",
                "Hey! That was my good hoodie.",
                "Catch my draft!",
                "Bring it in, Cap.",
                "Five minutes. Keep my spot.",
                "That’s our skyline, $firstName!"
            )
            GameCatalog.AKARI_MASCOT_ID -> listOf(
                "Shh… did you hear that wish?",
                "Caught it! Right on a cherry petal.",
                "One little breath… there’s the light.",
                "Nine tails to clear the way!",
                "Through the mask, I can see the crossing.",
                "Follow the fireflies, $firstName.",
                "Up you go. Find your way home.",
                "A shower of blossoms! Our wish made it."
            )
            "mascot_wukong" -> listOf(
                "Jindouyun flip!! One somersault and we're halfway across the sky, $firstName!",
                "Ruyi Jingu Bang — EXPAND!! *golden pillar shockwave rattles the cloud*",
                "72 Transformations clone dash!! Blink twice and you'll miss all three of me!",
                "Fiery Golden Eyes awakened!! Every hidden pattern just lit up in gold!",
                "Havoc in Heaven whirlwind!! Watch the crimson-gold vortex spin, $firstName!",
                "Peach Garden vault!! Three acrobatic bounds and a shower of immortal blossoms!",
                "Dragon Palace tidal surge!! Surf the jade wave straight to a new record!",
                "Great Sage Ascension!! Equal of Heaven — now let's go crush that timer, $firstName!"
            )
            else -> listOf(
                "Whoa!! Fast reflexes, $firstName!",
                "Tag! You're it — race you to 30 QPM!",
                "ZAP! Full battery!",
                "Can't catch me!"
            )
        }
        return pool[Math.floorMod((nonce - 1).coerceAtLeast(0), pool.size)]
    }

    fun outfitReaction(
        mascotId: String,
        itemName: String,
        nonce: Int
    ): String {
        val visibleMascotId = resolveVisibleMascotId(mascotId)
        return when (visibleMascotId) {
            "mascot_mochi" -> listOf(
                "Ooh, $itemName feels so soft and pretty!",
                "Yay!! Look how cute $itemName is!",
                "Best studio styling ever~"
            )[Math.floorMod(nonce, 3)]
            "mascot_kibo" -> listOf(
                "$itemName — austere and practical.",
                "Optimal fit. Proceed.",
                "Clean silhouette."
            )[Math.floorMod(nonce, 3)]
            "mascot_bloop" -> listOf(
                "EQUIPPED [$itemName]!! +50 SWAG STATS!",
                "PIXEL LOADOUT UPDATED!!",
                "S-TIER GEAR EQUIPPED!!"
            )[Math.floorMod(nonce, 3)]
            "mascot_astro" -> listOf(
                "$itemName is literally iconic~",
                "Wait, $itemName goes crazy with my gills!",
                "10/10 glow-up!"
            )[Math.floorMod(nonce, 3)]
            "mascot_frost_queen" -> when (itemName) {
                "Prism Crown" -> "The crown fits over my goggles! Now for a test flight."
                "Borealis Halo" -> "Orbit, fly through the halo!"
                "Aurora Ribbons", "Aurora Night UI" -> "Follow the aurora ribbons. They lead us home."
                "Prism Resonance", "Prism Glass UI" -> "The whole sky shines like Prism Glass!"
                "Emerald Flight Suit" -> "Emerald flight suit on. Let’s chase the northern lights!"
                "Sapphire Flight Suit" -> "Sapphire blue for a midnight run."
                "Rose Flight Suit" -> "Pink snowflakes! Orbit can spot me from a mile away."
                "Moonboard Ace" -> "Moonboard Ace! That took a lot of snowy landings."
                else -> listOf(
                    "$itemName shimmers like freshly cut prisms!",
                    "Orbit approves of $itemName.",
                    "Enchanting choice! $itemName feels woven from pure starlight.",
                    "Crisp, luminous, and unmistakably radiant — $itemName fits right in.",
                    "Ooh, $itemName brings out my prismatic sparkle!",
                    "Now this is luminous styling with $itemName!"
                )[Math.floorMod(nonce, 6)]
            }
            "mascot_cinderella" -> when (itemName) {
                "Crescent Tiara" -> "Oh, look how the golden crescent gem catches the starlight!"
                "Nebula Halo" -> "Orbiting stardust and a celestial crescent crest — ready to chart the skies!"
                "Comet Trail" -> "Shooting comets! Golden starlight trails sweeping right around us~"
                "Constellation Chart" -> "Look closely — a rotating golden star chart and orbiting lunar crescents!"
                "Starlight Cosmos UI" -> "The whole app just turned deep indigo cosmos and golden constellations!"
                "Lunar Crescent UI" -> "Silvery moonbeams across every screen — clear and radiant as starlight!"
                "Nebula Velvet" -> "Deep cosmic velvet stitched with golden constellations — pure celestial elegance!"
                "Starlight Rose Silk" -> "Luminous blush-rose nebula silk with golden star filigree — dreamy!"
                "Starlight Sovereign" -> "Starlight Sovereign unlocked — weaver of golden constellations and comets!"
                else -> listOf(
                    "$itemName shines straight out of the cosmos!",
                    "Ooh, $itemName catches every comet sparkle beautifully~",
                    "Graceful, luminous, and timeless — $itemName suits us!",
                    "Golden crescents + $itemName? Unbeatable celestial style!"
                )[Math.floorMod(nonce, 4)]
            }
            "mascot_aurelia" -> when (itemName) {
                "Solstice Crown" -> "Ooh, the Solstice Crown! Look how the lotus gem catches the sunlit glow!"
                "Blossom Wreath" -> "Sunlit petals and a perched golden butterfly — fresh out of the meadow!"
                "Sunfinch Pal" -> "Hehe! My little golden sunfinch insists on wearing his own tiny crown!"
                "Golden Butterflies" -> "Ooh, glowing golden solar butterflies fluttering right around us!"
                "Sun-Lotus Bloom" -> "Golden petals aglow! Warm sun-lotus blossoms swirling in the breeze~"
                "Butterfly Dusk UI" -> "Whoa!! Look around — the entire app just turned into a glowing butterfly dusk!"
                "Solstice Meadow UI" -> "Golden petals aglow!! Every screen across the app is blooming in warm solstice gold!"
                "Solstice Sun-Gown" -> "Sunlit coral-gold silk and sunburst obi — ready for the solstice bloom!"
                "Twilight Blossom" -> "Deep twilight indigo silk! Every golden butterfly glows twice as bright against it~"
                "Solstice Luminary" -> "Solstice Luminary equipped — weaver of sun-lotus blossoms and butterflies!"
                else -> listOf(
                    "$itemName glows so warmly in the sunlight!",
                    "Ooh, I love $itemName — it feels fresh out of a sunlit meadow!",
                    "Gold silk, blossoms, and $itemName? Pure solstice magic~",
                    "Look how $itemName brings out my golden hair!"
                )[Math.floorMod(nonce, 4)]
            }
            GameCatalog.RUNE_MASCOT_ID -> "$itemName is pack approved!"
            GameCatalog.REI_MASCOT_ID -> "$itemName just entered our orbit."
            GameCatalog.VESPA_MASCOT_ID -> "$itemName goes straight on the starting grid!"
            GameCatalog.RIO_MASCOT_ID -> "$itemName looks fast already."
            GameCatalog.AKARI_MASCOT_ID -> "The lantern light suits $itemName, don’t you think?"
            "mascot_wukong" -> when (itemName) {
                "Phoenix-Feather Crown" -> "Heh! The Fengchi Zijinguan — twin crimson phoenix plumes sweeping the clouds!"
                "Golden Fillet" -> "My iconic Golden Fillet, glowing with ember fire — sharp focus, zero hesitation!"
                "Somersault Cloud" -> "Jindouyun awakened! 108,000 li in a single leap — hang on tight!"
                "Ruyi Staff Aura" -> "Ruyi Jingu Bang spinning in orbit! Nothing stands in the Great Sage's path!"
                "Havoc in Heaven UI" -> "Danao Tiangong!! The whole app just lit up in imperial lacquer, crimson clouds, and molten gold!"
                "Flower-Fruit Peak UI" -> "Home sweet Huaguoshan!! Celadon mist, Water Curtain Cave shimmer, and immortal peach blossoms!"
                "Great Sage Mail" -> "Suozi Huangjinjia — molten golden chainmail forged in the Dragon Palace!"
                "Jade Pilgrim Silk" -> "Crisp mountain-jade silk and tiger-sash! Light on my feet and ready to sprint!"
                "Great Sage" -> "Great Sage, Equal of Heaven — now that's a title worthy of our streaks!"
                else -> listOf(
                    "Hah! $itemName fits the Monkey King like it was forged in the Dragon Palace!",
                    "Not bad at all — $itemName looks sharp up here on the Somersault Cloud!",
                    "Crimson, gold, and $itemName? Ready to cause a little math havoc!",
                    "Look at that shine — $itemName brings out my Fiery Golden Eyes!"
                )[Math.floorMod(nonce, 4)]
            }
            else -> listOf(
                "$itemName looks FAST!",
                "Whoa, $itemName gives me sprint energy!",
                "New gear, new personal best!"
            )[Math.floorMod(nonce, 3)]
        }
    }

    fun unlockWelcomeLine(mascotId: String): String = when (resolveVisibleMascotId(mascotId)) {
        "mascot_mochi" -> "\"Let's float through every combo!\""
        "mascot_kibo" -> "\"Precision precedes velocity.\""
        "mascot_bloop" -> "\"NEW CHALLENGER LOADED!! READY!\""
        "mascot_astro" -> "\"Gills glowing! Ready to make every run iconic~\" "
        "mascot_frost_queen" -> "Goggles down, Orbit. We’re cleared for takeoff!"
        "mascot_cinderella" -> "\"Constellations aligned, comets awake — every star in the sky is ours!\""
        "mascot_aurelia" -> "\"Watch the golden butterflies rise — a radiant new adventure awaits us!\""
        GameCatalog.RUNE_MASCOT_ID -> "I’m Rune. They’re a little braver than me."
        GameCatalog.REI_MASCOT_ID -> "I’m Rei. The little black hole is Dot."
        GameCatalog.VESPA_MASCOT_ID -> "I’m Vespa. Zip’s the one with the wings."
        GameCatalog.RIO_MASCOT_ID -> "I’m Rio. The little guy with the paint is Cap."
        GameCatalog.AKARI_MASCOT_ID -> "I’m Akari. Help me carry a wish home?"
        "mascot_wukong" -> "\"Ruyi Staff ready, Somersault Cloud beneath us — let's stir up some math havoc!\""
        else -> "\"Clock's ticking — let's fly!\""
    }
}
