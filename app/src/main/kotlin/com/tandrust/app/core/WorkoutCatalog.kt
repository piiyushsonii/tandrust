package com.tandrust.app.core

data class ExerciseTemplate(
  val name: String,
  val muscleGroup: String,
  val defaultWeightKg: Double,
  val defaultReps: Int,
)

data class WorkoutTemplate(
  val title: String,
  val subtitle: String,
  val exercises: List<ExerciseTemplate>,
)

object WorkoutCatalog {

  val exerciseLibrary: List<ExerciseTemplate> = listOf(
    ExerciseTemplate("Incline Dumbbell Press", "Chest", 22.5, 10),
    ExerciseTemplate("Flat Barbell Bench Press", "Chest", 60.0, 8),
    ExerciseTemplate("Cable Chest Fly", "Chest", 15.0, 12),
    ExerciseTemplate("Lat Pulldown", "Back", 45.0, 10),
    ExerciseTemplate("Chest-Supported Row", "Back", 35.0, 10),
    ExerciseTemplate("Pull-Ups", "Back", 0.0, 8),
    ExerciseTemplate("Dumbbell Shoulder Press", "Shoulders", 17.5, 10),
    ExerciseTemplate("Lateral Raises", "Shoulders", 10.0, 14),
    ExerciseTemplate("Barbell Back Squat", "Legs", 70.0, 8),
    ExerciseTemplate("Romanian Deadlift", "Legs", 65.0, 10),
    ExerciseTemplate("Leg Press", "Legs", 120.0, 12),
    ExerciseTemplate("Walking Lunges", "Legs", 15.0, 12),
    ExerciseTemplate("Dumbbell Bicep Curl", "Arms", 12.5, 12),
    ExerciseTemplate("Rope Tricep Pushdown", "Arms", 22.5, 12),
    ExerciseTemplate("Hanging Leg Raises", "Core", 0.0, 12),
    ExerciseTemplate("Weighted Cable Crunch", "Core", 25.0, 15),
  )

  val templates: List<WorkoutTemplate> = listOf(
    WorkoutTemplate(
      title = "Upper Push / Pull",
      subtitle = "45 min · Chest, Back & Arms",
      exercises = listOf(
        ExerciseTemplate("Incline Dumbbell Press", "Chest", 22.5, 10),
        ExerciseTemplate("Lat Pulldown", "Back", 45.0, 10),
        ExerciseTemplate("Dumbbell Shoulder Press", "Shoulders", 17.5, 10),
        ExerciseTemplate("Dumbbell Bicep Curl", "Arms", 12.5, 12),
      ),
    ),
    WorkoutTemplate(
      title = "Lower & Core",
      subtitle = "50 min · Quads, Hamstrings & Abs",
      exercises = listOf(
        ExerciseTemplate("Barbell Back Squat", "Legs", 70.0, 8),
        ExerciseTemplate("Romanian Deadlift", "Legs", 65.0, 10),
        ExerciseTemplate("Leg Press", "Legs", 120.0, 12),
        ExerciseTemplate("Hanging Leg Raises", "Core", 0.0, 12),
      ),
    ),
    WorkoutTemplate(
      title = "Full Body Express",
      subtitle = "35 min · Compound Essentials",
      exercises = listOf(
        ExerciseTemplate("Flat Barbell Bench Press", "Chest", 60.0, 8),
        ExerciseTemplate("Chest-Supported Row", "Back", 35.0, 10),
        ExerciseTemplate("Barbell Back Squat", "Legs", 65.0, 8),
        ExerciseTemplate("Lateral Raises", "Shoulders", 10.0, 14),
      ),
    ),
  )

  fun instantiateExercises(template: WorkoutTemplate): List<WorkoutExercise> =
    template.exercises.map { ex ->
      WorkoutExercise(
        name = ex.name,
        muscleGroup = ex.muscleGroup,
        sets = List(3) {
          WorkoutSet(weightKg = ex.defaultWeightKg, reps = ex.defaultReps, done = false)
        },
      )
    }
}
