package com.fitshape.core

import com.fitshape.model.ActivityLevel
import com.fitshape.model.Equipment
import com.fitshape.model.Exercise
import com.fitshape.model.Experience
import com.fitshape.model.Gender
import com.fitshape.model.GoalBody
import com.fitshape.model.Pattern
import com.fitshape.model.PlanDay
import com.fitshape.model.PlannedExercise
import com.fitshape.model.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CalorieMathTest {

    private fun profile(
        gender: Gender = Gender.MALE,
        weight: Double = 80.0,
        height: Double = 178.0,
        age: Int = 30,
        bf: Double? = 22.0,
        goal: GoalBody = GoalBody.M_ATHLETIC,
        targetBf: Double = 15.3,
        targetWeight: Double = 73.7,
        activity: ActivityLevel = ActivityLevel.MODERATE,
        rate: Double = 0.75,
    ) = Profile(
        gender = gender,
        age = age,
        heightCm = height,
        startWeightKg = weight,
        bodyFatPct = bf,
        activity = activity,
        experience = Experience.BEGINNER,
        weeklyDays = 3,
        goal = goal,
        focus = emptyList(),
        equipment = listOf(Equipment.BODYWEIGHT),
        targetWeightKg = targetWeight,
        targetBodyFatPct = targetBf,
        ratePct = rate,
        createdAt = 0L,
    )

    @Test
    fun mifflin_male_matches_formula() {
        val v = CalorieMath.bmrMifflin(Gender.MALE, 70.0, 175.0, 30)
        assertEquals(1648.75, v, 0.01)
    }

    @Test
    fun mifflin_female_matches_formula() {
        val v = CalorieMath.bmrMifflin(Gender.FEMALE, 60.0, 165.0, 28)
        // 600 + 1031.25 - 140 - 161
        assertEquals(1330.25, v, 0.01)
    }

    @Test
    fun katch_uses_lean_mass() {
        val lbm = CalorieMath.leanMassKg(80.0, 20.0)
        assertEquals(64.0, lbm, 0.001)
        assertEquals(370.0 + 21.6 * 64.0, CalorieMath.bmrKatchMcArdle(lbm), 0.001)
    }

    @Test
    fun met_burn_matches_acsm() {
        val kcal = CalorieMath.metBurn(6.0, 70.0, 30)
        assertEquals(220.5, kcal, 0.001)
    }

    @Test
    fun net_burn_subtracts_resting_met() {
        // (6-1) * 3.5 * 70 / 200 * 30
        assertEquals(183.75, CalorieMath.netBurn(6.0, 70.0, 30), 0.001)
    }

    @Test
    fun underweight_bmi_is_not_put_on_a_deficit() {
        val p = profile(gender = Gender.FEMALE, weight = 45.0, height = 165.0, bf = 18.0,
            goal = GoalBody.F_SLIM, targetBf = 18.5, targetWeight = 44.0)
        val t = CalorieMath.target(p, 45.0)
        assertTrue("phase ${t.phase}", t.phase != Phase.CUT)
        assertTrue(t.deficit <= 0.0)
        assertTrue(t.notes.any { it.contains("18.5") })
    }

    @Test
    fun navy_male_is_plausible() {
        val bf = CalorieMath.navyBodyFatMale(85.0, 38.0, 175.0)
        assertNotNull(bf)
        assertTrue("$bf", bf!! in 15.0..24.0)
    }

    @Test
    fun navy_rejects_impossible_input() {
        assertNull(CalorieMath.navyBodyFatMale(38.0, 40.0, 175.0))
        assertNull(CalorieMath.navyBodyFatFemale(70.0, 90.0, 5.0, 165.0))
    }

    @Test
    fun target_cut_has_deficit_and_protein() {
        val p = profile()
        val t = CalorieMath.target(p, 80.0)
        assertEquals(Phase.CUT, t.phase)
        assertTrue("deficit ${t.deficit}", t.deficit > 0)
        assertTrue("deficit too big ${t.deficit}", t.deficit <= t.tdee * 0.22 + 0.01)
        assertTrue("kcal below bmr", t.kcal >= t.bmr - 0.01)
        assertEquals(160.0, t.proteinG, 1.0)
        val macroKcal = t.proteinG * 4 + t.carbG * 4 + t.fatG * 9
        assertTrue("macros $macroKcal vs ${t.kcal}", abs(macroKcal - t.kcal) < 5.0)
        assertTrue("weekly change should be negative", t.weeklyChangeKg < 0)
    }

    @Test
    fun target_respects_gender_floor() {
        val p = profile(
            gender = Gender.FEMALE, weight = 45.0, height = 155.0, age = 30,
            bf = 20.0, goal = GoalBody.F_TONED, targetBf = 19.3, targetWeight = 42.5,
            rate = 1.0,
        )
        val t = CalorieMath.target(p, 45.0)
        assertTrue("kcal ${t.kcal} < 1200", t.kcal >= 1200.0)
        assertTrue("kcal ${t.kcal} should be >= bmr ${t.bmr}", t.kcal >= t.bmr - 0.01)
    }

    @Test
    fun target_bulk_when_below_goal_bodyfat_and_muscle_goal() {
        val p = profile(weight = 70.0, bf = 7.0, goal = GoalBody.M_MUSCULAR, targetBf = 10.0, targetWeight = 76.0)
        val t = CalorieMath.target(p, 70.0)
        assertEquals(Phase.BULK, t.phase)
        assertTrue("surplus ${t.deficit}", t.deficit < 0)
    }

    @Test
    fun target_weight_from_bodyfat_keeps_lean_mass() {
        val w = CalorieMath.targetWeightForBodyFat(80.0, 25.0, 15.0)
        assertEquals(60.0 / 0.85, w, 0.01)
    }

    @Test
    fun weekly_slope_detects_trend() {
        val dates = listOf("2026-01-01", "2026-01-04", "2026-01-08", "2026-01-11")
        val ws = listOf(80.0, 79.6, 79.2, 78.8)
        val slope = CalorieMath.weeklySlope(dates.zip(ws))
        assertNotNull(slope)
        assertTrue("slope $slope", slope!! < -0.5)
    }

    @Test
    fun weekly_slope_needs_three_points() {
        assertNull(CalorieMath.weeklySlope(listOf("2026-01-01" to 80.0, "2026-01-02" to 79.9)))
    }

    @Test
    fun budget_credits_half_of_exercise() {
        val t = CalorieMath.target(profile(), 80.0)
        assertEquals(t.kcal + 150.0, t.budgetWithBurn(300.0), 0.001)
    }
}

