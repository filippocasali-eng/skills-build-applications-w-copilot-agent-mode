# Exercise JSON schema (FitPilot AI)

Each file is a JSON array of objects. Every field is required unless marked optional.

```json
{
  "id": "barbell_back_squat",
  "nameIt": "Squat con bilanciere",
  "nameEn": "Barbell Back Squat",
  "synonyms": ["Back squat", "Squat dietro"],
  "description": "Una o due frasi in italiano su cosa allena e perché è utile.",
  "primaryMuscles": ["QUADRICEPS", "GLUTES"],
  "secondaryMuscles": ["ADDUCTORS", "LOWER_BACK", "ABS"],
  "pattern": "SQUAT",
  "equipment": ["BARBELL", "SQUAT_RACK"],
  "difficulty": "INTERMEDIATE",
  "type": "COMPOUND",
  "logging": "WEIGHT_REPS",
  "loadType": "BARBELL",
  "unilateral": false,
  "homeFriendly": false,
  "instructions": ["Passo 1 ...", "Passo 2 ...", "Passo 3 ..."],
  "commonMistakes": ["Errore 1", "Errore 2"],
  "safety": "Indicazioni generali di sicurezza (non mediche).",
  "jointStress": {"KNEE": 2, "LOWER_BACK": 1, "HIP": 1},
  "defaultRepRange": [6, 10],
  "source": "Testo originale FitPilot AI, basato su tecnica standard documentata (es. manuali NSCA/ACSM)."
}
```

Enums (use EXACTLY these strings):
- muscles: CHEST, LATS, UPPER_BACK, TRAPS, LOWER_BACK, FRONT_DELTS, SIDE_DELTS, REAR_DELTS, BICEPS, TRICEPS, FOREARMS, ABS, OBLIQUES, HIP_FLEXORS, GLUTES, QUADRICEPS, HAMSTRINGS, ADDUCTORS, ABDUCTORS, CALVES
- pattern: HORIZONTAL_PUSH, VERTICAL_PUSH, HORIZONTAL_PULL, VERTICAL_PULL, SQUAT, HINGE, LUNGE, KNEE_FLEXION, KNEE_EXTENSION, HIP_EXTENSION, HIP_ABDUCTION, HIP_ADDUCTION, ELBOW_FLEXION, ELBOW_EXTENSION, SHOULDER_ABDUCTION, SHOULDER_FLEXION, SHOULDER_HORIZONTAL_ABDUCTION, CHEST_FLY, SHRUG, CALF_RAISE, CORE_ANTI_EXTENSION, CORE_FLEXION, CORE_ROTATION, CORE_LATERAL, CARRY, WRIST, CARDIO, PLYOMETRIC, MOBILITY
- equipment: BARBELL, EZ_BAR, TRAP_BAR, DUMBBELL, KETTLEBELL, CABLE, MACHINE, SMITH_MACHINE, LEG_PRESS, BENCH, SQUAT_RACK, PULL_UP_BAR, DIP_STATION, RESISTANCE_BAND, SUSPENSION_TRAINER, MEDICINE_BALL, PLATE, AB_WHEEL, BOX, TREADMILL, STATIONARY_BIKE, ROWER, ELLIPTICAL, STAIR_CLIMBER, JUMP_ROPE, FOAM_ROLLER, MAT, NONE
  (NONE = corpo libero senza attrezzi; list every item needed, e.g. a dumbbell bench press = ["DUMBBELL","BENCH"])
- difficulty: BEGINNER, INTERMEDIATE, ADVANCED
- type: COMPOUND, ISOLATION, CARDIO, MOBILITY, PLYOMETRIC, CORE
- logging: WEIGHT_REPS (carico esterno + ripetizioni), BODYWEIGHT_REPS (solo ripetizioni, opz. zavorra), ASSISTED_REPS (macchina/elastico di assistenza: il peso indica assistenza), DURATION (secondi), DISTANCE_DURATION (cardio: distanza+tempo)
- loadType (how load is incremented): BARBELL, DUMBBELL, MACHINE, CABLE, KETTLEBELL, SMITH, PLATE_LOADED, BODYWEIGHT, ASSISTED, BAND, NONE
- jointStress keys: SHOULDER, ELBOW, WRIST, NECK, UPPER_BACK, LOWER_BACK, HIP, KNEE, ANKLE ; values 1 = moderato, 2 = elevato. Omit unstressed areas. Be honest and conservative (e.g. overhead press: SHOULDER 2; dips: SHOULDER 2, ELBOW 1).
- defaultRepRange: typical hypertrophy-oriented range for the exercise [min,max]; for DURATION use seconds (e.g. [20,45]); for cardio use minutes [10,30].
