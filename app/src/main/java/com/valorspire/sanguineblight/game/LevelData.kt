package com.valorspire.sanguineblight.game

import android.graphics.Color
import android.graphics.RectF

data class Platform(
    val rect: RectF,
    val isWall: Boolean = false
)

data class Hazard(
    val rect: RectF
)

data class Shrine(
    val x: Float,
    val y: Float,
    val name: String
) {
    val bounds: RectF get() = RectF(x - 36f, y - 84f, x + 36f, y)
}

data class LoreEcho(
    val id: String,
    val x: Float,
    val y: Float,
    val pages: List<DialoguePage>,
    var collected: Boolean = false
) {
    val bounds: RectF get() = RectF(x - 34f, y - 78f, x + 34f, y)
}

data class ZonePortal(
    val rect: RectF,
    val targetChapterIndex: Int,
    val targetX: Float,
    val targetY: Float,
    val label: String
)

data class EnemySpawn(
    val type: EnemyType,
    val x: Float,
    val y: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    val customBossTitle: String? = null,
    val startDormant: Boolean = false
)

data class ZoneData(
    val chapterNumber: Int, // 1..24
    val roman: String,
    val name: String,
    val subtitle: String,
    val width: Float,
    val height: Float,
    val spawnX: Float,
    val spawnY: Float,
    val skyTopColor: Int,
    val skyBottomColor: Int,
    val hasRain: Boolean,
    val isDarkInterior: Boolean = false,
    val platforms: List<Platform>,
    val hazards: List<Hazard>,
    val shrines: List<Shrine>,
    val echoes: List<LoreEcho>,
    val portals: List<ZonePortal>,
    val spawns: List<EnemySpawn>
)

private data class ChapterBlueprint(
    val roman: String,
    val title: String,
    val subtitle: String,
    val skyTop: Int,
    val skyBottom: Int,
    val rain: Boolean,
    val darkInterior: Boolean,
    val unlockArt: SanguineArt? = null,
    val loreSpeaker: String,
    val loreTitle: String,
    val loreBody: String,
    val bossType: EnemyType? = null,
    val bossTitle: String? = null
)

object LevelRepository {

    fun buildAll24Chapters(): List<ZoneData> {
        val list = ArrayList<ZoneData>(24)
        list.add(buildChapter1Reliquary())
        for (ch in 2..24) {
            list.add(buildCampaignChapter(ch))
        }
        return list
    }

    /**
     * Chapter I: Dark castle room with a faint light shaft peeking through a broken gap,
     * dead-end sealed rubble on the left, and a dark ambush corner on the right where
     * the steel-weapon Story Boss ("The Ironbound Jailer") attacks an unarmed, limping Seraphina.
     */
    private fun buildChapter1Reliquary(): ZoneData {
        val platforms = listOf(
            // Continuous cold castle floor from dead-end room (0) to dark ambush corner (1760)
            Platform(RectF(0f, 600f, 1760f, 760f)),
            // Broken stone ceiling over the starting room with a narrow gap (x=190..285) for faint light!
            Platform(RectF(0f, 0f, 190f, 175f)),
            Platform(RectF(285f, 0f, 640f, 175f)),
            // Upper corridor ceiling
            Platform(RectF(640f, 0f, 1760f, 130f)),
            // Dead-end sealed left wall (no escape!)
            Platform(RectF(-40f, 0f, 38f, 760f), isWall = true),
            // Far right dark corner wall
            Platform(RectF(1720f, 0f, 1780f, 760f), isWall = true)
        )

        val spawns = listOf(
            // Story Boss lurking in the dark corner with a massive steel cleaver
            EnemySpawn(
                type = EnemyType.BOSS_JAILER,
                x = 1480f,
                y = 505f,
                patrolMinX = 70f,
                patrolMaxX = 1660f,
                customBossTitle = "The Ironbound Jailer (Story Boss)",
                startDormant = true
            )
        )

        val portals = listOf(
            ZonePortal(
                rect = RectF(1580f, 455f, 1690f, 600f),
                targetChapterIndex = 1, // Chapter II
                targetX = 140f,
                targetY = 510f,
                label = "PROCEED TO CHAPTER II — THE WEEPING RAMPARTS"
            )
        )

        return ZoneData(
            chapterNumber = 1,
            roman = "I",
            name = "CHAPTER I — THE BROKEN RELIQUARY",
            subtitle = "Awaken in darkness, weak and unarmed",
            width = 1760f,
            height = 760f,
            spawnX = 215f,
            spawnY = 538f,
            skyTopColor = Color.rgb(4, 3, 7),
            skyBottomColor = Color.rgb(12, 8, 16),
            hasRain = false,
            isDarkInterior = true,
            platforms = platforms,
            hazards = emptyList(),
            shrines = emptyList(),
            echoes = emptyList(),
            portals = portals,
            spawns = spawns
        )
    }

