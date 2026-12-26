package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.ui.components.MascotAvatar2D
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

internal data class BannerLook(
    val name: String, val edition: String,
    val base: Color, val sky: Color, val accent: Color,
    val hat: String = "hat_none", val coat: String = "color_default", val fx: String = "fx_none",
    val portraitFirst: Boolean = false
)

internal fun bannerLook(id: String, dawn: Boolean): BannerLook {
    fun tone(light: Long, night: Long) = Color(if (dawn) light else night)
    return when (id) {
        GameCatalog.FROST_QUEEN_MASCOT_ID -> BannerLook(
            "Freya & Orbit", if (dawn) "Glacier Palace" else "Borealis Night",
            tone(0xffe6faff, 0xff071739), tone(0xff70bcee, 0xff413c9e), tone(0xff064d74, 0xff71fff0),
            "hat_frost_tiara", if (dawn) "color_default" else "color_aurora_emerald", "fx_borealis_flurry")
        GameCatalog.CINDERELLA_MASCOT_ID -> BannerLook(
            "Ella", if (dawn) "Glass Slipper" else "Midnight Ball",
            tone(0xfff6f2ff, 0xff181249), tone(0xffa9bdfb, 0xff664ebb), tone(0xff533d85, 0xffffdf9f),
            "hat_glass_tiara", fx = "fx_fairy_godmother", portraitFirst = true)
        GameCatalog.AURELIA_MASCOT_ID -> BannerLook(
            "Aurelia", if (dawn) "Sundrop Bloom" else "Lantern Night",
            tone(0xfffff2d8, 0xff390e35), tone(0xffffa552, 0xffb93b57), tone(0xff842d0b, 0xffffda7e),
            "hat_sun_diadem", fx = if (dawn) "fx_sundrop_bloom" else "fx_sky_lanterns")
        GameCatalog.WUKONG_MASCOT_ID -> BannerLook(
            "Wukong", if (dawn) "Huaguoshan" else "Heaven Havoc",
            tone(0xfff3edce, 0xff290f19), tone(0xff62b4a4, 0xffc33825), tone(0xff12534c, 0xffffcf65),
            "hat_phoenix_crown", fx = "fx_ruyi_orbit", portraitFirst = true)
        GameCatalog.RUNE_MASCOT_ID -> BannerLook(
            "Rune & the Wisps", if (dawn) "Rose Mist" else "Howling Moon",
            tone(0xfffff4f8, 0xff120d26), tone(0xfff4c5dc, 0xff593789), tone(0xff483577, 0xfff7ceff),
            "hat_dev_rune_moon", fx = "fx_dev_rune_dust")
        GameCatalog.REI_MASCOT_ID -> BannerLook(
            "Rei & Dot", if (dawn) "Daybreak" else "Event Horizon",
            tone(0xfff5ecff, 0xff0b0a25), tone(0xffb590ff, 0xff37329f), tone(0xff553094, 0xff7cffee),
            coat = if (dawn) "color_dev_rei_iris" else "color_default", fx = "fx_dev_rei_dust")
        GameCatalog.VESPA_MASCOT_ID -> BannerLook(
            "Vespa & Zip", if (dawn) "Mint Grand Prix" else "Night Circuit",
            tone(0xffd4fff3, 0xff1c0b2a), tone(0xff67d7b7, 0xffad175e), tone(0xff064f41, 0xffccff51),
            if (dawn) "hat_dev_vespa_halo" else "hat_dev_vespa_fins",
            if (dawn) "color_dev_vespa_iris" else "color_default",
            if (dawn) "fx_dev_vespa_flags" else "fx_dev_vespa_boost")
        GameCatalog.RIO_MASCOT_ID -> BannerLook(
            "Rio & Cap", if (dawn) "Sunrise Boardwalk" else "Neon Overpass",
            tone(0xffffedcf, 0xff091532), tone(0xffff9760, 0xff5134c8), tone(0xff793115, 0xff60f6ff),
            if (dawn) "hat_rio_crown" else "hat_rio_bolt",
            if (dawn) "color_rio_coral" else "color_default",
            if (dawn) "fx_rio_comets" else "fx_rio_equalizer")
        GameCatalog.AKARI_MASCOT_ID -> BannerLook(
            "Akari", if (dawn) "Sakura Dawn" else "Lantern Festival",
            tone(0xffffedf2, 0xff300f32), tone(0xffffa4b1, 0xff90314d), tone(0xff92224f, 0xffffc584),
            if (dawn) "hat_akari_sakura" else "hat_akari_moon",
            if (dawn) "color_akari_plum" else "color_default",
            if (dawn) "fx_akari_fireflies" else "fx_akari_lanterns", portraitFirst = true)
        else -> BannerLook(GameCatalog.getMascotById(id).name, "Limited edition",
            tone(0xffedffff, 0xff0a2045), tone(0xff65cad1, 0xff376585), tone(0xff174474, 0xffbafaf6))
    }
}

