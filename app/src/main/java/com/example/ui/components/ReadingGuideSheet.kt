package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.CevsenBabContent
import com.example.data.CevsenClosingDua
import com.example.data.CevsenRepository
import com.example.data.ReadingGuideSlice
import com.example.data.ReadingPresetCatalog
import com.example.data.ReadingPresetKind
import com.example.data.local.CevsenReaderPreferences
import com.example.data.local.CevsenReaderSettings
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.LocalUiCustomization
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlin.math.absoluteValue

private val CevsenInkLight = Color(0xFF1A1714)
private val CevsenInkDark = Color(0xFFF3EEE6)
private val CevsenRefrainLight = Color(0xFFA82C2C)
private val CevsenRefrainDark = Color(0xFFE88686)

private const val ARABIC_BASMALA = "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيمِ"
private const val INLINE_SEP_ID = "cevsen_min_sep"

private sealed interface CevsenCardPage {
    data class Bab(val babNumber: Int, val isFirstBab: Boolean) : CevsenCardPage
    data object ClosingDua : CevsenCardPage
}

private fun toArabicIndicDigits(number: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return number.toString().map { ch ->
        if (ch in '0'..'9') arabicDigits[ch - '0'] else ch
    }.joinToString("")
}

/**
 * Minimalist geometric dot separator between Cevşen phrases.
 */
@Composable
private fun MinimalPhraseDot(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.22f
        drawCircle(color = color, radius = r, center = Offset(cx, cy))
    }
}

/**
 * Ultra-minimalist full-screen Cevşen-ül Kebir reader:
 * - Each Bâb (plus 100th-Bâb Closing Dua) is its own full-screen separate card inside a
 *   VerticalPager with a smooth GPU blur + depth scale + dissolve vertical swipe transition.
 * - Single clean computer Arabic font, paper textures + solid/pure black/custom backgrounds,
 *   "ب" text-mode switcher, and seamless feathered floating top bar & bottom Okudum pill.
 * - Also hosts the Kur'an-ı Kerim Mushaf layout guide.
 */
