package com.example.ui.screens

import com.example.data.model.GameCatalog

internal data class JournalPage(val level: Int, val keepsake: String, val story: String)

private fun tale(first: String, opening: String, second: String, middle: String, third: String, ending: String) =
    listOf(JournalPage(1, first, opening), JournalPage(4, second, middle), JournalPage(8, third, ending))

internal fun journalPages(id: String) = when (id) {
    "mascot_pip" -> tale(
        "Folded map", "Before the sprint, Rook drew a shortcut on the back of a receipt. He folded it into your pocket and winked.",
        "Brass compass", "Halfway through the race the needle spun in circles. Rook turned the map upside down. There was a second route in the folds.",
        "Finish ribbon", "The shortcut led to the last runner, lost behind the hill. You crossed the line together. Rook cut the ribbon into three equal pieces.")
    "mascot_mochi" -> tale(
        "Cloud puff", "Mochi saved a puff of cloud from your first combo. It squeaked when you pressed it.",
        "Rain bell", "On a quiet practice day the puff grew heavy. Mochi hung a bell beneath it and waited for the first drop.",
        "Rainbow bow", "Every tap rang a different note. When the rain stopped, Mochi tied the two ends of the rainbow around your wrist.")
    "mascot_kibo" -> tale(
        "Ink feather", "Kibo drew a row of dots on the library window. One vanished each time the clock struck.",
        "Glass lens", "Through Kibo’s lens you saw tiny wings. The dots were beetles, leaving in pairs to find the moon.",
        "Night atlas", "You plotted their paths. Kibo bound the pages and gave you the first copy, with a small blank space for tomorrow’s sky.")
    "mascot_astro" -> tale(
        "Glow pebble", "Lumi found a stone blinking at the bottom of a pool. Its light matched your heartbeat.",
        "Reef mirror", "You tilted a shell toward the stone. From the dark beyond the reef, a hundred pinpricks answered.",
        "Star coral", "The reef lit up all the way home. Lumi left one branch glowing in your window for the next traveler.")
    "mascot_bloop" -> tale(
        "Pixel key", "Byte sneezed a tiny blue key out of the score counter. A door appeared beneath the last zero.",
        "Glitch chip", "Behind the door was a pile of missed jumps. Byte plugged one into the cabinet and handed you the controls.",
        "Retry token", "You cleared the jump. The machine printed a token with two arrows on it. Byte has kept it beside the start button ever since.")
    GameCatalog.FROST_QUEEN_MASCOT_ID -> tale(
        "Owl feather", "Orbit dropped a feather on your doorstep. Freya was waiting outside with a spare moonboard.",
        "Aurora thread", "Above the lake a strand of green light snagged on the board. You and Freya followed it into the clouds.",
        "Moon prism", "The strand ended in a little prism of ice. Through it, every trail you rode together was still glowing.")
    GameCatalog.CINDERELLA_MASCOT_ID -> tale(
        "Silver needle", "Ella found a hole in the night sky. A thin beam of morning slipped through before midnight.",
        "Comet spool", "You held the loose end while Ella chased a comet around the moon. Together you wound a spool of warm light.",
        "Star quilt", "Ella stitched the sky closed except for one tiny square. Every evening you can see her wave through it.")
    GameCatalog.AURELIA_MASCOT_ID -> tale(
        "Sun seed", "Aurelia tucked a warm seed into the coldest corner of the garden. You marked the spot with a stone.",
        "Gold petal", "A single petal opened on the shortest day. When you leaned closer, it lifted off on golden wings.",
        "Solstice bloom", "The butterfly returned with a seed for every empty patch. By midsummer the whole path was bright enough to read by.")
    GameCatalog.WUKONG_MASCOT_ID -> tale(
        "Peach pit", "Wukong bet you a peach that he could race his shadow. The shadow finished exactly beside him.",
        "Cloud curl", "You suggested a rematch above the clouds. Halfway up, the shadow vanished. Wukong stopped to look for it.",
        "Sun medallion", "At sunset a giant shadow waved from the mountainside. Wukong split the last peach with you and called it a draw.")
    GameCatalog.REI_MASCOT_ID -> tale(
        "Orbit ring", "Rei bent a small orbit around his pillow. The alarm circled it once and disappeared.",
        "Quiet star", "You found the alarm sleeping beside a blue star. Rei asked you to let it rest for five more minutes.",
        "Pocket eclipse", "When the alarm woke, it made no sound. Rei had folded a tiny eclipse around the bell. He offered you the spare.")
    GameCatalog.VESPA_MASCOT_ID -> tale(
        "Track pass", "Zip stamped your pass twice. Vespa pointed to the empty seat beside her on the starting grid.",
        "Apex flag", "On the final corner you spotted a flag fluttering loose. Vespa slowed just enough for Zip to catch it.",
        "Victory patch", "Zip stitched the flag into three little patches. Yours still has a crooked line where he started his victory dance.")
    GameCatalog.RIO_MASCOT_ID -> tale(
        "Chalk wheel", "Rio rolled a chalk wheel across the rooftop. You drew a curve and Cap followed it with a brush.",
        "Neon drop", "By dusk the roof was covered in bright loops. From the street below you could only see a single glowing dot.",
        "Skyline print", "From the next tower the loops spelled your name. Cap pressed one painted paw onto a print for you to keep.")
    GameCatalog.AKARI_MASCOT_ID -> tale(
        "Cherry petal", "At dusk Akari caught a folded wish in her tails. The rain had washed away the name.",
        "Silk thread", "Inside was a drawing of two friends on opposite riverbanks. You tied the wish to a lantern with red silk.",
        "Wish lantern", "Two lights answered from the river. Akari smiled as the friends met on the bridge and handed you the lantern.")
    else -> emptyList()
}