class PlannerTest {

    private val pool: List<Exercise> = listOf(
        ex("bw_squat", Pattern.SQUAT, listOf("bodyweight"), "quads"),
        ex("bb_squat", Pattern.SQUAT, listOf("barbell"), "quads"),
        ex("bw_hinge", Pattern.HINGE, listOf("bodyweight"), "hamstrings"),
        ex("bw_push", Pattern.H_PUSH, listOf("bodyweight"), "chest"),
        ex("db_push", Pattern.H_PUSH, listOf("dumbbell", "bench"), "chest"),
        ex("bw_pull", Pattern.H_PULL, listOf("bodyweight"), "back"),
        ex("bw_vpull", Pattern.V_PULL, listOf("bodyweight"), "lats"),
        ex("bw_vpush", Pattern.V_PUSH, listOf("bodyweight"), "shoulders"),
        ex("bw_lunge", Pattern.LUNGE, listOf("bodyweight"), "glutes"),
        ex("bw_core", Pattern.CORE, listOf("bodyweight"), "core"),
        ex("bw_arms", Pattern.ISO_ARMS, listOf("bodyweight"), "biceps"),
        ex("bw_shoulders", Pattern.ISO_SHOULDERS, listOf("bodyweight"), "shoulders"),
        ex("bw_legs", Pattern.ISO_LEGS, listOf("bodyweight"), "calves"),
    )