@Composable
fun ReadingGuideSheet(
    guide: ReadingGuideSlice,
    isCompletedForDate: Boolean,
    onMarkCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val custom = LocalUiCustomization.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isCevsen = guide.kind == ReadingPresetKind.CEVSEN

    val cevsenDataset = remember(guide.kind) {
        if (isCevsen) {
            runCatching { CevsenRepository.load(context) }.getOrNull()
        } else {
            null
        }
    }

    val babList = remember(guide.babNumbers, guide.startPart, guide.endPart) {
        if (guide.babNumbers.isNotEmpty()) {
            guide.babNumbers
        } else {
            (guide.startPart..guide.endPart).toList()
        }
    }
    val showClosingDua = isCevsen && (guide.includesClosingDua || 100 in babList) && cevsenDataset?.closingDua != null

    val cevsenPages = remember(babList, showClosingDua) {
        buildList<CevsenCardPage> {
            babList.forEachIndexed { idx, babNumber ->
                add(CevsenCardPage.Bab(babNumber = babNumber, isFirstBab = idx == 0))
            }
            if (showClosingDua) {
                add(CevsenCardPage.ClosingDua)
            }
        }
    }

    var settings by remember(extendedColors.isDark) {
        mutableStateOf(CevsenReaderPreferences.load(context, extendedColors.isDark))
    }
    fun updateSettings(next: CevsenReaderSettings) {
        settings = next
        CevsenReaderPreferences.save(context, next, extendedColors.isDark)
    }

    var showTextModesSheet by remember { mutableStateOf(false) }
    var showCustomizerSheet by remember { mutableStateOf(false) }

    // Single crisp digital computer Arabic font
    val computerArabicFont = FontFamily.Default

    val pageBaseColor = if (isCevsen) {
        Color(settings.effectiveBgColorLong().toInt())
    } else {
        extendedColors.canvasBackground
    }
    val isDarkPage = if (isCevsen) {
        pageBaseColor.luminance() < 0.42f
    } else {
        extendedColors.isDark
    }

    val pagePrimaryInk = if (isCevsen) {
        if (isDarkPage) CevsenInkDark else CevsenInkLight
    } else {
        extendedColors.primaryText
    }
    val pageMutedInk = pagePrimaryInk.copy(alpha = 0.56f)
    val pageRefrainColor = if (isDarkPage) CevsenRefrainDark else CevsenRefrainLight
    val topBarButtonBg = pagePrimaryInk.copy(alpha = if (isDarkPage) 0.11f else 0.065f)

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { cevsenPages.size.coerceAtLeast(1) }
    )
    var lastHapticPage by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState.settledPage) {
        if (isCevsen && pagerState.settledPage != lastHapticPage) {
            lastHapticPage = pagerState.settledPage
            OkudumHaptics.wheelTick(view)
        }
    }

    // Immediate swipe-through: once the user drags a short distance, immediately glide to the next/previous Bâb
    // without requiring them to lift their finger first.
    var isAutoAdvancing by remember { mutableStateOf(false) }
    LaunchedEffect(isCevsen, pagerState, cevsenPages.size) {
        if (!isCevsen || cevsenPages.size <= 1) return@LaunchedEffect
        snapshotFlow {
            Triple(
                pagerState.currentPage,
                pagerState.currentPageOffsetFraction,
                pagerState.isScrollInProgress
            )
        }.collect { (page, offset, inProgress) ->
            if (!inProgress || isAutoAdvancing) return@collect
            val targetPage = when {
                offset >= 0.085f && page < cevsenPages.lastIndex -> page + 1
                offset <= -0.085f && page > 0 -> page - 1
                else -> null
            } ?: return@collect

            isAutoAdvancing = true
            try {
                val stridePx = (pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing)
                    .coerceAtLeast(1)
                    .toFloat()
                val remainingPages = (targetPage - pagerState.currentPage) - pagerState.currentPageOffsetFraction
                val remainingPx = remainingPages * stridePx
                if (remainingPx.absoluteValue > 1f) {
                    pagerState.scroll(MutatePriority.PreventUserInput) {
                        var consumed = 0f
                        animate(
                            initialValue = 0f,
                            targetValue = remainingPx,
                            animationSpec = tween(durationMillis = 270, easing = FastOutSlowInEasing)
                        ) { value, _ ->
                            val delta = value - consumed
                            consumed += scrollBy(delta)
                        }
                    }
                }
                if (pagerState.currentPage != targetPage || pagerState.currentPageOffsetFraction.absoluteValue > 0.005f) {
                    pagerState.scrollToPage(targetPage)
                }
            } finally {
                isAutoAdvancing = false
            }
        }
    }

    val listState = rememberLazyListState()
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomCtaHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeightDp = if (topBarHeightPx > 0) with(density) { topBarHeightPx.toDp() } else 92.dp
    val bottomCtaHeightDp = if (!isCompletedForDate) {
        if (bottomCtaHeightPx > 0) with(density) { bottomCtaHeightPx.toDp() } else 96.dp
    } else {
        28.dp
    }

    // Reuse the user's progressive scroll fade/blur tuning from the calendar
    val extraFadeDp = (custom.safeScrollBlurLengthDp + 24f).coerceIn(22f, 84f)
    val extraFadePx = with(density) { extraFadeDp.dp.toPx() }
    val bottomFeatherExtraPx = with(density) { (custom.safeScrollBlurLengthDp + 34f).coerceIn(30f, 96f).dp.toPx() }

    val activeCevsenPage = cevsenPages.getOrNull(pagerState.currentPage)
    val topBarSubtitle = if (isCevsen) {
        val pageLabel = when (activeCevsenPage) {
            is CevsenCardPage.Bab -> stringResource(R.string.guide_bab_row_label, activeCevsenPage.babNumber)
            CevsenCardPage.ClosingDua -> stringResource(R.string.guide_closing_dua_title)
            null -> guide.detailSubtitle
        }
        if (cevsenPages.size > 1) {
            "$pageLabel · ${pagerState.currentPage + 1}/${cevsenPages.size}"
        } else {
            pageLabel
        }
    } else {
        guide.detailSubtitle
    }

    val featherMaskModifier = Modifier
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            if (size.height > 2f) {
                val topBarH = topBarHeightPx.toFloat().coerceAtLeast(0f)
                val topFadeEnd = (topBarH + extraFadePx * 0.55f).coerceAtMost(size.height * 0.35f)
                val t0 = ((topBarH * 0.35f) / size.height).coerceIn(0f, 0.35f)
                val t1 = ((topBarH * 0.85f) / size.height).coerceIn(t0, 0.38f)
                val t2 = (topFadeEnd / size.height).coerceIn(t1, 0.42f)

                if (!isCompletedForDate && bottomCtaHeightPx > 0) {
                    val botH = bottomCtaHeightPx.toFloat()
                    val botFadeStartY = (size.height - botH - bottomFeatherExtraPx)
                        .coerceAtLeast(size.height * 0.55f)
                    val botMidY = (size.height - botH * 0.82f)
                        .coerceIn(botFadeStartY, size.height)
                    val botEndY = (size.height - botH * 0.25f)
                        .coerceIn(botMidY, size.height)

                    val b0 = (botFadeStartY / size.height).coerceIn(t2, 1f)
                    val b1 = (botMidY / size.height).coerceIn(b0, 1f)
                    val b2 = (botEndY / size.height).coerceIn(b1, 1f)

                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            t0 to Color.Transparent,
                            t1 to Color.Black.copy(alpha = 0.52f),
                            t2 to Color.Black,
                            b0 to Color.Black,
                            b1 to Color.Black.copy(alpha = 0.38f),
                            b2 to Color.Transparent,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                } else {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            t0 to Color.Transparent,
                            t1 to Color.Black.copy(alpha = 0.52f),
                            t2 to Color.Black,
                            1f to Color.Black
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBaseColor)
                .testTag("reading_guide_sheet")
        ) {
            if (isCevsen && settings.backgroundStyle.drawableRes != null) {
                Image(
                    painter = painterResource(id = settings.backgroundStyle.drawableRes!!),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isCevsen) {
                // ================= FULL-SCREEN SEPARATE BÂB CARDS WITH VERTICAL BLUR-FADE SWIPE =================
                val responsiveFling = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(1),
                    snapPositionalThreshold = 0.20f
                )
                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    pageSpacing = 12.dp,
                    flingBehavior = responsiveFling,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("cevsen_bab_pager")
                ) { pageIndex ->
                    val page = cevsenPages.getOrNull(pageIndex) ?: return@VerticalPager
                    val pageOffset = pagerState.getOffsetDistanceInPages(pageIndex)
                    val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1f)
                    val maxBlurPx = with(density) { 20.dp.toPx() }
                    val cardOutlineColor = pagePrimaryInk.copy(
                        alpha = (absOffset * if (isDarkPage) 0.16f else 0.10f).coerceIn(0f, 0.18f)
                    )
                    val cardTint = pagePrimaryInk.copy(
                        alpha = (absOffset * if (isDarkPage) 0.04f else 0.025f).coerceIn(0f, 0.05f)
                    )
                    val cardCorner = (absOffset * 28f).dp

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val scale = 1f - absOffset * 0.065f
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - absOffset * 0.56f).coerceIn(0.24f, 1f)
                                translationY = -pageOffset * size.height * 0.05f
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val blurPx = absOffset * maxBlurPx
                                    renderEffect = if (blurPx > 0.6f) {
                                        BlurEffect(blurPx, blurPx, TileMode.Decal)
                                    } else {
                                        null
                                    }
                                }
                            }
                            .clip(RoundedCornerShape(cardCorner))
                            .background(cardTint)
                            .border(
                                width = if (absOffset > 0.02f) 1.dp else 0.dp,
                                color = cardOutlineColor,
                                shape = RoundedCornerShape(cardCorner)
                            )
                            .then(featherMaskModifier),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 660.dp)
                                .verticalScroll(scrollState)
                                .padding(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = topBarHeightDp + 14.dp,
                                    bottom = bottomCtaHeightDp + 34.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (page) {
                                is CevsenCardPage.Bab -> {
                                    if (page.isFirstBab) {
                                        CevsenBasmalaHeader(
                                            primaryInk = pagePrimaryInk,
                                            mutedInk = pageMutedInk,
                                            arabicFontFamily = computerArabicFont,
                                            showArabic = settings.showArabic,
                                            showTranslit = settings.showTranslit,
                                            fontScale = settings.fontScale
                                        )
                                    }
                                    val babContent = cevsenDataset?.babsByNumber?.get(page.babNumber)
                                    CevsenBabCardContent(
                                        babNumber = page.babNumber,
                                        content = babContent,
                                        primaryInk = pagePrimaryInk,
                                        refrainColor = pageRefrainColor,
                                        arabicFontFamily = computerArabicFont,
                                        showArabic = settings.showArabic,
                                        showTranslit = settings.showTranslit,
                                        showMeaning = settings.showMeaning,
                                        fontScale = settings.fontScale
                                    )
                                }

                                CevsenCardPage.ClosingDua -> {
                                    val closingDua = cevsenDataset?.closingDua
                                    if (closingDua != null) {
                                        CevsenClosingDuaSection(
                                            dua = closingDua,
                                            primaryInk = pagePrimaryInk,
                                            refrainColor = pageRefrainColor,
                                            arabicFontFamily = computerArabicFont,
                                            showArabic = settings.showArabic,
                                            showTranslit = settings.showTranslit,
                                            showMeaning = settings.showMeaning,
                                            fontScale = settings.fontScale
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ================= KUR'AN MUSHAF GUIDE =================
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 660.dp)
                            .then(featherMaskModifier),
                        contentPadding = PaddingValues(
                            start = 22.dp,
                            end = 22.dp,
                            top = topBarHeightDp + 10.dp,
                            bottom = bottomCtaHeightDp + 26.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "quran_header_card") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(30.dp))
                                    .background(extendedColors.cardSurface)
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = guide.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = extendedColors.onCardMutedText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = guide.assignmentHeadline,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 28.sp
                                    ),
                                    color = extendedColors.onCardPrimaryText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = guide.detailSubtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = extendedColors.onCardMutedText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (guide.mushafPageRange != null) {
                            item(key = "quran_pages") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(extendedColors.cardSurface)
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.guide_mushaf_pages_label),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.onCardMutedText
                                    )
                                    Text(
                                        text = guide.mushafPageRange,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.onCardPrimaryText
                                    )
                                }
                            }
                        }

                        if (guide.surahSummary != null) {
                            item(key = "quran_surah") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(extendedColors.cardSurface)
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.guide_surah_range_label),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.onCardMutedText
                                    )
                                    Text(
                                        text = guide.surahSummary,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.onCardPrimaryText
                                    )
                                }
                            }
                        }

                        if (guide.hizbBreakdown.isNotEmpty()) {
                            item(key = "quran_hizb_header") {
                                Text(
                                    text = stringResource(R.string.guide_hizb_breakdown_header),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = extendedColors.mutedText,
                                    modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                                )
                            }

                            items(items = guide.hizbBreakdown, key = { it }) { hizbLine ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(extendedColors.cardSurface)
                                        .padding(horizontal = 20.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = hizbLine,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.onCardPrimaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ================= MINIMALIST FLOATING TOP BAR (NO BOX / NO DIVIDER LINE) =================
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(5f)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .onGloballyPositioned { coords ->
                        topBarHeightPx = coords.size.height
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val backCd = stringResource(R.string.cd_back_to_list)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(topBarButtonBg)
                        .clickable(role = Role.Button) {
                            OkudumHaptics.softTap(view)
                            onDismiss()
                        }
                        .semantics { contentDescription = backCd }
                        .testTag("reading_guide_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = pagePrimaryInk,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = guide.assignmentHeadline,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = pagePrimaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = topBarSubtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = pageMutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isCevsen) {
                    val textModesCd = stringResource(R.string.cd_cevsen_text_modes)
                    val hasExtraTextActive = settings.showTranslit || settings.showMeaning
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(topBarButtonBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                showTextModesSheet = true
                            }
                            .semantics { contentDescription = textModesCd }
                            .testTag("cevsen_text_modes_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ب",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = computerArabicFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 21.sp,
                                lineHeight = 24.sp
                            ),
                            color = pagePrimaryInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(y = (-1).dp)
                        )
                        if (hasExtraTextActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(extendedColors.completedGreen)
                            )
                        }
                    }

                    val customizeCd = stringResource(R.string.cd_cevsen_customize)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(topBarButtonBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                showCustomizerSheet = true
                            }
                            .semantics { contentDescription = customizeCd }
                            .testTag("cevsen_customizer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = pagePrimaryInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // ================= FLOATING BOTTOM OKUDUM PILL (NO BACKGROUND BAR, SEAMLESS DISSOLVE) =================
            if (!isCompletedForDate) {
                val monoBtnBg = if (isDarkPage) Color.White else Color(0xFF15120F)
                val monoBtnInk = if (isDarkPage) Color(0xFF15120F) else Color.White
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(5f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .onGloballyPositioned { coords ->
                            bottomCtaHeightPx = coords.size.height
                        }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 320.dp)
                            .height(54.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = if (isDarkPage) 0.34f else 0.14f),
                                spotColor = Color.Black.copy(alpha = if (isDarkPage) 0.40f else 0.18f)
                            )
                            .clip(CircleShape)
                            .background(monoBtnBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.calendarArrivalLock(view)
                                onMarkCompleted()
                                onDismiss()
                            }
                            .testTag("guide_mark_okudum_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.guide_mark_okudum_done),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp
                            ),
                            color = monoBtnInk
                        )
                    }
                }
            }
        }
    }

    if (showTextModesSheet && isCevsen) {
        CevsenTextModesSheet(
            settings = settings,
            onUpdate = ::updateSettings,
            onDismiss = { showTextModesSheet = false }
        )
    }

    if (showCustomizerSheet && isCevsen) {
        CevsenCustomizerSheet(
            settings = settings,
            appIsDark = extendedColors.isDark,
            onUpdate = ::updateSettings,
            onDismiss = { showCustomizerSheet = false }
        )
    }
}

