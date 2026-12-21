package com.example.ui.screens.student

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SpeakingPrompt
import com.example.data.model.SpeakingWeek
import com.example.ui.MainViewModel
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.PastelGlassCard
import com.example.ui.theme.PastelTokens

private data class TopicCardVisualStyle(
    val outerRing: Color,
    val innerTop: Color,
    val innerBottom: Color,
    val shadowColor: Color,
    val waveTint: Color,
    val icon: ImageVector
)

private fun resolveTopicCardStyle(
    topic: SpeakingPrompt,
    index: Int,
    isFluencyBooster: Boolean
): TopicCardVisualStyle {
    val haystack = "${topic.title} ${topic.category}".lowercase()
    val semanticIcon = when {
        haystack.contains("food") ||
            haystack.contains("drink") ||
            haystack.contains("meal") ||
            haystack.contains("restaurant") ||
            haystack.contains("cook") -> Icons.Rounded.Restaurant
        haystack.contains("weather") ||
            haystack.contains("season") ||
            haystack.contains("climate") ||
            haystack.contains("rain") ||
            haystack.contains("sun") -> Icons.Rounded.WbSunny
        haystack.contains("travel") ||
            haystack.contains("trip") ||
            haystack.contains("airport") ||
            haystack.contains("holiday") ||
            haystack.contains("vacation") -> Icons.Rounded.Flight
        haystack.contains("morning") ||
            haystack.contains("routine") ||
            haystack.contains("daily") ||
            haystack.contains("hobby") ||
            haystack.contains("friend") ||
            haystack.contains("chat") ||
            haystack.contains("conversation") -> Icons.Rounded.ChatBubble
        haystack.contains("business") ||
            haystack.contains("career") ||
            haystack.contains("professional") ||
            haystack.contains("job") ||
            haystack.contains("interview") ||
            haystack.contains("work") -> Icons.Rounded.BusinessCenter
        haystack.contains("college") ||
            haystack.contains("academic") ||
            haystack.contains("school") ||
            haystack.contains("study") -> Icons.Rounded.School
        isFluencyBooster -> Icons.Rounded.ChatBubble
        else -> Icons.AutoMirrored.Rounded.MenuBook
    }

    return when (index % 4) {
        0 -> TopicCardVisualStyle(
            outerRing = Color(0xFF38A9FF),
            innerTop = Color(0xFF42B8FF),
            innerBottom = Color(0xFF0A66EE),
            shadowColor = Color(0xFF2188FF),
            waveTint = Color(0xFFE7DAFF).copy(alpha = 0.55f),
            icon = semanticIcon
        )
        1 -> TopicCardVisualStyle(
            outerRing = Color(0xFFAF6BFF),
            innerTop = Color(0xFFBE7CFF),
            innerBottom = Color(0xFF7B2EF0),
            shadowColor = Color(0xFF8B3BFF),
            waveTint = Color(0xFFEBD9FF).copy(alpha = 0.65f),
            icon = semanticIcon
        )
        2 -> TopicCardVisualStyle(
            outerRing = Color(0xFFFFB13A),
            innerTop = Color(0xFFFFB533),
            innerBottom = Color(0xFFFF6D0C),
            shadowColor = Color(0xFFFF8818),
            waveTint = Color(0xFFF3DCF8).copy(alpha = 0.55f),
            icon = semanticIcon
        )
        else -> TopicCardVisualStyle(
            outerRing = Color(0xFF2DD89C),
            innerTop = Color(0xFF35E3A4),
            innerBottom = Color(0xFF04A66F),
            shadowColor = Color(0xFF10B981),
            waveTint = Color(0xFFE6DCFF).copy(alpha = 0.58f),
            icon = semanticIcon
        )
    }
}

/**
 * ConversationTopicsRoadmapScreen
 *
 * Bright pastel-lavender Speak page matching the user's reference screenshot:
 * - Full-bleed edge-to-edge illustrated girl banner with purple SECTION pill, bold Speak title,
 *   and purple microphone subtitle row.
 * - Glossy week selector pills with circular count badges (+ Random shortcut).
 * - Spacious rounded frosted white topic cards with glossy 3D bubble icons, sweeping right
 *   lavender wave, and glossy purple chevron circle with white arrow.
 * - Floating glowing "Nova AI" pill anchored at the bottom-right directly above the bottom nav bar.
 */
