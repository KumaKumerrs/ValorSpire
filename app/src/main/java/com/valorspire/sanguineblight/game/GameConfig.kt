package com.valorspire.sanguineblight.game

import android.graphics.Color

enum class SoulWeaponType(
    val displayName: String,
    val shortName: String,
    val isOneHanded: Boolean,
    val isShield: Boolean = false,
    val damageMult: Float = 1.0f,
    val reach: Float = 82f,
    val attackCooldown: Float = 0.24f,
    val postureDmg: Float = 22f,
    val riposteMult: Float = 2.8f,
    val staminaCost: Float = 10f,
    val shootsArcane: Boolean = false,
    val description: String
) {
    SWORD("Sword", "SWORD", true, false, 1.05f, 84f, 0.23f, 22f, 2.8f, 10f, false, "Balanced 1H soul-blade. Pairs with Shield."),
    TWIN_SWORD("Twin Sword", "TWIN SWORD", false, false, 0.85f, 76f, 0.14f, 18f, 3.0f, 8f, false, "Blazing 2H dual blades with relentless speed."),
    GREATSWORD("Greatsword", "GREATSWORD", false, false, 1.75f, 128f, 0.42f, 44f, 3.0f, 18f, false, "Colossal 2H cleave with devastating posture break."),
    DAGGER("Dagger", "DAGGER", true, false, 0.72f, 56f, 0.14f, 16f, 3.9f, 6f, false, "Ultra-fast 1H blade with lethal Riposte crits. Pairs with Shield."),
    AXE("Axe", "AXE", true, false, 1.38f, 86f, 0.30f, 30f, 2.7f, 13f, false, "Brutal 1H cleaver with heavy damage. Pairs with Shield."),
    HAMMER("Hammer", "HAMMER", false, false, 1.68f, 104f, 0.44f, 54f, 3.1f, 19f, false, "Crushing 2H warhammer that shatters enemy posture."),
    STAFF("Staff", "STAFF", false, false, 0.92f, 92f, 0.30f, 18f, 2.4f, 11f, true, "2H dark-arcane conduit that fires crimson bolts on every swing."),
    WHIP("Whip", "WHIP", true, false, 0.95f, 152f, 0.28f, 20f, 2.5f, 10f, false, "Long-range 1H lash that interrupts distant foes. Pairs with Shield."),
    HALBERD("Halberd", "HALBERD", false, false, 1.42f, 134f, 0.34f, 34f, 2.8f, 14f, false, "2H polearm combining spear reach and axe cleave."),
    LANCE("Lance", "LANCE", true, false, 1.28f, 142f, 0.31f, 32f, 2.9f, 13f, false, "1H piercing royal lance with long thrust reach. Pairs with Shield."),
    MACE("Mace", "MACE", true, false, 1.25f, 78f, 0.29f, 40f, 2.8f, 12f, false, "1H flanged mace built to break posture. Pairs with Shield."),
    SHIELD("Shield", "SHIELD (1H)", true, true, 0f, 0f, 0f, 0f, 0f, 0f, false, "Off-hand Soul Shield! Combines with ANY 1H weapon for superior Guard & Parry."),
    FIST_WEAPON("Fist Weapon", "FIST WPN", true, false, 0.96f, 60f, 0.16f, 28f, 3.2f, 7f, false, "1H iron-blood gauntlets for ferocious stun combos. Pairs with Shield."),
    GLAIVE("Glaive", "GLAIVE", false, false, 1.35f, 130f, 0.29f, 30f, 2.9f, 13f, false, "2H sweeping crescent blade with unmatched aerial pogo flow.")
}

enum class SanguineArt(
    val displayName: String,
    val shortLabel: String,
    val focusCost: Float,
    val cooldown: Float,
    val description: String,
    val accentColor: Int
) {
    CRIMSON_LUNGE(
        displayName = "Crimson Lunge",
        shortLabel = "LUNGE",
        focusCost = 22f,
        cooldown = 1.4f,
        description = "Pierce through foes in a scarlet blur, shattering shields and posture.",
        accentColor = Color.rgb(215, 35, 62)
    ),
    BLOOD_NEEDLES(
        displayName = "Blood-Needle Volley",
        shortLabel = "NEEDLE",
        focusCost = 25f,
        cooldown = 1.6f,
        description = "Hurl 3 crystalline blood-needles that seek and interrupt flanking mutants.",
        accentColor = Color.rgb(225, 65, 92)
    ),
    SANGUINE_TEMPEST(
        displayName = "Sanguine Tempest",
        shortLabel = "TEMPEST",
        focusCost = 34f,
        cooldown = 2.4f,
        description = "Unleash a spinning vortex of silver-crimson petals that shreds packs & deflects ichor.",
        accentColor = Color.rgb(185, 32, 110)
    ),
    ECLIPSE_EXECUTION(
        displayName = "Eclipse Execution",
        shortLabel = "ECLIPSE",
        focusCost = 45f,
        cooldown = 3.2f,
        description = "Channel the royal bloodline to cleave reality with a devastating crescent wave.",
        accentColor = Color.rgb(235, 178, 72)
    )
}

