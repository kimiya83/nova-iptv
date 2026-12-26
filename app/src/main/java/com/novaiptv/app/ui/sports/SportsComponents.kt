package com.novaiptv.app.ui.sports

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.SportsScore
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.PlayerBackend

internal enum class SportsNavSection(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val tag: String
) {
    OVERVIEW(R.string.sports_ui_nav_overview, Icons.Outlined.Home, "sports_nav_overview"),
    CHANNELS(R.string.sports_ui_nav_channels, Icons.Outlined.LiveTv, "sports_nav_channels"),
    FAVORITES(R.string.sports_ui_nav_favorites, Icons.Outlined.StarOutline, "sports_nav_favorites"),
    RECENT(R.string.sports_ui_nav_recent, Icons.Outlined.History, "sports_nav_recent"),
    SCHEDULE(R.string.sports_ui_nav_schedule, Icons.Outlined.CalendarMonth, "sports_nav_schedule"),
    MATCHES(R.string.sports_ui_nav_matches, Icons.Outlined.EmojiEvents, "sports_nav_matches"),
    ONLINE(R.string.sports_ui_nav_online, Icons.Outlined.SportsScore, "sports_nav_online")
}

@DrawableRes
internal fun sportsCategoryDrawable(category: SportsCategory): Int = when (category) {
    SportsCategory.FOOTBALL -> R.drawable.img_sports_football
    SportsCategory.BASKETBALL -> R.drawable.img_sports_basketball
    SportsCategory.TENNIS -> R.drawable.img_sports_tennis
    SportsCategory.OTHER, SportsCategory.ALL -> R.drawable.img_sports_arena
}

@StringRes
internal fun sportsCategoryLabelRes(category: SportsCategory): Int = when (category) {
    SportsCategory.ALL -> R.string.sports_ui_cat_all
    SportsCategory.FOOTBALL -> R.string.sports_ui_cat_football
    SportsCategory.BASKETBALL -> R.string.sports_ui_cat_basketball
    SportsCategory.TENNIS -> R.string.sports_ui_cat_tennis
    SportsCategory.OTHER -> R.string.sports_ui_cat_other
}

/** نوار کناری اختصاصی Sports — سازگار با RTL فارسی و LTR انگلیسی. */
@Composable
internal fun SportsSidebar(
    activeSection: SportsNavSection,
    selectedCategory: SportsCategory,
    categorySummaries: List<SportsCategorySummary>,
    totalChannels: Int,
    favoritesCount: Int,
    recentCount: Int,
    manageMode: Boolean = false,
    selectedCategoryIds: List<String> = emptyList(),
    onSelectSection: (SportsNavSection) -> Unit,
    onSelectCategory: (SportsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .width(204.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .background(SportsPalette.BgSidebar)
            .border(1.dp, SportsPalette.BorderSubtle, RoundedCornerShape(18.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        SportsNavSection.entries.forEach { section ->
            val count = when (section) {
                SportsNavSection.CHANNELS -> totalChannels
                SportsNavSection.FAVORITES -> favoritesCount
                SportsNavSection.RECENT -> recentCount
                else -> null
            }
            SportsSidebarItem(
                icon = section.icon,
                label = stringResource(section.labelRes),
                badge = count?.takeIf { it > 0 }?.let { LocaleFormatter.formatNumber(context, it) },
                selected = activeSection == section,
                testTag = section.tag,
                onClick = { onSelectSection(section) }
            )
        }

        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SportsPalette.BorderSubtle)
        )
        Spacer(Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.sports_ui_section_categories),
            color = SportsPalette.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
        )

        categorySummaries.forEach { summary ->
            val isActive = activeSection == SportsNavSection.CHANNELS && selectedCategory == summary.category
            val selIndex = selectedCategoryIds.indexOf(summary.category.id)
            SportsSidebarCategoryItem(
                label = stringResource(sportsCategoryLabelRes(summary.category)),
                count = LocaleFormatter.formatNumber(context, summary.channels.size),
                selected = isActive,
                manageMode = manageMode,
                checked = selIndex >= 0,
                orderNumber = if (selIndex >= 0) selIndex + 1 else null,
                testTag = "sports_sidebar_cat_${summary.category.id}",
                onClick = { onSelectCategory(summary.category) }
            )
        }
    }
}

