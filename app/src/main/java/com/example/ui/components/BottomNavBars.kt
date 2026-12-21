package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AdminTab
import com.example.ui.StudentTab
import com.example.ui.TeacherTab
import com.example.ui.theme.*

@Composable
fun StudentBottomBar(
    currentTab: StudentTab,
    onTabSelected: (StudentTab) -> Unit,
    modifier: Modifier = Modifier,
    pendingTasksCount: Int = 0
) {
    val isHomeBar = currentTab == StudentTab.HOME
    val studentTabs = listOf(
        StudentTabItem(StudentTab.HOME, "Home", Icons.Rounded.Home),
        StudentTabItem(StudentTab.EXAMS, "Exam", Icons.Rounded.AssignmentTurnedIn),
        StudentTabItem(StudentTab.NOVA_AI, "AI Nova", Icons.Rounded.AutoAwesome),
        StudentTabItem(StudentTab.PRACTICE, "Speak", Icons.Rounded.Mic),
        StudentTabItem(StudentTab.GAMES, "Games", Icons.Rounded.SportsEsports),
        StudentTabItem(StudentTab.LEADERBOARD, "Rank", Icons.Rounded.EmojiEvents),
        StudentTabItem(StudentTab.PROFILE, "Profile", Icons.Rounded.Person)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("student_bottom_bar")
    ) {
        Surface(
            color = if (isHomeBar) Color.Transparent else Color(0xFFFFFFFF).copy(alpha = 0.96f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(
                width = 1.6.dp,
                color = if (isHomeBar) Color(0xFFE9D5FF).copy(alpha = 0.85f) else PastelTokens.CardBorderStrong
            ),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .then(
                    if (isHomeBar) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF7B3DF5),
                                    Color(0xFF8B3BFF),
                                    Color(0xFF6D28D9)
                                )
                            )
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                studentTabs.forEach { item ->
                    val isSelected = currentTab == item.tab
                    val isNova = item.tab == StudentTab.NOVA_AI

                    if (isHomeBar) {
                        // Vibrant purple bar mode (matches Home screenshot)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onTabSelected(item.tab) }
                                .background(
                                    if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .padding(vertical = 5.dp)
                                .testTag("student_tab_${item.tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (isNova && !isSelected) PastelTokens.SunnyGold else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (item.tab == StudentTab.EXAMS && pendingTasksCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 3.dp, y = (-2).dp)
                                            .clip(CircleShape)
                                            .background(PastelTokens.SoftRed)
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                fontFamily = BodyFontFamily,
                                fontSize = 9.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        // Frosted white bar with raised glowing purple circle on active tab (matches Screenshots 2–7)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onTabSelected(item.tab) }
                                .testTag("student_tab_${item.tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Column(
                                    modifier = Modifier
                                        .size(width = 52.dp, height = 52.dp)
                                        .clip(CircleShape)
                                        .background(PastelTokens.PrimaryPurpleVerticalGrad)
                                        .border(1.6.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (isNova) PastelTokens.SunnyGold else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = item.label,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = Color(0xFF4C229E),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (item.tab == StudentTab.EXAMS && pendingTasksCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 3.dp, y = (-2).dp)
                                                    .clip(CircleShape)
                                                    .background(PastelTokens.SoftRed)
                                                    .border(1.dp, Color.White, CircleShape)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.label,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PastelTokens.DeepIndigoText,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class StudentTabItem(
    val tab: StudentTab,
    val label: String,
    val icon: ImageVector
)

data class TeacherTabItem(
    val tab: TeacherTab,
    val label: String,
    val icon: ImageVector
)

@Composable
fun TeacherBottomBar(
    currentTab: TeacherTab,
    onTabSelected: (TeacherTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val teacherTabs = listOf(
        TeacherTabItem(TeacherTab.DASHBOARD, "Overview", Icons.Rounded.BarChart),
        TeacherTabItem(TeacherTab.STUDENTS, "Students", Icons.Rounded.People),
        TeacherTabItem(TeacherTab.GAMES, "Games", Icons.Rounded.SportsEsports),
        TeacherTabItem(TeacherTab.SPEAKING_REVIEW, "Review", Icons.Rounded.Mic),
        TeacherTabItem(TeacherTab.EXAMS, "Exams", Icons.Rounded.Quiz)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("teacher_bottom_bar")
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.96f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.6.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                teacherTabs.forEach { item ->
                    val isSelected = currentTab == item.tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onTabSelected(item.tab) }
                            .testTag("teacher_tab_${item.tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Column(
                                modifier = Modifier
                                    .size(width = 58.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(PastelTokens.PrimaryPurpleVerticalGrad)
                                    .border(1.6.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(26.dp)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = item.label,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = Color(0xFF4C229E),
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.DeepIndigoText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

data class AdminTabItem(
    val tab: AdminTab,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AdminBottomBar(
    currentTab: AdminTab,
    onTabSelected: (AdminTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val adminTabs = listOf(
        AdminTabItem(AdminTab.DASHBOARD, "Overview", Icons.Rounded.Home),
        AdminTabItem(AdminTab.STUDENTS, "Students", Icons.Rounded.School),
        AdminTabItem(AdminTab.GAMES, "Games", Icons.Rounded.SportsEsports),
        AdminTabItem(AdminTab.TEACHERS, "Faculty", Icons.Rounded.RecordVoiceOver),
        AdminTabItem(AdminTab.CURRICULUM, "Courses", Icons.Rounded.MenuBook)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("admin_bottom_bar")
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.96f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.6.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                adminTabs.forEach { item ->
                    val isSelected = currentTab == item.tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onTabSelected(item.tab) }
                            .testTag("admin_tab_${item.tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Column(
                                modifier = Modifier
                                    .size(width = 58.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(PastelTokens.PrimaryPurpleVerticalGrad)
                                    .border(1.6.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(26.dp)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = item.label,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = Color(0xFF4C229E),
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PastelTokens.DeepIndigoText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