    private fun ex(id: String, pattern: Pattern, equipment: List<String>, primary: String) = Exercise(
        id = id,
        name = id,
        pattern = pattern,
        primary = listOf(primary),
        equipment = equipment,
        difficulty = 1,
        met = 5.0,
    )

    private fun profile(equipment: List<Equipment>, days: Int = 3) = Profile(
        gender = Gender.MALE,
        age = 30,
        heightCm = 178.0,
        startWeightKg = 80.0,
        bodyFatPct = 22.0,
        activity = ActivityLevel.MODERATE,
        experience = Experience.BEGINNER,
        weeklyDays = days,
        goal = GoalBody.M_ATHLETIC,
        focus = listOf(com.fitshape.model.FocusArea.FULL),
        equipment = equipment,
        targetWeightKg = 73.7,
        targetBodyFatPct = 15.3,
        ratePct = 0.75,
        createdAt = 1L,
    )

    @Test
    fun split_adapts_to_days_and_experience() {
        assertEquals(listOf(DayFocus.FULL, DayFocus.FULL), Planner.splitFor(2, Experience.BEGINNER))
        assertEquals(3, Planner.splitFor(3, Experience.BEGINNER).size)
        assertEquals(DayFocus.PUSH, Planner.splitFor(3, Experience.INTERMEDIATE).first())
        assertEquals(4, Planner.splitFor(4, Experience.ADVANCED).size)
        assertEquals(6, Planner.splitFor(6, Experience.ADVANCED).size)
        assertEquals(6, Planner.splitFor(9, Experience.ADVANCED).size) // 上限 6
    }

    @Test
    fun training_weekdays_are_spread() {
        assertEquals(setOf(1, 3, 5), Planner.trainingWeekdays(3))
        assertEquals(5, Planner.trainingWeekdays(5).size)
        assertTrue(Planner.isTrainingWeekday(3, 3))
        assertFalse(Planner.isTrainingWeekday(3, 2))
    }

    @Test
    fun prescription_beginner_is_conservative() {
        val p = Planner.prescription(Phase.CUT, Experience.BEGINNER, compound = true)
        assertEquals(3, p.sets)
        assertEquals(12, p.reps)
        val adv = Planner.prescription(Phase.BULK, Experience.ADVANCED, compound = true)
        assertTrue(adv.sets >= 5)
    }

    @Test
    fun strict_equipment_requires_all_pieces() {
        val benchPress = ex("db_press", Pattern.H_PUSH, listOf("dumbbell", "bench"), "chest")
        assertFalse(Planner.isUsable(benchPress, setOf("dumbbell")))
        assertTrue(Planner.isUsable(benchPress, setOf("dumbbell", "bench")))
        assertTrue(Planner.isUsable(ex("bw", Pattern.CORE, listOf("bodyweight"), "core"), emptySet()))
    }

    @Test
    fun bodyweight_user_never_gets_barbell_exercises() {
        val p = profile(listOf(Equipment.BODYWEIGHT))
        val t = CalorieMath.target(p, 80.0)
        val plan = Planner.generate(p, pool, t, seed = 42L)
        assertEquals(3, plan.days.size)
        plan.days.forEach { day ->
            assertTrue("day ${day.title} has no exercises", day.exercises.isNotEmpty())
            day.exercises.forEach { planned ->
                val ex = pool.first { it.id == planned.exerciseId }
                assertTrue("barbell leaked: ${ex.id}", "barbell" !in ex.equipment)
                assertTrue(Planner.isUsable(ex, setOf("bodyweight")))
            }
        }
    }

    @Test
    fun plan_sets_are_within_bounds_and_unique_per_day() {
        val p = profile(listOf(Equipment.BODYWEIGHT, Equipment.DUMBBELL, Equipment.BENCH), days = 4)
        val t = CalorieMath.target(p, 80.0)
        val plan = Planner.generate(p, pool, t, seed = 7L)
        assertEquals(4, plan.days.size)
        val ids = plan.days.flatMap { it.exercises.map { e -> e.exerciseId } }
        plan.days.forEach { day ->
            assertEquals(day.exercises.size, day.exercises.map { it.exerciseId }.distinct().size)
            assertTrue(day.exercises.size <= 6)
        }
        assertTrue(ids.isNotEmpty())
        assertTrue(plan.rationale.contains("每周"))
    }

