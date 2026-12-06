package com.fitpilot.engine.model

import kotlinx.serialization.Serializable

@Serializable
enum class BodyRegion { UPPER_PUSH, UPPER_PULL, ARMS, CORE, LOWER }

@Serializable
enum class Muscle(val labelIt: String, val region: BodyRegion, val group: MuscleGroup) {
    CHEST("Pettorali", BodyRegion.UPPER_PUSH, MuscleGroup.CHEST),
    LATS("Gran dorsale", BodyRegion.UPPER_PULL, MuscleGroup.BACK),
    UPPER_BACK("Dorsali alti / romboidi", BodyRegion.UPPER_PULL, MuscleGroup.BACK),
    TRAPS("Trapezi", BodyRegion.UPPER_PULL, MuscleGroup.BACK),
    LOWER_BACK("Lombari", BodyRegion.CORE, MuscleGroup.BACK),
    FRONT_DELTS("Deltoidi anteriori", BodyRegion.UPPER_PUSH, MuscleGroup.SHOULDERS),
    SIDE_DELTS("Deltoidi laterali", BodyRegion.UPPER_PUSH, MuscleGroup.SHOULDERS),
    REAR_DELTS("Deltoidi posteriori", BodyRegion.UPPER_PULL, MuscleGroup.SHOULDERS),
    BICEPS("Bicipiti", BodyRegion.ARMS, MuscleGroup.ARMS),
    TRICEPS("Tricipiti", BodyRegion.ARMS, MuscleGroup.ARMS),
    FOREARMS("Avambracci", BodyRegion.ARMS, MuscleGroup.ARMS),
    ABS("Addominali", BodyRegion.CORE, MuscleGroup.CORE),
    OBLIQUES("Obliqui", BodyRegion.CORE, MuscleGroup.CORE),
    HIP_FLEXORS("Flessori dell'anca", BodyRegion.LOWER, MuscleGroup.LEGS),
    GLUTES("Glutei", BodyRegion.LOWER, MuscleGroup.LEGS),
    QUADRICEPS("Quadricipiti", BodyRegion.LOWER, MuscleGroup.LEGS),
    HAMSTRINGS("Femorali", BodyRegion.LOWER, MuscleGroup.LEGS),
    ADDUCTORS("Adduttori", BodyRegion.LOWER, MuscleGroup.LEGS),
    ABDUCTORS("Abduttori", BodyRegion.LOWER, MuscleGroup.LEGS),
    CALVES("Polpacci", BodyRegion.LOWER, MuscleGroup.LEGS);

    companion object {
        /** Muscles that are tracked for weekly volume targets (small/assistive muscles excluded). */
        val TRACKED = listOf(CHEST, LATS, UPPER_BACK, FRONT_DELTS, SIDE_DELTS, REAR_DELTS, BICEPS, TRICEPS,
            ABS, GLUTES, QUADRICEPS, HAMSTRINGS, CALVES)
    }
}

@Serializable
enum class MuscleGroup(val labelIt: String) {
    CHEST("Petto"), BACK("Schiena"), SHOULDERS("Spalle"), ARMS("Braccia"), CORE("Core"), LEGS("Gambe")
}

@Serializable
enum class MovementPattern(val labelIt: String) {
    HORIZONTAL_PUSH("Spinta orizzontale"),
    VERTICAL_PUSH("Spinta verticale"),
    HORIZONTAL_PULL("Trazione orizzontale"),
    VERTICAL_PULL("Trazione verticale"),
    SQUAT("Squat"),
    HINGE("Hip hinge"),
    LUNGE("Affondo"),
    KNEE_FLEXION("Flessione ginocchio"),
    KNEE_EXTENSION("Estensione ginocchio"),
    HIP_EXTENSION("Estensione anca"),
    HIP_ABDUCTION("Abduzione anca"),
    HIP_ADDUCTION("Adduzione anca"),
    ELBOW_FLEXION("Flessione gomito"),
    ELBOW_EXTENSION("Estensione gomito"),
    SHOULDER_ABDUCTION("Abduzione spalla"),
    SHOULDER_FLEXION("Flessione spalla"),
    SHOULDER_HORIZONTAL_ABDUCTION("Abduzione orizzontale spalla"),
    CHEST_FLY("Croci"),
    SHRUG("Scrollate"),
    CALF_RAISE("Polpacci"),
    CORE_ANTI_EXTENSION("Core anti-estensione"),
    CORE_FLEXION("Core flessione"),
    CORE_ROTATION("Core rotazione/anti-rotazione"),
    CORE_LATERAL("Core laterale"),
    CARRY("Trasporto"),
    WRIST("Polso"),
    CARDIO("Cardio"),
    PLYOMETRIC("Pliometria"),
    MOBILITY("Mobilità"),
}