    private fun buildCampaignChapter(ch: Int): ZoneData {
        val bp = BLUEPRINTS[ch - 2] // index 0 = Ch 2 .. index 22 = Ch 24
        val variant = ch % 4
        val isBossChapter = bp.bossType != null
        val width = if (isBossChapter) 2760f else 3480f

        val platforms = ArrayList<Platform>()
        val hazards = ArrayList<Hazard>()

        // Left & right bounds
        platforms.add(Platform(RectF(-40f, 0f, 0f, 760f), isWall = true))
        platforms.add(Platform(RectF(width, 0f, width + 40f, 760f), isWall = true))

        if (isBossChapter) {
            // Cathedral / Arena approach + Grand Boss Floor
            platforms.add(Platform(RectF(0f, 600f, 1260f, 760f)))
            platforms.add(Platform(RectF(1260f, 600f, width, 760f)))
            platforms.add(Platform(RectF(390f, 465f, 670f, 498f)))
            platforms.add(Platform(RectF(770f, 355f, 1060f, 388f)))
            platforms.add(Platform(RectF(1490f, 445f, 1730f, 476f)))
            platforms.add(Platform(RectF(2160f, 445f, 2400f, 476f)))
        } else {
            // Multi-segment gothic platforming with chasms, elevated arches & wall-jump shaft
            platforms.add(Platform(RectF(0f, 600f, 880f, 760f)))
            platforms.add(Platform(RectF(1010f, 585f - variant * 8f, 1820f, 760f)))
            platforms.add(Platform(RectF(1960f, 595f, 2720f, 760f)))
            platforms.add(Platform(RectF(2860f, 585f, width, 760f)))

            // Elevated ledges
            platforms.add(Platform(RectF(360f, 465f, 610f, 498f)))
            platforms.add(Platform(RectF(710f, 370f, 960f, 404f)))
            platforms.add(Platform(RectF(1180f, 430f, 1470f, 464f)))
            platforms.add(Platform(RectF(1520f, 315f, 1780f, 348f)))

            // Silksong-style Wall-jump shaft
            platforms.add(Platform(RectF(1820f, 230f, 1862f, 560f), isWall = true))
            platforms.add(Platform(RectF(1960f, 175f, 2002f, 475f), isWall = true))
            platforms.add(Platform(RectF(2002f, 260f, 2310f, 294f)))
            platforms.add(Platform(RectF(2430f, 410f, 2710f, 444f)))
            platforms.add(Platform(RectF(2940f, 435f, 3240f, 468f)))

            // Pogo-able crimson thorn hazards in pits & mid-floor
            hazards.add(Hazard(RectF(880f, 665f, 1010f, 710f)))
            hazards.add(Hazard(RectF(1820f, 665f, 1960f, 710f)))
            hazards.add(Hazard(RectF(2720f, 665f, 2860f, 710f)))
            if (ch >= 4) {
                hazards.add(Hazard(RectF(2240f, 568f, 2390f, 595f)))
            }
        }

        val shrines = listOf(
            Shrine(220f, 600f, "Ch.${bp.roman} Blood-Lantern")
        )

        val echoX = if (isBossChapter) 915f else 1645f
        val echoY = if (isBossChapter) 355f else 315f
        val echoes = listOf(
            LoreEcho(
                id = "echo_ch_$ch",
                x = echoX,
                y = echoY,
                pages = listOf(
                    DialoguePage(
                        speaker = bp.loreSpeaker,
                        title = bp.loreTitle,
                        body = bp.loreBody,
                        unlockArt = bp.unlockArt
                    )
                )
            )
        )

        val portals = ArrayList<ZonePortal>()
        if (ch > 2) {
            portals.add(
                ZonePortal(
                    rect = RectF(32f, 470f, 102f, 600f),
                    targetChapterIndex = ch - 2,
                    targetX = 240f,
                    targetY = 510f,
                    label = "RETURN TO CHAPTER ${romanOf(ch - 1)}"
                )
            )
        }
        if (ch < GameConfig.TOTAL_CHAPTERS) {
            portals.add(
                ZonePortal(
                    rect = RectF(width - 125f, 450f, width - 30f, 585f),
                    targetChapterIndex = ch, // 0-indexed next chapter
                    targetX = 150f,
                    targetY = 510f,
                    label = "ADVANCE TO CHAPTER ${romanOf(ch + 1)}"
                )
            )
        }

        // Escalating smart enemy packs across Chapters 2..24
        val spawns = ArrayList<EnemySpawn>()
        if (isBossChapter) {
            spawns.add(EnemySpawn(EnemyType.HALBERDIER, 640f, 510f, 400f, 1140f))
            if (ch >= 12) {
                spawns.add(EnemySpawn(EnemyType.SHRIEKER, 880f, 320f, 460f, 1160f))
            }
            spawns.add(
                EnemySpawn(
                    type = bp.bossType!!,
                    x = 2220f,
                    y = 500f,
                    patrolMinX = 1320f,
                    patrolMaxX = width - 80f,
                    customBossTitle = bp.bossTitle
                )
            )
        } else {
            spawns.add(EnemySpawn(EnemyType.STALKER, 660f, 540f, 420f, 850f))
            spawns.add(EnemySpawn(EnemyType.HALBERDIER, 1260f, 500f, 1040f, 1760f))
            spawns.add(EnemySpawn(if (ch <= 4) EnemyType.CRAWLING_HUSK else EnemyType.STALKER, 1560f, 515f, 1080f, 1780f))
            if (ch >= 3) {
                spawns.add(EnemySpawn(EnemyType.SHRIEKER, 2180f, 330f, 2000f, 2680f))
            }
            if (ch >= 5) {
                spawns.add(EnemySpawn(EnemyType.BRUTE, 2360f, 495f, 2020f, 2690f))
            } else {
                spawns.add(EnemySpawn(EnemyType.BELLBORNE_ACOLYTE, 2450f, 535f, 2020f, 2690f))
            }
            // Final pack guarding the chapter portal
            spawns.add(
                EnemySpawn(
                    type = if (ch >= 8) EnemyType.BRUTE else EnemyType.HALBERDIER,
                    x = 3060f,
                    y = 485f,
                    patrolMinX = 2900f,
                    patrolMaxX = width - 90f
                )
            )
            if (ch >= 7) {
                spawns.add(EnemySpawn(EnemyType.STALKER, 3260f, 520f, 2920f, width - 80f))
            }
            if (ch >= 11) {
                spawns.add(EnemySpawn(EnemyType.SHRIEKER, 3180f, 320f, 2900f, width - 80f))
            }
        }

        return ZoneData(
            chapterNumber = ch,
            roman = bp.roman,
            name = "CHAPTER ${bp.roman} — ${bp.title}",
            subtitle = bp.subtitle,
            width = width,
            height = 760f,
            spawnX = 140f,
            spawnY = 520f,
            skyTopColor = bp.skyTop,
            skyBottomColor = bp.skyBottom,
            hasRain = bp.rain,
            isDarkInterior = bp.darkInterior,
            platforms = platforms,
            hazards = hazards,
            shrines = shrines,
            echoes = echoes,
            portals = portals,
            spawns = spawns
        )
    }