@Composable
private fun SportsSidebarItem(
    icon: ImageVector,
    label: String,
    badge: String?,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                selected = selected,
                unfocusedContainer = if (selected) SportsPalette.OceanBlue.copy(alpha = 0.28f) else Color.Transparent,
                unfocusedBorder = if (selected) SportsPalette.BorderSelected else Color.Transparent,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.02f,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) SportsPalette.Turquoise else SportsPalette.TextSecondary,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = if (selected) SportsPalette.TextPrimary else SportsPalette.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Text(
                text = badge,
                color = if (selected) SportsPalette.TurquoiseSoft else SportsPalette.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SportsSidebarCategoryItem(
    label: String,
    count: String,
    selected: Boolean,
    manageMode: Boolean = false,
    checked: Boolean = false,
    orderNumber: Int? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                selected = selected || (manageMode && checked),
                unfocusedContainer = if (selected || (manageMode && checked)) SportsPalette.OceanBlue.copy(alpha = 0.24f) else Color.Transparent,
                unfocusedBorder = if (selected || (manageMode && checked)) SportsPalette.BorderSelected else Color.Transparent,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.02f,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        if (manageMode) {
            SportsSelectionCheckbox(checked = checked, orderNumber = orderNumber)
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) SportsPalette.Turquoise else SportsPalette.OceanBlue)
            )
        }
        Text(
            text = label,
            color = if (selected) SportsPalette.TextPrimary else SportsPalette.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count,
            color = SportsPalette.TextMuted,
            fontSize = 11.sp
        )
    }
}

/** دکمه هدر کوچک با حداقل ناحیهٔ لمسی استاندارد ۴۸dp. */
@Composable
internal fun SportsHeaderButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    focusRequester: FocusRequester? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                unfocusedContainer = SportsPalette.Surface.copy(alpha = 0.9f),
                unfocusedBorder = SportsPalette.BorderSubtle,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.03f,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = SportsPalette.TurquoiseSoft,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = SportsPalette.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** بنر ورود صفحهٔ Sports با تصویر استادیوم، گرادیان تیره و آمار کلیدی. */
@Composable
internal fun SportsHeroBanner(
    totalChannels: Int,
    liveNowCount: Int,
    categoryCount: Int,
    onOpenChannels: () -> Unit,
    onOpenScores: () -> Unit
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val heroPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sports_hero)
    } else null

    val scrimColors = if (isRtl) {
        listOf(SportsPalette.HeroScrimEnd, SportsPalette.HeroScrimMid, SportsPalette.HeroScrimStart)
    } else {
        listOf(SportsPalette.HeroScrimStart, SportsPalette.HeroScrimMid, SportsPalette.HeroScrimEnd)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SportsPalette.BgNavy)
            .border(1.dp, SportsPalette.BorderSubtle, RoundedCornerShape(20.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_sports_hero,
            contentDescription = stringResource(R.string.sports_ui_title),
            placeholder = heroPainter,
            error = heroPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(scrimColors))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC040810))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.sports_ui_title),
                    color = SportsPalette.Turquoise,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.sports_ui_subtitle),
                    color = SportsPalette.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SportsMetricPill(
                    value = LocaleFormatter.formatNumber(context, totalChannels),
                    label = stringResource(R.string.sports_metric_channels),
                    accent = SportsPalette.TurquoiseSoft,
                    onClick = onOpenChannels,
                    testTag = "sports_metric_channels"
                )
                SportsMetricPill(
                    value = LocaleFormatter.formatNumber(context, liveNowCount),
                    label = stringResource(R.string.sports_ui_metric_live),
                    accent = if (liveNowCount > 0) SportsPalette.LiveGreen else SportsPalette.TextSecondary,
                    onClick = onOpenScores,
                    testTag = "sports_metric_live"
                )
                SportsMetricPill(
                    value = LocaleFormatter.formatNumber(context, categoryCount),
                    label = stringResource(R.string.sports_ui_metric_categories),
                    accent = SportsPalette.TurquoiseSoft,
                    onClick = onOpenChannels,
                    testTag = "sports_metric_categories"
                )
            }
        }
    }
}

