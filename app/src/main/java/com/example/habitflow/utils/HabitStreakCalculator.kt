package com.example.habitflow.utils

import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

data class HabitStreak(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalCompletions: Int
)

object HabitStreakCalculator {

    fun calculate(
        repeatType: String,
        completionDates: List<String>,
        today: LocalDate = LocalDate.now()
    ): HabitStreak {

        val dates = completionDates
            .mapNotNull { date ->
                try {
                    LocalDate.parse(date)
                } catch (e: Exception) {
                    null
                }
            }
            .distinct()
            .sorted()

        val totalCompletions = dates.size

        if (repeatType == "ONCE" || dates.isEmpty()) {
            return HabitStreak(
                currentStreak = 0,
                longestStreak = 0,
                totalCompletions = totalCompletions
            )
        }

        return when (repeatType) {
            "DAILY" -> calculateDaily(dates, today)
            "WEEKLY" -> calculateWeekly(dates, today)
            else -> HabitStreak(0, 0, totalCompletions)
        }
    }

    private fun calculateDaily(
        dates: List<LocalDate>,
        today: LocalDate
    ): HabitStreak {

        val completedDays = dates.toSet()

        val currentStreak = calculateCurrentStreak(
            completedDays = completedDays,
            startingDate = if (today in completedDays) {
                today
            } else {
                today.minusDays(1)
            },
            intervalDays = 1
        )

        val longestStreak = calculateLongestStreak(
            completedDays = completedDays,
            intervalDays = 1
        )

        return HabitStreak(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalCompletions = dates.size
        )
    }

    private fun calculateWeekly(
        dates: List<LocalDate>,
        today: LocalDate
    ): HabitStreak {

        val completedWeeks = dates
            .map { date ->
                date.with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
                )
            }
            .toSet()

        val currentWeek = today.with(
            TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        )

        val startingWeek = if (currentWeek in completedWeeks) {
            currentWeek
        } else {
            currentWeek.minusWeeks(1)
        }

        val currentStreak = calculateCurrentStreak(
            completedDays = completedWeeks,
            startingDate = startingWeek,
            intervalDays = 7
        )

        val longestStreak = calculateLongestStreak(
            completedDays = completedWeeks,
            intervalDays = 7
        )

        return HabitStreak(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalCompletions = dates.size
        )
    }

    private fun calculateCurrentStreak(
        completedDays: Set<LocalDate>,
        startingDate: LocalDate,
        intervalDays: Long
    ): Int {

        var streak = 0
        var date = startingDate

        while (date in completedDays) {
            streak++
            date = date.minusDays(intervalDays)
        }

        return streak
    }

    private fun calculateLongestStreak(
        completedDays: Set<LocalDate>,
        intervalDays: Long
    ): Int {

        if (completedDays.isEmpty()) return 0

        val sortedDates = completedDays.sorted()

        var longestStreak = 1
        var currentStreak = 1

        for (i in 1 until sortedDates.size) {
            val difference = java.time.temporal.ChronoUnit.DAYS.between(
                sortedDates[i - 1],
                sortedDates[i]
            )

            if (difference == intervalDays) {
                currentStreak++
            } else {
                currentStreak = 1
            }

            longestStreak = maxOf(longestStreak, currentStreak)
        }

        return longestStreak
    }
}