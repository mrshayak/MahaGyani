package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AppCopy
import com.example.ui.theme.MahaTheme

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MahaTheme.colors
    val resolvedBg = if (containerColor == Color.Unspecified) c.surface else containerColor
    val resolvedBorder = if (borderColor == Color.Unspecified) c.outline else borderColor
    val shape = RoundedCornerShape(20.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = resolvedBg,
            border = BorderStroke(1.dp, resolvedBorder),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = resolvedBg,
            border = BorderStroke(1.dp, resolvedBorder),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun RoyalGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null,
    testTag: String = "royal_button",
) {
    val c = MahaTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val gradient = Brush.linearGradient(colors = listOf(c.primaryDeep, c.primaryLight))
    val contentTint = if (c.isDark) c.textPrimary else Color.White
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = c.outline,
            contentColor = contentTint,
            disabledContentColor = c.textMuted,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .height(52.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    brush = if (enabled && !isLoading) gradient else Brush.linearGradient(
                        listOf(c.outline, c.outline),
                    ),
                    shape = shape,
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = contentTint,
                    strokeWidth = 2.5.dp,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = contentTint,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = contentTint,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun VviRepeatBadge(repeatCount: Long, modifier: Modifier = Modifier) {
    if (repeatCount < 2L) return
    val c = MahaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = c.saffronSoft,
        border = BorderStroke(1.dp, c.saffron.copy(alpha = 0.45f)),
    ) {
        Text(
            text = "\uD83D\uDD25 ${repeatCount}x Repeated",
            style = MaterialTheme.typography.labelSmall.copy(
                color = c.saffronText,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun VerifiedPill(modifier: Modifier = Modifier) {
    val c = MahaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = c.successTint,
        border = BorderStroke(1.dp, c.success.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Verified",
                tint = c.success,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Verified",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = c.success,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
fun MicroPill(
    text: String,
    modifier: Modifier = Modifier,
    bgColor: Color = Color.Unspecified,
    textColor: Color = Color.Unspecified,
) {
    val c = MahaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (bgColor == Color.Unspecified) c.primaryContainer else bgColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (textColor == Color.Unspecified) c.primary else textColor,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun LanguageTogglePill(
    isHindi: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
) {
    val c = MahaTheme.colors
    Surface(
        onClick = onToggle,
        modifier = modifier.testTag("lang_toggle_pill"),
        shape = RoundedCornerShape(50),
        color = if (onDark) Color.White.copy(alpha = 0.16f) else c.primaryContainer,
        border = BorderStroke(
            1.dp,
            if (onDark) Color.White.copy(alpha = 0.35f) else c.primary.copy(alpha = 0.25f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isHindi) "हिंदी / EN" else "EN / हिंदी",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (onDark) Color.White else c.primary,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EmptyStateBento(
    drawableRes: Int,
    title: String,
    subtitle: String,
    ctaText: String,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    BentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = drawableRes,
                contentDescription = title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            RoyalGradientButton(
                text = ctaText,
                onClick = onCtaClick,
                icon = Icons.Filled.AutoAwesome,
                testTag = "empty_state_cta",
            )
        }
    }
}

@Composable
fun CopyrightFooter(
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val c = MahaTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "v1.0.0 • © Lumopus — MahaGyani",
            style = MaterialTheme.typography.labelSmall.copy(
                color = c.textMuted,
                letterSpacing = 0.3.sp,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

enum class DockTab(val route: String) {
    HOME("home"),
    LIBRARY("library"),
    CREATE("create"),
    SQUAD("squad"),
    PROFILE("profile"),
}

@Composable
fun FloatingPillBottomDock(
    activeTab: DockTab,
    copy: AppCopy,
    onSelect: (DockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = MahaTheme.colors.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, MahaTheme.colors.outline),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockItem(
                    label = copy.navHome,
                    selected = activeTab == DockTab.HOME,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    onClick = { onSelect(DockTab.HOME) },
                    testTag = "dock_home",
                )
                DockItem(
                    label = copy.navLibrary,
                    selected = activeTab == DockTab.LIBRARY,
                    selectedIcon = Icons.Filled.MenuBook,
                    unselectedIcon = Icons.Outlined.MenuBook,
                    onClick = { onSelect(DockTab.LIBRARY) },
                    testTag = "dock_library",
                )
                DockItem(
                    label = copy.navCreate,
                    selected = activeTab == DockTab.CREATE,
                    selectedIcon = Icons.Filled.AddCircle,
                    unselectedIcon = Icons.Outlined.AddCircleOutline,
                    onClick = { onSelect(DockTab.CREATE) },
                    isCenterCta = true,
                    testTag = "dock_create",
                )
                DockItem(
                    label = copy.navSquad,
                    selected = activeTab == DockTab.SQUAD,
                    selectedIcon = Icons.Filled.Groups,
                    unselectedIcon = Icons.Outlined.Groups,
                    onClick = { onSelect(DockTab.SQUAD) },
                    testTag = "dock_squad",
                )
                DockItem(
                    label = copy.navProfile,
                    selected = activeTab == DockTab.PROFILE,
                    selectedIcon = Icons.Filled.Person,
                    unselectedIcon = Icons.Outlined.Person,
                    onClick = { onSelect(DockTab.PROFILE) },
                    testTag = "dock_profile",
                )
            }
        }
    }
}

@Composable
private fun DockItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    isCenterCta: Boolean = false,
) {
    val c = MahaTheme.colors
    val bgColor = when {
        isCenterCta && selected -> c.primary
        isCenterCta -> c.saffronSoft
        selected -> c.primaryContainer
        else -> Color.Transparent
    }
    val tint = when {
        isCenterCta && selected -> c.onPrimary
        isCenterCta -> c.saffronText
        selected -> c.primary
        else -> c.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = tint,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AvatarBadge(name: String, sizeDp: Int = 40, modifier: Modifier = Modifier) {
    val initials = name.trim().split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .map { it.first().uppercaseChar() }
        .joinToString("")
        .ifBlank { "M" }
    val c = MahaTheme.colors
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c.primaryDeep, c.primaryLight))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(
                color = Color.White,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