    @Test
    fun cut_plan_adds_cardio() {
        val p = profile(listOf(Equipment.BODYWEIGHT))
        val t = CalorieMath.target(p, 80.0)
        val plan = Planner.generate(p, pool, t, seed = 3L)
        assertTrue(plan.days.any { it.cardioMin > 0 })
    }
}

class ReviewTest {

    private fun target(): EnergyTarget {
        val p = Profile(
            gender = Gender.MALE, age = 30, heightCm = 178.0, startWeightKg = 80.0, bodyFatPct = 22.0,
            activity = ActivityLevel.MODERATE, experience = Experience.BEGINNER, weeklyDays = 3,
            goal = GoalBody.M_ATHLETIC, equipment = listOf(Equipment.BODYWEIGHT),
            targetWeightKg = 73.7, targetBodyFatPct = 15.3, ratePct = 0.75, createdAt = 0L,
        )
        return CalorieMath.target(p, 80.0)
    }

    @Test
    fun overeating_is_not_a_pass() {
        val t = target()
        val budget = t.budgetWithBurn(0.0)
        val r = Review.daily(t, budget * 1.25, t.proteinG, 0.0, 0, true, null, 0)
        assertTrue(r.score < 65)
        assertEquals(CheckStatus.BAD, r.status)
        assertTrue(r.overKcal > 0)
    }

    @Test
    fun good_day_passes() {
        val t = target()
        val budget = t.budgetWithBurn(300.0)
        val r = Review.daily(t, budget * 0.98, t.proteinG * 1.05, 300.0, 45, true, t.weeklyChangeKg, 7)
        assertEquals(CheckStatus.GOOD, r.status)
        assertTrue(r.score >= 85)
    }

    @Test
    fun missing_workout_on_training_day_is_flagged() {
        val t = target()
        val budget = t.budgetWithBurn(0.0)
        val r = Review.daily(t, budget * 0.98, t.proteinG, 0.0, 0, true, t.weeklyChangeKg, 7)
        assertTrue(r.items.any { it.title == "训练" && it.status == CheckStatus.BAD })
        assertTrue("advice should mention training: ${r.tomorrow}", r.tomorrow.contains("训练"))
    }

    @Test
    fun protein_gap_reports_grams() {
        val t = target()
        val budget = t.budgetWithBurn(0.0)
        val r = Review.daily(t, budget * 0.9, 60.0, 0.0, 30, true, null, 0)
        assertTrue(r.proteinGap > 0)
        assertTrue(r.items.any { it.title == "蛋白质" && it.status == CheckStatus.BAD })
    }

    @Test
    fun no_food_log_cannot_pass_the_day() {
        val t = target()
        val r = Review.daily(t, 0.0, 0.0, 0.0, 45, true, null, 0, workoutDone = true)
        assertEquals(CheckStatus.WARN, r.items.first { it.title == "热量摄入" }.status)
        assertTrue("score ${r.score}", r.score <= 65)
        assertTrue("headline ${r.headline}", r.headline.contains("饮食"))
        assertTrue("advice ${r.tomorrow}", r.tomorrow.contains("记"))
    }
}

class WorkoutMathTest {

    @Test
    fun estimate_is_deterministic() {
        val day = PlanDay(
            index = 0,
            title = "全身 A",
            focus = "全身",
            warmupMin = 5,
            exercises = listOf(
                PlannedExercise("a", sets = 3, reps = 10, restSec = 90),
                PlannedExercise("b", sets = 3, reps = 12, restSec = 60),
            ),
            cardioMin = 15,
            cardioHint = "",
        )
        assertEquals(6, WorkoutMath.estimateSets(day))
        // 5 + (3*(40+90)+3*(48+60))/60 + 15 = 5 + 11.9 + 15 = 31.9 -> 32
        assertEquals(32, WorkoutMath.estimateMinutes(day))
    }
}