@Composable
private fun SportsMetricPill(
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainer = Color(0xCC060E1A),
                unfocusedBorder = SportsPalette.BorderSubtle,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.03f,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = SportsPalette.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

/** کارت بزرگ و مدرن دسته‌بندی ورزشی با تصویر اختصاصی. */
@Composable
internal fun SportsCategoryCard(
    summary: SportsCategorySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    manageMode: Boolean = false,
    checked: Boolean = false,
    selectionOrder: Int? = null,
    isHidden: Boolean = false,
    engineBadge: PlayerBackend? = null
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val drawableRes = sportsCategoryDrawable(summary.category)
    val title = stringResource(sportsCategoryLabelRes(summary.category))
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null

    Box(
        modifier = modifier
            .aspectRatio(1.45f)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                selected = manageMode && checked,
                unfocusedContainer = SportsPalette.Surface,
                unfocusedBorder = if (manageMode && checked) SportsPalette.Turquoise else SportsPalette.BorderSubtle,
                focusedBorderWidth = 2.dp,
                scaleOnFocus = 1.04f,
                onClick = onClick
            )
            .testTag("sports_category_card_${summary.category.id}")
    ) {
        AsyncImage(
            model = drawableRes,
            contentDescription = title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SportsPalette.CardBottomScrim)
        )
        if (manageMode || engineBadge != null || isHidden) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (manageMode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xAA040810))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        SportsSelectionCheckbox(checked = checked, orderNumber = selectionOrder)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isHidden) {
                        Text(
                            text = stringResource(R.string.sports_mgr_tag_hidden),
                            color = SportsPalette.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xCC040810))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    if (engineBadge != null) {
                        SportsEngineBadge(backend = engineBadge)
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = SportsPalette.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.channels_count,
                    LocaleFormatter.formatNumber(context, summary.channels.size)
                ),
                color = SportsPalette.TurquoiseSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/** کارت افقی جمع‌وجور برای نمایش کانال‌های ورزشی، محبوب‌ها و اخیراً تماشا شده. */
@Composable
internal fun SportsChannelShelfCard(
    channel: Channel,
    isLive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    manageMode: Boolean = false,
    checked: Boolean = false,
    selectionOrder: Int? = null,
    engineBadge: PlayerBackend? = null,
    engineInherited: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    val quality = remember(channel.name, channel.variants) {
        SportsCategoryClassifier.qualityBadgeFor(channel)
    }

    Column(
        modifier = modifier
            .width(196.dp)
            .heightIn(min = 104.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                selected = manageMode && checked,
                unfocusedContainer = SportsPalette.Surface,
                unfocusedBorder = if (manageMode && checked) SportsPalette.Turquoise else SportsPalette.BorderSubtle,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.035f,
                onClick = onClick
            )
            .padding(12.dp)
            .testTag("sports_shelf_channel_${channel.name}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (manageMode) {
                    SportsSelectionCheckbox(checked = checked, orderNumber = selectionOrder)
                }
                SportsChannelLogo(channel = channel, size = 38.dp)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFavorite) {
                    Text("★", color = SportsPalette.FavoriteGold, fontSize = 12.sp)
                }
                if (isLive) SportsLiveBadge()
                if (quality != null) SportsQualityBadge(quality)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = channel.name,
                color = SportsPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (channel.group.isNotBlank()) {
                    Text(
                        text = channel.group,
                        color = SportsPalette.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (engineBadge != null) {
                    SportsEngineBadge(backend = engineBadge, inherited = engineInherited)
                }
            }
        }
    }
}