@Composable
private fun CevsenBasmalaHeader(
    primaryInk: Color,
    mutedInk: Color,
    arabicFontFamily: FontFamily,
    showArabic: Boolean,
    showTranslit: Boolean,
    fontScale: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showArabic) {
            val basmalaSize = 23f * fontScale
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = ARABIC_BASMALA,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = arabicFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = basmalaSize.sp,
                        lineHeight = (basmalaSize * 1.85f).sp
                    ),
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (showTranslit || !showArabic) {
            Text(
                text = ReadingPresetCatalog.CEVSEN_OPENING_BASMALA,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (14.5f * fontScale).sp
                ),
                color = if (showArabic) mutedInk else primaryInk,
                textAlign = TextAlign.Center
            )
        }
    }
}

private val ARABIC_DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")

private data class ParsedCevsenPhrases(
    val introLine: String?,
    val invocations: List<String>
)

private fun splitArabicOpeningPrefix(rawPhrases: List<String>): ParsedCevsenPhrases {
    val clean = rawPhrases.map { it.trim() }.filter { it.isNotBlank() }
    if (clean.isEmpty()) return ParsedCevsenPhrases(null, emptyList())
    if (clean.size == 11) {
        return ParsedCevsenPhrases(introLine = clean.first(), invocations = clean.drop(1))
    }
    val first = clean.first()
    val yaIdx = first.indexOf(" يَا ")
    if (yaIdx > 0 && !first.startsWith("يَا")) {
        val intro = first.substring(0, yaIdx).trim()
        val firstName = first.substring(yaIdx + 1).trim()
        return ParsedCevsenPhrases(
            introLine = intro,
            invocations = listOf(firstName) + clean.drop(1)
        )
    }
    return ParsedCevsenPhrases(introLine = null, invocations = clean)
}