@Composable
internal fun LimitedBanner(
    id: String, dawn: Boolean, action: String, modifier: Modifier = Modifier,
    offer: String? = null, animated: Boolean = true, onClick: () -> Unit
) {
    val art = remember(id, dawn) { bannerLook(id, dawn) }
    val ink = if (dawn) Color(0xff141629) else Color.White
    val racing = id == GameCatalog.VESPA_MASCOT_ID || id == GameCatalog.RIO_MASCOT_ID
    val classic = id == GameCatalog.CINDERELLA_MASCOT_ID || id == GameCatalog.AURELIA_MASCOT_ID ||
        id == GameCatalog.AKARI_MASCOT_ID
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().testTag("limited_banner_" + id),
        shape = RoundedCornerShape(24.dp), color = art.base,
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(
            art.accent.copy(alpha = .62f), art.accent.copy(alpha = .12f), art.accent.copy(alpha = .52f))))) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = maxWidth
            val fontScale = LocalDensity.current.fontScale
            val narrow = cardWidth / fontScale < 272.dp
            val largeType = fontScale > 1.3f || narrow
            val compact = offer != null
            val tall = id == GameCatalog.AURELIA_MASCOT_ID || id == GameCatalog.CINDERELLA_MASCOT_ID ||
                id == GameCatalog.WUKONG_MASCOT_ID || id == GameCatalog.AKARI_MASCOT_ID
            val portraitLimit = when {
                compact && tall -> 116.dp
                compact -> 136.dp
                tall -> 144.dp
                else -> 162.dp
            }
            val avatar = (cardWidth * if (largeType) .39f else .46f).coerceAtMost(portraitLimit)
            val titleSize = when {
                compact -> 22
                narrow && art.name.length >= 9 -> 20
                art.name.length > 9 -> 24
                art.name.length > 7 -> 26
                else -> 32
            }
            Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 136.dp else 172.dp)) {
                Spacer(Modifier.matchParentSize().drawBehind { drawEdition(id, dawn, art) })
                Box(Modifier.align(if (art.portraitFirst) Alignment.CenterStart else Alignment.CenterEnd)
                    .width(cardWidth * .49f), contentAlignment = Alignment.Center) {
                    key(id) {
                        MascotAvatar2D(mascotId = id, size = avatar, animated = animated,
                            hatId = art.hat, colorId = art.coat, fxId = art.fx)
                    }
                }
                Column(Modifier.align(if (art.portraitFirst) Alignment.CenterEnd else Alignment.CenterStart)
                    .width(cardWidth * if (largeType) .59f else .55f)
                    .padding(horizontal = if (cardWidth < 330.dp) 12.dp else 18.dp, vertical = 16.dp),
                    horizontalAlignment = if (art.portraitFirst) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val alignment = if (art.portraitFirst) androidx.compose.ui.text.style.TextAlign.End
                        else androidx.compose.ui.text.style.TextAlign.Start
                    Text(art.edition, color = art.accent, textAlign = alignment, fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
                    Text(art.name, textAlign = alignment, color = ink, fontSize = titleSize.sp, lineHeight = (titleSize + 3).sp,
                        fontFamily = if (classic) FontFamily.Serif else BricolageFontFamily,
                        fontStyle = if (racing) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-.6).sp)
                    if (offer != null) Text(offer, textAlign = alignment, color = ink, fontSize = 12.sp, lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(if (compact) 1.dp else 9.dp))
                    Row(Modifier.background(art.accent, CircleShape).padding(horizontal = if (narrow) 10.dp else 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(action, color = art.base, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            lineHeight = 15.sp, modifier = Modifier.weight(1f, fill = false))
                        if (!narrow) Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(15.dp), tint = art.base)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LimitedShelf(roster: List<MascotDefinition>, dark: Boolean, open: () -> Unit) {
    if (roster.isEmpty()) return
    if (roster.size == 1) {
        LimitedBanner(roster.first().id, dawn = !dark, action = "Open Studio", onClick = open)
        return
    }
    val state = rememberPagerState { roster.size }
    val scope = rememberCoroutineScope()
    Column {
        HorizontalPager(state, key = { roster[it].id }, pageSpacing = 12.dp,
            modifier = Modifier.testTag("limited_shelf")) { page ->
            val id = roster[page].id
            LimitedBanner(id, dawn = !dark, action = "Open Studio",
                animated = page == state.currentPage && !state.isScrollInProgress, onClick = open)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { scope.launch {
                state.animateScrollToPage((state.currentPage + roster.size - 1) % roster.size)
            } }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Previous companion", Modifier.size(18.dp)) }
            repeat(roster.size) { page ->
                val selected = state.currentPage == page
                Spacer(Modifier.padding(3.dp).size(if (selected) 18.dp else 6.dp, 6.dp)
                    .background(if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = .23f), CircleShape))
            }
            IconButton(onClick = { scope.launch {
                state.animateScrollToPage((state.currentPage + 1) % roster.size)
            } }, modifier = Modifier.testTag("limited_next")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Next companion", Modifier.size(18.dp))
            }
        }
    }
}