@Composable
fun ConversationTopicsRoadmapScreen(
    viewModel: MainViewModel,
    onTopicSelected: (SpeakingPrompt) -> Unit,
    onOpenCoachDirectly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prompts by viewModel.speakingPrompts.collectAsState()
    val weeks by viewModel.speakingWeeks.collectAsState()

    var selectedWeekNumber by rememberSaveable { mutableIntStateOf(1) }
    LaunchedEffect(weeks) {
        if (weeks.isNotEmpty() && weeks.none { it.weekNumber == selectedWeekNumber }) {
            selectedWeekNumber = weeks.first().weekNumber
        }
    }

    val activeWeek = remember(weeks, selectedWeekNumber) {
        weeks.firstOrNull { it.weekNumber == selectedWeekNumber }
            ?: weeks.firstOrNull()
            ?: SpeakingWeek(weekNumber = 1, title = "Week 1")
    }
    val weekPrompts = remember(prompts, activeWeek) {
        prompts.filter { it.weekNumber == activeWeek.weekNumber }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("conversation_topics_roadmap_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) {
                Spacer(Modifier.height(6.dp))

                // 1. Full-Bleed Illustrated Hero Section Banner Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(30.dp),
                            ambientColor = Color(0xFF9333EA).copy(alpha = 0.24f),
                            spotColor = Color(0xFF9333EA).copy(alpha = 0.24f)
                        )
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFBF7FF), Color(0xFFF2E2FF))
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.96f), Color(0xFFE0C8FF))
                            ),
                            shape = RoundedCornerShape(30.dp)
                        )
                        .testTag("roadmap_section_card")
                ) {
                    // Full-width 16:9 illustration anchored right so girl, headphones, mic & stars stay intact
                    Image(
                        painter = painterResource(id = R.drawable.speak_banner_girl_1797765847755),
                        contentDescription = "Speak English Banner",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.CenterEnd,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Very gentle pastel veil only behind left text column so illustration shines brightly
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xFFFAF6FF).copy(alpha = 0.72f),
                                    0.38f to Color(0xFFF7EEFF).copy(alpha = 0.48f),
                                    0.58f to Color.Transparent
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.56f)
                            .padding(start = 18.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Glossy purple SECTION pill
                        Box(
                            modifier = Modifier
                                .shadow(
                                    elevation = 6.dp,
                                    shape = RoundedCornerShape(50),
                                    ambientColor = Color(0xFF7C3AED).copy(alpha = 0.45f),
                                    spotColor = Color(0xFF7C3AED).copy(alpha = 0.45f)
                                )
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFA855F7), Color(0xFF6B21E8))
                                    )
                                )
                                .border(1.4.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = activeWeek.sectionLabel.ifBlank { "SECTION ${activeWeek.weekNumber}" },
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                letterSpacing = 0.7.sp
                            )
                        }

                        Text(
                            text = "Speak",
                            fontFamily = DisplayFontFamily,
                            fontSize = 35.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PastelTokens.DeepIndigoText,
                            letterSpacing = (-0.8).sp
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = activeWeek.subtitle.ifBlank { "Tap any topic to practice English speaking..." },
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF3E2672),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2. Glossy Week Selector Pills Row
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp)
                        .testTag("student_week_selector_row"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val displayedWeeks = if (weeks.isNotEmpty()) weeks else listOf(SpeakingWeek(weekNumber = 1, title = "Week 1"))
                    displayedWeeks.forEach { wk ->
                        val isSelected = wk.weekNumber == activeWeek.weekNumber
                        val countInWeek = prompts.count { it.weekNumber == wk.weekNumber }
                        Box(
                            modifier = Modifier
                                .shadow(
                                    elevation = if (isSelected) 9.dp else 4.dp,
                                    shape = RoundedCornerShape(50),
                                    ambientColor = if (isSelected) Color(0xFF7C3AED).copy(alpha = 0.45f) else PastelTokens.ShadowViolet,
                                    spotColor = if (isSelected) Color(0xFF7C3AED).copy(alpha = 0.45f) else PastelTokens.ShadowViolet
                                )
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) {
                                        Brush.verticalGradient(listOf(Color(0xFFA95EFF), Color(0xFF6B21E8)))
                                    } else {
                                        Brush.verticalGradient(listOf(Color.White, Color(0xFFF6EEFF)))
                                    }
                                )
                                .border(
                                    width = 1.6.dp,
                                    color = if (isSelected) Color(0xFFE7CCFF) else Color(0xFFE3D4FF),
                                    shape = RoundedCornerShape(50)
                                )
                                .defaultMinSize(minHeight = 44.dp)
                                .clickable { selectedWeekNumber = wk.weekNumber }
                                .padding(start = 15.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                                .testTag("student_week_chip_${wk.weekNumber}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = wk.title,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else PastelTokens.DeepIndigoText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.28f)
                                            else Color(0xFFE5DAFF)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$countInWeek",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) Color.White else PastelTokens.RoyalPurple,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Random Topic Shortcut Pill
                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = 4.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = PastelTokens.ShadowViolet,
                                spotColor = PastelTokens.ShadowViolet
                            )
                            .clip(RoundedCornerShape(50))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFFF0F7), Color(0xFFFFDCEE))))
                            .border(1.4.dp, Color(0xFFF9B8DA), RoundedCornerShape(50))
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable {
                                val randomTopic = viewModel.selectRandomConversationTopic()
                                if (randomTopic != null) onTopicSelected(randomTopic)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text("🎲", fontSize = 13.sp)
                            Text(
                                text = "Random",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 3. Vertical List of Glossy Pastel Frosted Topic Cards
                if (weekPrompts.isEmpty()) {
                    PastelGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("🚀", fontSize = 28.sp)
                            Text(
                                text = "Topics Coming Soon for ${activeWeek.title}",
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = "Your teacher hasn't published topics to this week yet.",
                                fontSize = 12.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 78.dp),
                        verticalArrangement = Arrangement.spacedBy(13.dp)
                    ) {
                        itemsIndexed(
                            weekPrompts,
                            key = { _, item -> "${item.id}_${item.title}_${item.question}" }
                        ) { index, topic ->
                            RoadmapTopicGlassCard(
                                topic = topic,
                                index = index,
                                onCardClick = {
                                    onTopicSelected(topic)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 4. Floating "Nova AI" Pill anchored cleanly at bottom-right above bottom nav bar
        FloatingNovaAiPillButton(
            onClick = onOpenCoachDirectly,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 12.dp)
        )
    }
}

@Composable
private fun RoadmapTopicGlassCard(
    topic: SpeakingPrompt,
    index: Int,
    onCardClick: () -> Unit
) {
    val isFluencyBooster = index % 2 == 1 && index > 0
    val prefix = if (isFluencyBooster) "Fluency Booster:" else "Learn:"
    val style = resolveTopicCardStyle(topic, index, isFluencyBooster)
    val cardShape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 92.dp)
            .shadow(
                elevation = 8.dp,
                shape = cardShape,
                ambientColor = Color(0xFF9333EA).copy(alpha = 0.14f),
                spotColor = Color(0xFF9333EA).copy(alpha = 0.14f)
            )
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFFFFFF), Color(0xFFFAF5FF), Color(0xFFF3E6FF))
                )
            )
            .border(
                width = 1.8.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White, Color(0xFFE2D0FF))
                ),
                shape = cardShape
            )
            .clickable { onCardClick() }
    ) {
        // Subtle sweeping translucent lavender wave on right side of card
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val wave = Path().apply {
                moveTo(w * 0.56f, h)
                cubicTo(w * 0.68f, h * 0.66f, w * 0.80f, h * 0.44f, w, h * 0.08f)
                lineTo(w, h)
                close()
            }
            drawPath(path = wave, color = style.waveTint)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Large Glossy 3D Bubble Circle Icon Badge matching screenshot
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = style.shadowColor.copy(alpha = 0.5f),
                        spotColor = style.shadowColor.copy(alpha = 0.5f)
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(style.innerTop, style.innerBottom)
                        )
                    )
                    .border(2.2.dp, style.outerRing.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Glossy top specular sheen
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .offset(y = (-12).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.36f), Color.Transparent)
                            )
                        )
                )
                // Inner soft ring highlight
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                    )
                }
                Icon(
                    imageVector = style.icon,
                    contentDescription = topic.title,
                    tint = Color.White,
                    modifier = Modifier.size(29.dp)
                )
            }

            // Topic Title & Level
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "$prefix ${topic.title}",
                    fontFamily = DisplayFontFamily,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.5.sp
                )
                Text(
                    text = "• ${topic.difficultyLevel.ifBlank { topic.category }}",
                    fontFamily = BodyFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4F3885),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Soft Glowing Lavender-Purple Chevron Circle with crisp WHITE arrow
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .shadow(
                        elevation = 5.dp,
                        shape = CircleShape,
                        ambientColor = Color(0xFF8B3BFF).copy(alpha = 0.35f),
                        spotColor = Color(0xFF8B3BFF).copy(alpha = 0.35f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFC29BFF), Color(0xFF9159FF))
                        )
                    )
                    .border(1.4.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open ${topic.title}",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

/**
 * Sleek glowing "✨ Nova AI" floating pill button at bottom-right.
 */
@Composable
fun FloatingCoachAvatar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingNovaAiPillButton(onClick = onClick, modifier = modifier)
}

@Composable
private fun FloatingNovaAiPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "coach_glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(
            width = 2.dp,
            color = Color(0xFFE7CCFF).copy(alpha = glowAlpha)
        ),
        shadowElevation = 12.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(50),
                ambientColor = Color(0xFF7C3AED),
                spotColor = Color(0xFF7C3AED)
            )
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .testTag("floating_coach_avatar")
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFA855F7),
                            Color(0xFF7E22CE),
                            Color(0xFF6B21E8)
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Nova AI Coach",
                tint = Color(0xFFFDE047),
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "Nova AI",
                fontFamily = DisplayFontFamily,
                color = Color.White,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