private fun splitLatinOpeningPrefix(rawPhrases: List<String>): ParsedCevsenPhrases {
    val clean = rawPhrases.map { it.trim() }.filter { it.isNotBlank() }
    if (clean.isEmpty()) return ParsedCevsenPhrases(null, emptyList())
    if (clean.size == 11) {
        return ParsedCevsenPhrases(introLine = clean.first(), invocations = clean.drop(1))
    }
    return ParsedCevsenPhrases(introLine = null, invocations = clean)
}

private fun arabicBaseCharCount(text: String): Int =
    ARABIC_DIACRITICS_REGEX.replace(text, "").trim().length

/**
 * Arranges Cevşen invocations into balanced 3-column (short), 2-column (medium), or 1-column (long)
 * rows using live Compose TextMeasurer single-line verification so a multi-column row NEVER wraps
 * an individual phrase onto 2 lines just to force more columns.
 */
@Composable
private fun CevsenStructuredPhraseGrid(
    introLine: String?,
    phrases: List<String>,
    baseTextStyle: TextStyle,
    textColor: Color,
    dotColor: Color,
    isRtl: Boolean,
    fontScale: Float,
    modifier: Modifier = Modifier
) {
    if (phrases.isEmpty() && introLine.isNullOrBlank()) return

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val dotSizeDp = (10f * fontScale.coerceIn(0.85f, 1.25f)).dp

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val dotSlotPx = with(density) { dotSizeDp.roundToPx() }
        val safetyPx = with(density) { 4.dp.roundToPx() }

        // Strict single-line verification against the exact cell width Compose weight(1f) allocates.
        // If 3-per-row would split any phrase onto 2 lines -> drop cleanly to 2-per-row.
        // If 2-per-row would split any phrase onto 2 lines -> drop cleanly to 1-per-row.
        val layoutPlan = remember(phrases, availableWidthPx, baseTextStyle, dotSlotPx, safetyPx) {
            fun fitsSingleLine(phrase: String, maxCellWidthPx: Int): Boolean {
                if (maxCellWidthPx <= 0) return false
                val measured = textMeasurer.measure(
                    text = phrase,
                    style = baseTextStyle,
                    constraints = Constraints(maxWidth = maxCellWidthPx)
                )
                return measured.lineCount == 1 && !measured.didOverflowWidth
            }

            val cell3Px = ((availableWidthPx - dotSlotPx * 2) / 3) - safetyPx
            val cell2Px = ((availableWidthPx - dotSlotPx) / 2) - safetyPx

            val canUse3Cols = phrases.size >= 3 && phrases.chunked(3).all { row ->
                when (row.size) {
                    3 -> row.all { fitsSingleLine(it, cell3Px) }
                    2 -> row.all { fitsSingleLine(it, cell2Px) }
                    else -> true // trailing solo phrase (e.g. 10th item) gets full width
                }
            }

            val canUse2Cols = !canUse3Cols && phrases.size >= 2 && phrases.chunked(2).all { row ->
                if (row.size == 2) row.all { fitsSingleLine(it, cell2Px) } else true
            }

            val resolvedCols = when {
                canUse3Cols -> 3
                canUse2Cols -> 2
                else -> 1
            }

            val rows = if (resolvedCols == 1) {
                phrases.map { listOf(it) }
            } else {
                phrases.chunked(resolvedCols)
            }

            Pair(rows, resolvedCols)
        }

        val (rows, resolvedCols) = layoutPlan
        val rowSpacingDp = when (resolvedCols) {
            3 -> (11f * fontScale.coerceIn(0.85f, 1.35f)).dp
            2 -> (10f * fontScale.coerceIn(0.85f, 1.35f)).dp
            else -> (9f * fontScale.coerceIn(0.85f, 1.35f)).dp
        }
        val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(rowSpacingDp)
            ) {
                if (!introLine.isNullOrBlank()) {
                    Text(
                        text = introLine,
                        style = baseTextStyle,
                        color = textColor.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    )
                }

                rows.forEach { rowItems ->
                    if (rowItems.size == 1) {
                        Text(
                            text = rowItems.first(),
                            style = baseTextStyle,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            rowItems.forEachIndexed { idx, item ->
                                Text(
                                    text = item,
                                    style = baseTextStyle,
                                    color = textColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                if (idx < rowItems.lastIndex) {
                                    Box(
                                        modifier = Modifier.size(dotSizeDp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        MinimalPhraseDot(color = dotColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CevsenBabCardContent(
    babNumber: Int,
    content: CevsenBabContent?,
    primaryInk: Color,
    refrainColor: Color,
    arabicFontFamily: FontFamily,
    showArabic: Boolean,
    showTranslit: Boolean,
    showMeaning: Boolean,
    fontScale: Float
) {
    val mutedInk = primaryInk.copy(alpha = 0.62f)
    val sepColor = primaryInk.copy(alpha = 0.28f)
    val dividerColor = primaryInk.copy(alpha = 0.09f)

    val arabicSizeSp = 22.5f * fontScale
    val refrainSizeSp = 20f * fontScale

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("guide_bab_row_$babNumber"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimalist centered Bâb label — no checkmarks, pure reading focus
        Text(
            text = stringResource(R.string.guide_bab_row_label, babNumber),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 0.8.sp
            ),
            color = mutedInk,
            textAlign = TextAlign.Center
        )

        if (content != null) {
            // ================= 1. ARABIC SMART 3 / 2 / 1 COLUMN INVOCATION GRID =================
            if (showArabic && content.arabic.isNotEmpty()) {
                val parsedArabic = remember(content.arabic) {
                    splitArabicOpeningPrefix(content.arabic)
                }
                CevsenStructuredPhraseGrid(
                    introLine = parsedArabic.introLine,
                    phrases = parsedArabic.invocations,
                    baseTextStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = arabicFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = arabicSizeSp.sp,
                        lineHeight = (arabicSizeSp * 1.72f).sp
                    ),
                    textColor = primaryInk,
                    dotColor = sepColor,
                    isRtl = true,
                    fontScale = fontScale
                )

                if (content.refrain.arabic.isNotBlank()) {
                    val babNumArabic = remember(babNumber) { toArabicIndicDigits(babNumber) }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            text = "${content.refrain.arabic.trim()}  ﴿$babNumArabic﴾",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = arabicFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = refrainSizeSp.sp,
                                lineHeight = (refrainSizeSp * 1.80f).sp
                            ),
                            color = refrainColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                    }
                }
            }

            // ================= 2. TURKISH TRANSLITERATION (OKUNUŞ) =================
            if (showTranslit && content.transliteration.isNotEmpty()) {
                if (showArabic) {
                    HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
                }

                val parsedTranslit = remember(content.transliteration) {
                    splitLatinOpeningPrefix(content.transliteration)
                }
                CevsenStructuredPhraseGrid(
                    introLine = parsedTranslit.introLine,
                    phrases = parsedTranslit.invocations,
                    baseTextStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (14.5f * fontScale).sp,
                        lineHeight = (22f * fontScale).sp
                    ),
                    textColor = if (showArabic) mutedInk else primaryInk,
                    dotColor = sepColor,
                    isRtl = false,
                    fontScale = fontScale
                )

                if (content.refrain.transliteration.isNotBlank()) {
                    Text(
                        text = content.refrain.transliteration.trim(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (13.5f * fontScale).sp,
                            lineHeight = (20f * fontScale).sp
                        ),
                        color = refrainColor.copy(alpha = 0.90f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ================= 3. TURKISH MEANING (MEAL) =================
            if (showMeaning && content.meaning.isNotEmpty()) {
                if (showArabic || showTranslit) {
                    HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
                }

                val parsedMeaning = remember(content.meaning) {
                    splitLatinOpeningPrefix(content.meaning)
                }
                CevsenStructuredPhraseGrid(
                    introLine = parsedMeaning.introLine,
                    phrases = parsedMeaning.invocations,
                    baseTextStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = (13.5f * fontScale).sp,
                        lineHeight = (20.5f * fontScale).sp
                    ),
                    textColor = mutedInk,
                    dotColor = sepColor,
                    isRtl = false,
                    fontScale = fontScale
                )

                if (content.refrain.meaning.isNotBlank()) {
                    Text(
                        text = content.refrain.meaning.trim(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = (12.5f * fontScale).sp,
                            lineHeight = (18f * fontScale).sp
                        ),
                        color = refrainColor.copy(alpha = 0.84f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CevsenClosingDuaSection(
    dua: CevsenClosingDua,
    primaryInk: Color,
    refrainColor: Color,
    arabicFontFamily: FontFamily,
    showArabic: Boolean,
    showTranslit: Boolean,
    showMeaning: Boolean,
    fontScale: Float
) {
    val mutedInk = primaryInk.copy(alpha = 0.62f)
    val sepColor = primaryInk.copy(alpha = 0.28f)
    val dividerColor = primaryInk.copy(alpha = 0.09f)
    val duaArabicSizeSp = 21.5f * fontScale
    val dotSizeSp = (13f * fontScale).sp

    val inlineDot = remember(sepColor, fontScale) {
        mapOf(
            INLINE_SEP_ID to InlineTextContent(
                placeholder = Placeholder(
                    width = dotSizeSp,
                    height = dotSizeSp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                MinimalPhraseDot(color = sepColor)
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("guide_closing_dua_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.guide_closing_dua_badge),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = refrainColor
            )
            Text(
                text = stringResource(R.string.guide_closing_dua_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                ),
                color = primaryInk,
                textAlign = TextAlign.Center
            )
        }

        if (showArabic && dua.arabic.isNotEmpty()) {
            val arabicDuaParagraph = remember(dua.arabic) {
                buildAnnotatedString {
                    val clean = dua.arabic.map { it.trim() }.filter { it.isNotBlank() }
                    clean.forEachIndexed { idx, stanza ->
                        append(stanza)
                        if (idx < clean.lastIndex) {
                            append("  ")
                            appendInlineContent(INLINE_SEP_ID, " · ")
                            append("  ")
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = arabicDuaParagraph,
                    inlineContent = inlineDot,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = arabicFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = duaArabicSizeSp.sp,
                        lineHeight = (duaArabicSizeSp * 1.92f).sp
                    ),
                    color = primaryInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (showTranslit && dua.transliteration.isNotEmpty()) {
            if (showArabic) {
                HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
            }
            val translitDuaParagraph = remember(dua.transliteration) {
                buildAnnotatedString {
                    val clean = dua.transliteration.map { it.trim() }.filter { it.isNotBlank() }
                    clean.forEachIndexed { idx, stanza ->
                        append(stanza)
                        if (idx < clean.lastIndex) {
                            append("  ")
                            appendInlineContent(INLINE_SEP_ID, " · ")
                            append("  ")
                        }
                    }
                }
            }
            Text(
                text = translitDuaParagraph,
                inlineContent = inlineDot,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (14.5f * fontScale).sp,
                    lineHeight = (24f * fontScale).sp
                ),
                color = if (showArabic) mutedInk else primaryInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showMeaning && dua.meaning.isNotEmpty()) {
            if (showArabic || showTranslit) {
                HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
            }
            val meaningDuaParagraph = remember(dua.meaning) {
                buildAnnotatedString {
                    val clean = dua.meaning.map { it.trim() }.filter { it.isNotBlank() }
                    clean.forEachIndexed { idx, stanza ->
                        append(stanza)
                        if (idx < clean.lastIndex) {
                            append("  ")
                            appendInlineContent(INLINE_SEP_ID, " · ")
                            append("  ")
                        }
                    }
                }
            }
            Text(
                text = meaningDuaParagraph,
                inlineContent = inlineDot,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = (13.5f * fontScale).sp,
                    lineHeight = (22f * fontScale).sp
                ),
                color = mutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