/** ردیف کانال در لیست اصلی Sports با لوگو، نشان کیفیت و نشان سبز LIVE هنگام پخش زنده. */
@Composable
internal fun SportsChannelRow(
    channel: Channel,
    subtitle: String?,
    isLive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    manageMode: Boolean = false,
    checked: Boolean = false,
    selectionOrder: Int? = null,
    isHidden: Boolean = false,
    engineBadge: PlayerBackend? = null,
    engineInherited: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(13.dp)
    val quality = remember(channel.name, channel.variants) {
        SportsCategoryClassifier.qualityBadgeFor(channel)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = shape,
                selected = manageMode && checked,
                unfocusedContainer = SportsPalette.Surface,
                unfocusedBorder = if (manageMode && checked) SportsPalette.Turquoise else SportsPalette.BorderSubtle,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.015f,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("sports_channel_row_${channel.name}")
    ) {
        if (manageMode) {
            SportsSelectionCheckbox(checked = checked, orderNumber = selectionOrder)
        }
        SportsChannelLogo(channel = channel, size = 44.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = channel.name,
                color = SportsPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = if (isLive) SportsPalette.TurquoiseSoft else SportsPalette.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isHidden) {
                Text(
                    text = stringResource(R.string.sports_mgr_tag_hidden),
                    color = SportsPalette.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x28FFFFFF))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            if (engineBadge != null) {
                SportsEngineBadge(backend = engineBadge, inherited = engineInherited)
            }
            if (isFavorite) {
                Text("★", color = SportsPalette.FavoriteGold, fontSize = 14.sp)
            }
            if (isLive) SportsLiveBadge()
            if (quality != null) SportsQualityBadge(quality)
        }
    }
}

@Composable
internal fun SportsChannelLogo(channel: Channel, size: Dp = 44.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(SportsPalette.SurfaceElevated)
            .border(1.dp, SportsPalette.BorderSubtle, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (channel.logo.isNotBlank()) {
            AsyncImage(
                model = channel.logo,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        } else {
            Text(
                text = channel.name.trim().take(2).uppercase(),
                color = SportsPalette.TurquoiseSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun SportsQualityBadge(label: String) {
    val isUltra = label == "4K" || label == "FHD"
    Text(
        text = label,
        color = if (isUltra) SportsPalette.TurquoiseSoft else SportsPalette.TextSecondary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isUltra) SportsPalette.OceanBlue.copy(alpha = 0.45f)
                else Color(0x22FFFFFF)
            )
            .border(
                width = 1.dp,
                color = if (isUltra) SportsPalette.Turquoise.copy(alpha = 0.35f)
                else SportsPalette.BorderSubtle,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** نشان کوچک و سبز LIVE — فقط هنگام پخش زندهٔ واقعی نمایش داده می‌شود. */
@Composable
internal fun SportsLiveBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SportsPalette.LiveGreenBg)
            .border(1.dp, SportsPalette.LiveGreenBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(SportsPalette.LiveGreen)
        )
        Text(
            text = stringResource(R.string.sports_ui_live_pill),
            color = SportsPalette.LiveGreen,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun SportsSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = SportsPalette.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            val interaction = remember { MutableInteractionSource() }
            Text(
                text = actionLabel,
                color = SportsPalette.TurquoiseSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .sportsFocusCard(
                        interactionSource = interaction,
                        shape = RoundedCornerShape(50),
                        unfocusedContainer = Color.Transparent,
                        unfocusedBorder = Color.Transparent,
                        focusedBorderWidth = 1.dp,
                        scaleOnFocus = 1.03f,
                        onClick = onAction
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
internal fun SportsLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = SportsPalette.Turquoise,
            strokeWidth = 3.dp,
            modifier = Modifier.size(34.dp)
        )
    }
}

@Composable
internal fun SportsMessage(text: String, isError: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isError) SportsPalette.Error else SportsPalette.TextSecondary,
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
    }
}