    private fun romanOf(n: Int): String {
        val map = listOf(
            "I", "II", "III", "IV", "V", "VI", "VII", "VIII",
            "IX", "X", "XI", "XII", "XIII", "XIV", "XV", "XVI",
            "XVII", "XVIII", "XIX", "XX", "XXI", "XXII", "XXIII", "XXIV"
        )
        return map.getOrElse(n - 1) { n.toString() }
    }

    // Chapters II through XXIV (23 chapters following Chapter I)
    private val BLUEPRINTS = listOf(
        ChapterBlueprint(
            "II", "THE WEEPING RAMPARTS", "Rain-slicked battlements outside the vault",
            Color.rgb(12, 7, 18), Color.rgb(44, 14, 28), true, false,
            SanguineArt.CRIMSON_LUNGE,
            "QUEEN ISOLDE (MEMORY)", "THE SCARLET LUNGE",
            "\"You survived the Jailer with bare hands, Seraphina. Now let Vespera drink the rain—pierce through their guards with the Crimson Lunge.\""
        ),
        ChapterBlueprint(
            "III", "COURTYARD OF SILENT BELLS", "Where the royal watch fell to the pack",
            Color.rgb(14, 8, 20), Color.rgb(48, 16, 30), true, false, null,
            "FALLEN CAPTAIN VANE", "CRIMSON TETHERS",
            "\"Mindless they may be, yet the Blight binds them in pairs. When you see the red tether pulse, expect a flanker at your back.\""
        ),
        ChapterBlueprint(
            "IV", "THE ASHEN GATEHOUSE", "Barricades torn inward by mutated knights",
            Color.rgb(16, 9, 18), Color.rgb(52, 18, 26), true, false, null,
            "ROYAL ARCHIVIST", "TRUE WEIGHT OF STEEL",
            "\"No armor or vitality can save you from a Brute's execution blow. Parry the gold glint, or vanish before the red flash falls.\""
        ),
        ChapterBlueprint(
            "V", "THE OSSUARY AQUEDUCTS", "Flooded bone-channels beneath Valorspire",
            Color.rgb(10, 12, 18), Color.rgb(34, 12, 26), false, true,
            SanguineArt.BLOOD_NEEDLES,
            "PHYSICIAN MALAKAI", "CRYSTALLIZED ICHOR",
            "\"Silver needles fused with the Sanguine Blight into razor shards. Hurl the Blood-Needle Volley to silence the Shriekers above.\""
        ),
        ChapterBlueprint(
            "VI", "THE TOLLING BELFRY", "Story Boss: The Warden of Broken Bells",
            Color.rgb(18, 7, 16), Color.rgb(60, 14, 26), true, false, null,
            "BELFRY INSCRIPTION", "THE LAST WARNING",
            "\"He rang the quarantine bell until his hands fused to the iron rope. Now he swings the clapper at every living heartbeat.\"",
            EnemyType.BOSS_JAILER, "Warden of the Broken Bells"
        ),
        ChapterBlueprint(
            "VII", "SUNKEN ROSE GARDENS", "Queen Isolde's conservatory choked in crimson thorns",
            Color.rgb(12, 14, 18), Color.rgb(42, 14, 32), true, false, null,
            "QUEEN ISOLDE'S DIARY", "THORNS OF MEMORY",
            "\"Seraphina used to dance beneath these glass arches. Now the roses drink red rain and tear at any foot that slips.\""
        ),
        ChapterBlueprint(
            "VIII", "THE GLASS PAVILION", "Shattered domes where Shriekers nest",
            Color.rgb(10, 10, 22), Color.rgb(38, 16, 36), true, false, null,
            "PRINCESS SERAPHINA", "ECHOES OF LAUGHTER",
            "\"Aldric taught me to parry here when I was twelve. He said a princess of Valorspire never begs a blade for mercy.\""
        ),
        ChapterBlueprint(
            "IX", "THE PLAGUE CLOISTER", "Where the healers locked themselves inside",
            Color.rgb(12, 8, 16), Color.rgb(46, 12, 24), false, true,
            SanguineArt.SANGUINE_TEMPEST,
            "PRINCE ALDRIC'S LETTER", "THE ROYAL TEMPEST",
            "\"If the packs surround you, spin the Sanguine Tempest we practiced in secret. It shreds claws and turns their ichor aside.\""
        ),
        ChapterBlueprint(
            "X", "HALL OF WEEPING STATUES", "Marble kings stained by the death virus",
            Color.rgb(14, 10, 20), Color.rgb(48, 15, 28), false, true, null,
            "ROYAL CHRONICLE", "ADAPTIVE HORROR",
            "\"The longer a duel drags on, the faster the Blight learns. It guards repeated strikes and feints against predictable parries.\""
        ),
        ChapterBlueprint(
            "XI", "THE CRIMSON CISTERNS", "Reservoirs running thick with dark ichor",
            Color.rgb(14, 6, 14), Color.rgb(54, 10, 22), false, true, null,
            "APOTHECARY'S NOTE", "MALAKAI'S MADNESS",
            "\"Malakai drank his own refined serum to outlive the virus. He survived—if you can call that towering monster living.\""
        ),
        ChapterBlueprint(
            "XII", "SANCTUM OF THE PHYSICIAN", "Story Boss: Plague Physician Malakai",
            Color.rgb(16, 6, 18), Color.rgb(66, 12, 28), false, true, null,
            "MALAKAI'S LAST RECORD", "HALFWAY TO THE SPIRE",
            "\"Twelve chimes since the Blight began. Come, Princess—let us test whether royal blood can survive my scalpel!\"",
            EnemyType.BOSS_JAILER, "Plague Physician Malakai"
        ),
        ChapterBlueprint(
            "XIII", "THE ROYAL BARRACKS", "Fallen legionnaires patrolling in eerie silence",
            Color.rgb(14, 8, 18), Color.rgb(50, 14, 24), true, false, null,
            "BARRACKS LEDGER", "OATH UNBROKEN",
            "\"Even hollowed out, the Royal Guard still form shield-walls and pincer lines. Break their posture, or be crushed between them.\""
        ),
        ChapterBlueprint(
            "XIV", "VAULT OF THE FIRST KING", "Ancestral crypt beneath the high bridge",
            Color.rgb(10, 8, 16), Color.rgb(44, 16, 22), false, true,
            SanguineArt.ECLIPSE_EXECUTION,
            "SPIRIT OF KING VALERIAN", "THE ECLIPSE OATH",
            "\"Awaken the final art of our bloodline, daughter. Unleash the Eclipse Execution and cut through the endless night.\""
        ),
        ChapterBlueprint(
            "XV", "BRIDGE OF SEVERED CROWNS", "A wind-lashed span over the abyss",
            Color.rgb(16, 8, 22), Color.rgb(58, 16, 30), true, false, null,
            "PRINCESS SERAPHINA", "NO TURNING BACK",
            "\"The lower city is quiet now. Above me rises the Shattered Spire... and the roar of whatever remains of my brother.\""
        ),
        ChapterBlueprint(
            "XVI", "THE SCARLET FOUNDRY", "Where Valorspire forged its silver needles",
            Color.rgb(20, 8, 14), Color.rgb(68, 18, 22), false, true, null,
            "MASTER SMITH'S ANVIL", "TEMPERED IN GRIEF",
            "\"Vespera was forged light for a girl's hand, yet sharp enough to turn a giant's cleaver. Trust your timing.\""
        ),
        ChapterBlueprint(
            "XVII", "GALLERY OF PORTRAITS", "Torn canvases of a happier kingdom",
            Color.rgb(14, 8, 18), Color.rgb(52, 14, 26), false, true, null,
            "SHATTERED FRAME", "SEVENTEEN WINTERS",
            "\"A painting of Mother, Father, Aldric, and me. Someone slashed every face except mine... Aldric tried to protect even my memory.\""
        ),
        ChapterBlueprint(
            "XVIII", "THE IRON BASTION", "Story Boss: Knight-Commander Vane",
            Color.rgb(18, 6, 16), Color.rgb(70, 14, 24), true, false, null,
            "VANE'S VOW", "GUARDIAN OF THE ASCENT",
            "\"None may trouble Prince Aldric in his agony! Forgive me, Your Highness—my steel obeys the Blight now!\"",
            EnemyType.BOSS_JAILER, "Knight-Commander Vane"
        ),
        ChapterBlueprint(
            "XIX", "STAIR OF A THOUSAND TEARS", "Vertical ascent into the blood-moon storm",
            Color.rgb(16, 6, 20), Color.rgb(62, 14, 30), true, false, null,
            "STORM WHISPER", "THE HIVE SCREAMS",
            "\"Every mutant left in Valorspire feels your footsteps climbing the Spire. They will throw everything they have to stop you.\""
        ),
        ChapterBlueprint(
            "XX", "CHOIR OF THE HOLLOWED", "Cathedral rafters echoing with shrieks",
            Color.rgb(18, 8, 20), Color.rgb(66, 16, 28), true, false, null,
            "BROKEN HYMNAL", "SONG OF ASH",
            "\"Once the choir sang for royal coronations. Tonight their hollow throats sing only of hunger.\""
        ),
        ChapterBlueprint(
            "XXI", "THE BLEEDING BALCONIES", "High gothic ledges above the ruined capital",
            Color.rgb(20, 6, 18), Color.rgb(74, 14, 26), true, false, null,
            "PRINCESS SERAPHINA", "THE CITY BELOW",
            "\"I can see the whole kingdom from here... every lantern dark except the ones I lit. I will not let their names be forgotten.\""
        ),
        ChapterBlueprint(
            "XXII", "HALL OF THE REGENT'S GUARD", "The final gauntlet of elite Blighted packs",
            Color.rgb(20, 5, 16), Color.rgb(76, 12, 24), false, true, null,
            "FALLEN STANDARD", "THE LAST LINE",
            "\"Past these doors lies the Antechamber. Every heavy blow here is lethal—parry with everything you have learned.\""
        ),
        ChapterBlueprint(
            "XXIII", "THRONE ANTECHAMBER", "Quiet before the final tragic duel",
            Color.rgb(16, 4, 14), Color.rgb(64, 12, 22), true, false, null,
            "ALDRIC'S VOICE BEYOND THE DOOR", "BROTHER'S PLEA",
            "\"Seraphina... I hear your footsteps. Please... do not hesitate when the door opens. Free me.\""
        ),
        ChapterBlueprint(
            "XXIV", "THRONE OF THORNS", "Final Chapter: Prince Aldric, The Blighted Regent",
            Color.rgb(22, 4, 14), Color.rgb(84, 14, 24), true, false, null,
            "THE SHATTERED CROWN", "CORONATION OF ASHES",
            "\"The blood moon hangs directly above the Throne. Raise Vespera one last time, Princess of Valorspire.\"",
            EnemyType.BOSS_ALDRIC, "Prince Aldric, Blighted Regent"
        )
    )
}
