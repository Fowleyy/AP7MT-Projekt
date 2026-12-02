package com.example.habitflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habitflow.data.local.HabitEntity
import com.example.habitflow.viewmodel.HabitViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val CalendarBackground = Color(0xFFF5F5EF)
private val CalendarGreen = Color(0xFF244A3A)
private val CalendarLightGreen = Color(0xFFE2EDE4)
private val CalendarMediumGreen = Color(0xFFB7D7BD)
private val CalendarText = Color(0xFF26352D)
private val CalendarGray = Color(0xFF7B847D)

@Composable
fun CalendarScreen(viewModel: HabitViewModel) {

    val habits by viewModel.habits.collectAsState()
    val completions by viewModel.completions.collectAsState()

    val today = LocalDate.now()

    var displayedMonth by remember {
        mutableStateOf(YearMonth.now())
    }

    var selectedDate by remember {
        mutableStateOf(today)
    }

    val habitsById = habits.associateBy { it.id }

    val completionCounts = completions
        .groupingBy { it.date }
        .eachCount()

    val monthlyCompletions = completions.filter {
        it.date.startsWith(displayedMonth.toString())
    }

    val monthlyActiveDays = monthlyCompletions
        .map { it.date }
        .distinct()
        .size

    val monthlyCompletionCount = monthlyCompletions.size

    val selectedCompletions = completions.filter {
        it.date == selectedDate.toString()
    }

    val monthNames = listOf(
        "leden",
        "únor",
        "březen",
        "duben",
        "květen",
        "červen",
        "červenec",
        "srpen",
        "září",
        "říjen",
        "listopad",
        "prosinec"
    )

    val monthName = monthNames[displayedMonth.monthValue - 1]

    val firstDayOffset =
        displayedMonth.atDay(1).dayOfWeek.value - 1

    val daysInMonth = displayedMonth.lengthOfMonth()

    val calendarDays = buildList<LocalDate?> {
        repeat(firstDayOffset) {
            add(null)
        }

        for (day in 1..daysInMonth) {
            add(displayedMonth.atDay(day))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CalendarBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp)
    ) {

        Text(
            text = "HABITFLOW",
            color = CalendarGreen,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Tvůj kalendář 📅",
            color = CalendarText,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "Prohlédni si historii svých návyků.",
            color = CalendarGray,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(25.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {

            Column(
                modifier = Modifier.padding(17.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    TextButton(
                        onClick = {
                            displayedMonth =
                                displayedMonth.minusMonths(1)

                            selectedDate =
                                displayedMonth.atDay(1)
                        }
                    ) {
                        Text(
                            text = "‹",
                            color = CalendarGreen,
                            fontSize = 28.sp
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = monthName,
                            color = CalendarText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = displayedMonth.year.toString(),
                            color = CalendarGray,
                            fontSize = 12.sp
                        )
                    }

                    TextButton(
                        onClick = {
                            displayedMonth =
                                displayedMonth.plusMonths(1)

                            selectedDate =
                                displayedMonth.atDay(1)
                        }
                    ) {
                        Text(
                            text = "›",
                            color = CalendarGreen,
                            fontSize = 28.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(15.dp))

                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        "Po", "Út", "St", "Čt",
                        "Pá", "So", "Ne"
                    ).forEach { day ->

                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            color = CalendarGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                calendarDays.chunked(7).forEach { week ->

                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        week.forEach { date ->

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.85f),
                                contentAlignment = Alignment.Center
                            ) {

                                if (date != null) {

                                    val count =
                                        completionCounts[date.toString()] ?: 0

                                    val isSelected =
                                        date == selectedDate

                                    val isToday =
                                        date == today

                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(2.dp)
                                            .background(
                                                color = when {
                                                    isSelected -> CalendarGreen
                                                    count >= 4 -> CalendarGreen
                                                    count >= 2 -> CalendarMediumGreen
                                                    count == 1 -> CalendarLightGreen
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.background(
                                                        Color.Transparent,
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                selectedDate = date
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {

                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            color = if (isSelected || count >= 4) {
                                                Color.White
                                            } else {
                                                CalendarText
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = if (
                                                isSelected || isToday
                                            ) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )

                                        if (count > 0) {
                                            Spacer(
                                                modifier = Modifier.height(3.dp)
                                            )

                                            Text(
                                                text = count.toString(),
                                                color = if (
                                                    isSelected || count >= 4
                                                ) {
                                                    Color.White
                                                } else {
                                                    CalendarGreen
                                                },
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        repeat(7 - week.size) {
                            Spacer(
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(15.dp))

                Text(
                    text = "Počet splněných návyků:",
                    color = CalendarGray,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(9.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    CalendarLightGreen,
                                    RoundedCornerShape(3.dp)
                                )
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            text = "1",
                            color = CalendarGray,
                            fontSize = 10.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    CalendarMediumGreen,
                                    RoundedCornerShape(3.dp)
                                )
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            text = "2–3",
                            color = CalendarGray,
                            fontSize = 10.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    CalendarGreen,
                                    RoundedCornerShape(3.dp)
                                )
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            text = "4+",
                            color = CalendarGray,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(1.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp)
            ) {
                Text(
                    text = "Souhrn měsíce",
                    color = CalendarText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(15.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "✅ $monthlyCompletionCount",
                            color = CalendarGreen,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Splnění celkem",
                            color = CalendarGray,
                            fontSize = 11.sp
                        )
                    }

                    Column {
                        Text(
                            text = "📅 $monthlyActiveDays",
                            color = CalendarGreen,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Aktivní dny",
                            color = CalendarGray,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = selectedDate.format(
                java.time.format.DateTimeFormatter.ofPattern(
                    "d. MMMM yyyy",
                    Locale.forLanguageTag("cs-CZ")
                )
            ),
            color = CalendarText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "${selectedCompletions.size} splněných návyků",
            color = CalendarGray,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedCompletions.isEmpty()) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Text(
                        text = "🌱",
                        fontSize = 30.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Žádné dokončené návyky",
                        color = CalendarText,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "V tento den zatím nemáš zaznamenané žádné splnění.",
                        color = CalendarGray,
                        fontSize = 12.sp
                    )
                }
            }

        } else {

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                selectedCompletions.forEach { completion ->

                    val habit: HabitEntity? =
                        habitsById[completion.habitId]

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Text(
                                text = habit?.emoji ?: "🎯",
                                fontSize = 25.sp
                            )

                            Spacer(modifier = Modifier.width(13.dp))

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = habit?.name
                                        ?: "Návyk již není dostupný",
                                    color = CalendarText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    text = "Dokončeno",
                                    color = CalendarGray,
                                    fontSize = 11.sp
                                )
                            }

                            Text(
                                text = "✓",
                                color = CalendarGreen,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedButton(
            onClick = {
                displayedMonth = YearMonth.now()
                selectedDate = LocalDate.now()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CalendarGreen)
        ) {
            Text(
                text = "Přejít na dnešek",
                color = CalendarGreen
            )
        }
    }
}