enum class GameMode {
    TITLE,
    AWAKENING_CUTSCENE,
    PLAYING,
    DIALOGUE,
    SOUL_FORGE,
    SHRINE_MENU,
    PAUSED,
    DEAD,
    VICTORY
}

enum class Chapter1Phase {
    CUTSCENE,
    EXPLORE_UNARMED,
    AMBUSH_CHASE,
    CORNERED_BOSS_TUTORIAL,
    BOSS_SOUL_DROPPED,
    COMPLETE
}

enum class AttackWeight {
    LIGHT,
    MEDIUM,
    HEAVY,
    EXECUTION
}

data class DialoguePage(
    val speaker: String,
    val title: String,
    val body: String,
    val unlockArt: SanguineArt? = null
)

data class CutsceneBeat(
    val duration: Float,
    val caption: String,
    val speaker: String
)

object GameConfig {
    const val VIEW_W = 1280f
    const val VIEW_H = 720f
    const val TOTAL_CHAPTERS = 24

    // Physics
    const val GRAVITY = 2150f
    const val MAX_FALL_SPEED = 1100f
    const val WALL_SLIDE_SPEED = 210f
    const val MOVE_SPEED = 410f
    const val LIMP_SPEED_MULT = 0.48f
    const val JUMP_VELOCITY = -760f
    const val DOUBLE_JUMP_VELOCITY = -690f
    const val WALL_JUMP_VX = 460f
    const val WALL_JUMP_VY = -720f
    const val POGO_BOUNCE_VY = -660f
    const val DASH_SPEED = 980f
    const val DASH_DURATION = 0.16f
    const val DASH_COOLDOWN = 0.58f
    const val COYOTE_TIME = 0.12f
    const val JUMP_BUFFER = 0.13f

    // Combat timings
    const val PARRY_ACTIVE_WINDOW = 0.25f
    const val PARRY_GUARD_WINDOW = 0.44f
    const val PARRY_COOLDOWN = 0.50f
    const val ATTACK_DURATION = 0.20f
    const val ATTACK_COOLDOWN = 0.24f
    const val COMBO_RESET_TIME = 0.58f
    const val HEAL_DURATION = 0.65f
    const val HEAL_FOCUS_COST = 33f
    const val HEAL_AMOUNT_FRAC = 0.45f

    // Strictly Dark Gothic Palette
    val BG_TOP = Color.rgb(5, 4, 8)
    val BG_MID = Color.rgb(12, 8, 15)
    val BG_BOTTOM = Color.rgb(22, 8, 16)
    val BLOOD_MOON = Color.rgb(148, 20, 36)
    val CRIMSON = Color.rgb(178, 24, 48)
    val CRIMSON_BRIGHT = Color.rgb(228, 56, 78)
    val SILVER = Color.rgb(218, 222, 232)
    val GOLD_PARRY = Color.rgb(245, 198, 86)
    val PURPLE_FEINT = Color.rgb(176, 92, 235)
    val STONE_DARK = Color.rgb(16, 14, 21)
    val STONE_EDGE = Color.rgb(48, 40, 54)
    val LANTERN_GLOW = Color.rgb(235, 142, 62)

    // Slow-progression Chapter 1 Awakening Cutscene inside the pitch-dark castle room
    val CH1_AWAKENING_BEATS = listOf(
        CutsceneBeat(
            duration = 3.8f,
            speaker = "CHAPTER I — THE BROKEN RELIQUARY (3-HOUR PROLOGUE ARC)",
            caption = "Cold stone... Silence. Only a faint shaft of pale light leaks through a cracked wall above."
        ),
        CutsceneBeat(
            duration = 4.0f,
            speaker = "PRINCESS SERAPHINA",
            caption = "\"...Mother? Aldric? Where is everyone? My legs... I can barely stand.\""
        ),
        CutsceneBeat(
            duration = 4.2f,
            speaker = "CHRONICLE OF ASH",
            caption = "The Sanguine Blight has consumed Valorspire. Weak, limping, and unarmed in her torn white gown, the seventeen-year-old princess drags herself upright into the dark."
        ),
        CutsceneBeat(
            duration = 3.2f,
            speaker = "PRINCESS SERAPHINA",
            caption = "\"No blade... nothing left in this vault. I have to look outside the chamber.\""
        )
    )
}
