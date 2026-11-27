# CHARACTER SPECIFICATION — PROJECT OLIVER (ANTIGRAVITY HANDOFF)

## 1. Character Identity
- **Name:** Oliver
- **Age Archetype:** Late teens / young adult stylized anime boy (~17–19 visual styling)
- **Personality Core:** Warm, perceptive, softly expressive, intelligent, curious, calm under load, subtly playful when praised or patted.
- **Visual Direction:** Cinematic stylized 3D anime character (hybrid PBR + NPR anime cel-ramp shading with soft subsurface skin scatter, sharp iris depth, layered hair strands, and rim-lit fabric folds). **Must be rendered full-body inside the Adaptive Studio 3D stage — never reduced to a static 2D portrait.**

## 2. Proportions & Anatomy
- **Height / Scale:** `1.70 m` normalized world height (`1.0 unit = 1 meter`, feet planted at `Y = 0.0`, facing `+Z` toward camera).
- **Head-to-Body Ratio:** `1 : 6.7` stylized anime proportions (lean torso, expressive shoulder/clavicle line, articulated hands with all 5 fingers rigged for conversational gestures).
- **Face Topology:**
  - Clean edge loops around orbital sockets, eyelids, nasal bridge, philtrum, and mouth corners to support expressive ARKit/VRM-compatible blendshapes.
  - Deep concave cornea/iris shader (`eye_L`, `eye_R`) with dual specular highlights and procedural `lookAt` bone rotation (`head`, `neck`, `eye_L`, `eye_R`).
- **Hair Architecture:**
  - Layered base cap + 6 dynamic strand chains (`hair_front_L`, `hair_front_R`, `hair_ahoge`, `hair_side_L`, `hair_side_R`, `hair_back`) driven by spring/verlet physics reacting to head turns, gestures, and studio breeze.

## 3. Skeleton & Rigging Requirements
- **Base Standard:** Humanoid rig compatible with glTF 2.0 (`KHR_mesh_quantization` optional) / Mixamo-compatible naming or VRM 1.0 mapping.
- **Target Bone Count:** **68 bones total**:
  - Core & Spine (`root`, `hips`, `spine`, `chest`, `upperChest`, `neck`, `head`, `eye_L`, `eye_R`)
  - Arms & Hands (`shoulder_L/R`, `upperArm_L/R`, `lowerArm_L/R`, `hand_L/R`, 15 phalanges per hand)
  - Legs & Feet (`upperLeg_L/R`, `lowerLeg_L/R`, `foot_L/R`, `toes_L/R`)
  - Secondary Physics (`hair_*` x6, `jacket_hem_L/R`, `hood_strings_L/R`)

## 4. Facial Blendshapes (52 Targets)
Must include standard visemes + emotional shapes matching `EmotionCategory` and `VoiceEngine` viseme output:
- **Blinking & Gaze:** `blink_L`, `blink_R`, `eyeWide_L`, `eyeWide_R`, `eyeSquint_L`, `eyeSquint_R`, `eyeSmile_L`, `eyeSmile_R`
- **Brows:** `browInnerUp`, `browDown_L`, `browDown_R`, `browOuterUp_L`, `browOuterUp_R`
- **Mouth & Visemes:** `jawOpen`, `viseme_aa`, `viseme_ee`, `viseme_ih`, `viseme_oh`, `viseme_ou`, `viseme_mbp`, `viseme_fv`, `mouthSmile_L`, `mouthSmile_R`, `mouthFrown_L`, `mouthFrown_R`, `mouthPucker`, `mouthFunnel`
- **Anime Expressive:** `cheekBlush` (shader scalar + blendshape for `SHY`), `sweatDropAlpha`, `sparkleIrisIntensity`

## 5. Outfit Presets (Mapped to `CharacterOutfitPreset`)
All outfits share the same base body/skeleton and swap modular clothing sub-meshes via `CharacterOutfitPreset`:
1. `STUDIO_CASUAL` (`"outfit_studio_casual_v1"`): Cyan-trimmed slate tech hoodie, dark tapered joggers, low-top sneakers.
2. `CYBER_JACKET` (`"outfit_cyber_jacket_v1"`): Tactical matte-obsidian cyber techwear jacket, subtle cyan emissive piping, studio cargo pants.
3. `ACADEMIC_COAT` (`"outfit_academic_coat_v1"`): Tailored dark-navy structured academic coat over layered collar shirt.
4. `LOUNGE_KNIT` (`"outfit_lounge_knit_v1"`): Soft oatmeal/lavender oversized evening knit sweater for calm studio scenes.

## 6. State Machine & Interaction Contract
Implemented in `CharacterModels.kt` (`CharacterState`, `EmotionCategory`, `CharacterInteractionState`) and `AnimationController.kt`:
- **Base States (`CharacterState`):** `IDLE`, `SLEEPING`, `LISTENING`, `THINKING`, `SPEAKING`, `GREETING`, `REACTING`, `INTERACTING`, `CONCENTRATING`
- **Emotions (`EmotionCategory`):** `NEUTRAL`, `HAPPINESS`, `CURIOSITY`, `CONFUSION`, `SURPRISE`, `EMPATHY`, `SADNESS`, `CALMNESS`, `EXCITEMENT`, `SHY`
- **Gesture Hit Zones (`CharacterHitZone` & `CharacterGestureController`):**
  - `HEAD` (normalized Y `< 0.36`): Single Tap -> `SHY` (`anim_headpat_shy_01`)
  - `TORSO` (normalized Y `0.36..0.72`): Single Tap -> `HAPPY` (`anim_warm_happy_01`)
  - `LOWER_BODY` (normalized Y `> 0.72`): Single Tap -> `CURIOUS` (`anim_curious_glance_01`)
  - Double-Tap (any zone): `EXCITED` (`anim_excited_wave_01`)
  - Long Press: `ATTENTIVE` (`anim_attentive_tilt_01`)
  - Vertical Fling Up (`velocityY < -350`): `GREETING` (`anim_energetic_greet_01`)
  - Vertical Fling Down (`velocityY > 350`): `RESTING` (`anim_calm_rest_01`)
  - Horizontal Fling (`|velocityX| >= 350`): `CURIOUS` (`anim_curious_glance_01`)
  - Slow Drag (`onScroll`): Orbits `VirtualEnvironmentController.orbitCamera(yawDelta, pitchDelta)`.