@Serializable
enum class Equipment(val labelIt: String) {
    BARBELL("Bilanciere"), EZ_BAR("Bilanciere EZ"), TRAP_BAR("Trap bar"), DUMBBELL("Manubri"),
    KETTLEBELL("Kettlebell"), CABLE("Cavi"), MACHINE("Macchinari"), SMITH_MACHINE("Multipower"),
    LEG_PRESS("Leg press"), BENCH("Panca"), SQUAT_RACK("Rack"), PULL_UP_BAR("Sbarra trazioni"),
    DIP_STATION("Parallele"), RESISTANCE_BAND("Elastici"), SUSPENSION_TRAINER("Suspension trainer"),
    MEDICINE_BALL("Palla medica"), PLATE("Dischi"), AB_WHEEL("Ruota addominale"), BOX("Box/step"),
    TREADMILL("Tapis roulant"), STATIONARY_BIKE("Cyclette/bike"), ROWER("Vogatore"), ELLIPTICAL("Ellittica"),
    STAIR_CLIMBER("Stair climber"), JUMP_ROPE("Corda"), FOAM_ROLLER("Foam roller"), MAT("Tappetino"),
    NONE("Corpo libero");

    companion object {
        val COMMERCIAL_GYM: Set<Equipment> = entries.toSet()
        val HOME_BASIC: Set<Equipment> = setOf(NONE, MAT, DUMBBELL, RESISTANCE_BAND, JUMP_ROPE, BOX)
        val TRAVEL: Set<Equipment> = setOf(NONE, MAT, RESISTANCE_BAND)
    }
}

@Serializable
enum class Difficulty(val labelIt: String, val level: Int) {
    BEGINNER("Principiante", 1), INTERMEDIATE("Intermedio", 2), ADVANCED("Avanzato", 3)
}

@Serializable
enum class ExerciseType(val labelIt: String) {
    COMPOUND("Multiarticolare"), ISOLATION("Monoarticolare"), CARDIO("Cardio"), MOBILITY("Mobilità"),
    PLYOMETRIC("Pliometrico"), CORE("Core")
}

@Serializable
enum class LoggingMode { WEIGHT_REPS, BODYWEIGHT_REPS, ASSISTED_REPS, DURATION, DISTANCE_DURATION }

@Serializable
enum class LoadType { BARBELL, DUMBBELL, MACHINE, CABLE, KETTLEBELL, SMITH, PLATE_LOADED, BODYWEIGHT, ASSISTED, BAND, NONE;

    /** Loads on these implements are machine-specific and must not be compared across different gyms. */
    val isMachineSpecific: Boolean get() = this == MACHINE || this == CABLE || this == PLATE_LOADED || this == SMITH || this == ASSISTED
}

@Serializable
enum class BodyArea(val labelIt: String) {
    SHOULDER("Spalla"), ELBOW("Gomito"), WRIST("Polso"), NECK("Collo"), UPPER_BACK("Dorso"),
    LOWER_BACK("Zona lombare"), HIP("Anca"), KNEE("Ginocchio"), ANKLE("Caviglia")
}

@Serializable
enum class Side(val labelIt: String) { LEFT("sinistra"), RIGHT("destra"), BOTH("entrambi i lati") }

@Serializable
enum class Sex(val labelIt: String) { MALE("Uomo"), FEMALE("Donna") }

@Serializable
enum class Experience(val labelIt: String, val level: Int) {
    BEGINNER("Principiante (meno di 1 anno)", 1),
    INTERMEDIATE("Intermedio (1-3 anni)", 2),
    ADVANCED("Avanzato (oltre 3 anni)", 3)
}

@Serializable
enum class ActivityLevel(val labelIt: String, val factor: Double) {
    SEDENTARY("Sedentario (lavoro da scrivania)", 1.2),
    LIGHT("Leggermente attivo", 1.375),
    MODERATE("Moderatamente attivo", 1.55),
    ACTIVE("Molto attivo", 1.725),
    VERY_ACTIVE("Estremamente attivo", 1.9)
}

@Serializable
enum class Goal(val labelIt: String) {
    RECOMPOSITION("Ricomposizione corporea"),
    HYPERTROPHY("Ipertrofia / massa muscolare"),
    STRENGTH("Forza"),
    FAT_LOSS("Dimagrimento"),
    DEFINITION("Definizione muscolare"),
    MUSCULAR_ENDURANCE("Resistenza muscolare"),
    GENERAL_FITNESS("Fitness generale"),
    LONGEVITY("Benessere e longevità"),
    ATHLETIC("Preparazione atletica generale"),
    MAINTENANCE("Mantenimento"),
    MOBILITY("Mobilità generale"),
    RETURN_TO_TRAINING("Rientro graduale dopo inattività"),
}

@Serializable
enum class SplitType(val labelIt: String) {
    FULL_BODY("Full Body"),
    UPPER_LOWER("Upper/Lower"),
    PUSH_PULL_LEGS("Push/Pull/Legs"),
    PPL_UPPER_LOWER("Ibrido PPL + Upper/Lower"),
    STRENGTH_FOCUS("Forza (fondamentali)"),
    HOME("Casa"),
    TRAVEL("Viaggio"),
    CARDIO("Cardio"),
    MOBILITY("Mobilità"),
    CUSTOM("Personalizzato"),
}

@Serializable
enum class SlotRole { MAIN, SECONDARY, ACCESSORY, CORE, CARDIO, MOBILITY }
