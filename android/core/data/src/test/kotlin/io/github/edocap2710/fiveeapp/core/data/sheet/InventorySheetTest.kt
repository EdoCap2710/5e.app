package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.character.StoredDecision
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.inventory
import io.github.edocap2710.fiveeapp.core.rules.withInventory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The inventory and the attacks of whole characters, those saved by version 1.2 first of all. */
class InventorySheetTest {
    private val fixture = SheetFixture()

    private suspend fun load(name: String) = fixture.load(fixture.log(name))

    /** The character [name] after [edit] changed its inventory, which starts as its starting equipment. */
    private suspend fun edited(
        name: String,
        edit: (Inventory) -> Inventory,
    ): SheetFixture.Loaded {
        val log = fixture.log(name)
        return fixture.load(log.withInventory(edit(fixture.load(log).rules.inventoryOf(log))))
    }

    private fun Inventory.wear(
        id: String,
        attuned: Boolean = false,
    ) = add(InventoryLine(0, id, inUse = true, attuned = attuned))

    private fun SheetFixture.Loaded.attack(name: String) = model.attacks.single { it.name == name }

    // Characters of version 1.2

    /** What version 1.2 showed for the fixtures: written by that version into `numbers-v1.2.txt`. */
    private val numbersOfV12: Map<String, List<String>> =
        fixture
            .resource("numbers-v1.2.txt")
            .split("# ")
            .filter { it.isNotBlank() }
            .associate { section -> section.lines().first() to section.lines().drop(1).filter { it.isNotBlank() } }

    private fun numbers(sheet: CharacterSheetModel): List<String> =
        sheet.numbers.map { "${StoredDecision.statKeyId(it.key)} ${it.value} ${it.computed}" } +
            // The second attack with two light weapons came later.
            sheet.attacks.filter { it.kind == AttackKind.Weapon && !it.offHand }.map {
                "attack ${it.name} | ${it.attackBonus} | ${it.damage} | ${it.damageType} | ${it.proficient}"
            } +
            sheet.equipment.items.map {
                val worn = it.inUse && it.kind != SheetItemKind.Weapon
                "item ${it.quantity} ${it.name} | ${it.entryId?.value} | $worn"
            } +
            sheet.equipment.coins.run { "coins $gold $silver $copper" }

    /** The cleric is a Thaumaturge, who adds the Wisdom modifier (+2) to these skills: version 1.2 left it out. */
    private val correctedSinceV12 =
        mapOf(
            ("wizard-cleric" to "skill:arcana 10 10") to "skill:arcana 12 12",
            ("wizard-cleric" to "skill:religion 4 4") to "skill:religion 6 6",
        )

    @Test
    fun charactersOfVersion12OpenWithTheirEquipmentAndTheSameNumbers() =
        runTest {
            assertEquals(4, numbersOfV12.size)
            numbersOfV12.forEach { (name, expected) ->
                val sheet = load(name).model
                // Spells of a feat or species had no numbers of their own.
                val granted = sheet.grantedCasting.flatMap { listOf(it.saveDc.key, it.attackBonus.key) }
                val added = granted.map { StoredDecision.statKeyId(it) + " " }
                val now = expected.map { correctedSinceV12[name to it] ?: it }
                assertEquals(name, now, numbers(sheet).filterNot { line -> added.any(line::startsWith) })
            }
        }

    /** Written by the app 1.2 on a device, without a version as it did; what it showed is in the assertions. */
    @Test
    fun aFighterSavedByVersion12KeepsEverythingButTheForgottenDueling() =
        runTest {
            val document = checkNotNull(CharacterDocument.decode(fixture.resource("fighter-v1.2.json")))
            val sheet = fixture.load(document.toLog(), document.entryNames()).model

            assertEquals(1, document.version)
            assertEquals(listOf("16", "11"), listOf(sheet.armorClass, sheet.hitPoints).map { it.text })
            assertEquals(Coins(gold = 18), sheet.equipment.coins)
            assertEquals(
                listOf("Chain Mail", "Greatsword", "Flail", "Javelin", "Spear", "Shortbow"),
                sheet.equipment.items
                    .filter { it.inUse }
                    .map { it.name },
            )
            assertEquals(List(5) { "+4" }, sheet.attacks.map { it.attackBonus })
            // Version 1.2 gave every one of them +2: Dueling adds two more in one hand.
            assertEquals(listOf("2d6+2", "1d8+4", "1d6+4", "1d6+4", "1d6+2"), sheet.attacks.map { it.damage })
            assertEquals("1d8+2", sheet.attacks.single { it.name == "Spear" }.twoHandedDamage)
        }

    @Test
    fun theFirstChangeKeepsTheStartingEquipment() =
        runTest {
            val before = load("paladin-warlock").model
            val after = edited("paladin-warlock") { it.add(InventoryLine(0, "item:bag of holding|xdmg")) }.model

            assertEquals(before.equipment.items, after.equipment.items.dropLast(1))
            assertEquals(
                "Bag of Holding",
                after.equipment.items
                    .last()
                    .name,
            )
            assertEquals(before.armorClass, after.armorClass)
            assertEquals(before.attacks, after.attacks)
            assertEquals(before.equipment.coins, after.equipment.coins)
        }

    @Test
    fun anInventoryIsStoredWithTheCharacter() =
        runTest {
            val log = fixture.log("cleric-2014")
            val inventory =
                fixture
                    .load(log)
                    .rules
                    .inventoryOf(log)
                    .copy(coins = Coins(platinum = 3))

            val stored = CharacterDocument.of(log.withInventory(inventory), emptyMap()).encode()

            assertEquals(inventory, CharacterDocument.decode(stored)?.toLog()?.inventory)
        }

    // Worn and wielded

    @Test
    fun magicArmorAndARingChangeTheArmorClass() =
        runTest {
            // Chain mail 16 without a shield.
            assertEquals("16", load("unfinished").model.armorClass.text)
            val loaded =
                edited("unfinished") { inventory ->
                    val mail = inventory.lines.single { it.itemId == "item:chain mail|xphb" }
                    inventory
                        .edit(mail.key) { it.copy(inUse = false) }
                        .wear("item:+1 plate armor|xdmg")
                        .wear("item:+1 shield|xdmg")
                        .wear("item:ring of protection|xdmg", attuned = true)
                }

            assertEquals("${18 + 1 + 2 + 1 + 1}", loaded.model.armorClass.text)
            assertEquals(1, loaded.model.equipment.attuned)
            assertTrue(loaded.model.equipment.shieldWorn)
            val ring =
                loaded.model.equipment.items
                    .single { it.name == "Ring of Protection" }
            assertTrue(ring.requiresAttunement)
            assertEquals(SheetItemKind.Other, ring.kind)
            assertEquals(
                emptyList<RulesProblem>(),
                loaded.evaluation.problems.filterIsInstance<RulesProblem.Equipment>(),
            )
        }

    @Test
    fun aDefenderDoesNotCountItsMovableBonusAsArmorClass() =
        runTest {
            val plain = load("unfinished").model.armorClass.value
            val loaded = edited("unfinished") { it.wear("item:defender longsword|xdmg", attuned = true) }

            assertEquals(plain, loaded.model.armorClass.value)
            assertEquals("+7", loaded.attack("Defender Longsword").attackBonus)
        }

    @Test
    fun aPotionInUseChangesNoScore() =
        runTest {
            val before = load("unfinished").model.abilities
            val after = edited("unfinished") { it.wear("item:potion of hill giant strength|xdmg") }.model.abilities
            assertEquals(before, after)
        }

    @Test
    fun gauntletsChangeStrengthOnlyWhileAttuned() =
        runTest {
            fun score(sheet: CharacterSheetModel) =
                sheet.abilities
                    .first { it.ability == Ability.Strength }
                    .score.value
            val gauntlets = "item:gauntlets of ogre power|xdmg"
            assertEquals(15, score(edited("unfinished") { it.wear(gauntlets) }.model))
            val strong = edited("unfinished") { it.wear(gauntlets, attuned = true) }
            assertEquals(19, score(strong.model))
            assertEquals("2d6+4", strong.attack("Greatsword").damage)
        }

    @Test
    fun theRobeOfTheArchmagiIsAnArmorClassOfItsOwn() =
        runTest {
            val robe = edited("wizard-cleric") { it.wear("item:robe of the archmagi|xdmg", attuned = true) }.model
            val plain = load("wizard-cleric").model

            assertEquals(plain.armorClass.value + 5, robe.armorClass.value)
            assertEquals(
                plain.casting.map { it.saveDc.value + 2 },
                robe.casting.map { it.saveDc.value },
            )
        }

    @Test
    fun aRodOfThePactKeeperRaisesOnlyTheDcOfWarlockSpells() =
        runTest {
            val plain = load("paladin-warlock").model.casting
            val rod =
                edited(
                    "paladin-warlock",
                ) { it.wear("item:+2 rod of the pact keeper|xdmg", attuned = true) }.model.casting

            assertEquals(listOf("Paladin", "Warlock"), rod.map { it.source.name })
            assertEquals(plain.map { it.saveDc.value }.zip(listOf(0, 2), Int::plus), rod.map { it.saveDc.value })
            assertEquals(plain.map { it.attackBonus.value + 2 }, rod.map { it.attackBonus.value })
        }

    @Test
    fun theWeightIsWhatTheDataSays() =
        runTest {
            val equipment =
                edited("unfinished") {
                    Inventory(
                        listOf(
                            InventoryLine(1, "item:+1 plate armor|xdmg"),
                            InventoryLine(2, "item:longsword|xphb", quantity = 2),
                            InventoryLine(3, name = "Idol", weight = 0.5),
                        ),
                        Coins(gold = 25),
                    )
                }.model.equipment

            assertEquals(72, equipment.weight)
            assertEquals(listOf("65", "3", "0.5"), equipment.items.map { it.weight })
        }

    // Things the rules know nothing of

    @Test
    fun whatIsNotInTheContentIsStillListed() =
        runTest {
            val log =
                fixture.log("unfinished").withInventory(
                    Inventory(
                        listOf(
                            InventoryLine(1, "item:gone|hb", inUse = true, attuned = true),
                            InventoryLine(2, name = "Family sword", inUse = true, notes = "Rusty"),
                        ),
                    ),
                )
            val loaded = fixture.load(log, mapOf(EntryId("item:gone|hb") to "Lost Crown"))

            assertEquals(
                listOf("Lost Crown", "Family sword"),
                loaded.model.equipment.items
                    .map { it.name },
            )
            assertEquals(
                listOf(null, null),
                loaded.model.equipment.items
                    .map { it.entryId },
            )
            assertEquals(emptyList<SheetAttack>(), loaded.model.attacks)
            assertFalse(loaded.evaluation.problems.any { it is RulesProblem.UnknownReference })
        }

    @Test
    fun aMagicBeltMeetsNoPrerequisite() =
        runTest {
            val log = fixture.log("unfinished")
            val strong = log.withInventory(Inventory().wear("item:gauntlets of ogre power|xdmg", attuned = true))

            fun offered(loaded: SheetFixture.Loaded) =
                loaded.rules.choices.map { spec -> spec.id to spec.options.map { it.value } }
            assertEquals(offered(fixture.load(log)), offered(fixture.load(strong)))
        }

    // Attacks

    @Test
    fun damageCantripsAreAttacks() =
        runTest {
            // Wizard 5 / Cleric 3: level 8, so two dice.
            val sheet = load("wizard-cleric").model
            val cantrips = sheet.attacks.filter { it.kind == AttackKind.Cantrip }

            assertEquals(listOf("Chill Touch", "Fire Bolt", "Sacred Flame", "Toll the Dead"), cantrips.map { it.name })
            val (touch, bolt, flame) = cantrips
            assertEquals("2d10" to "necrotic", touch.damage to touch.damageType)
            assertEquals("+7", bolt.attackBonus)
            assertNull(bolt.save)
            assertEquals(Ability.Dexterity, flame.save)
            assertEquals(
                sheet.casting
                    .first { it.source.name == "Cleric" }
                    .saveDc.text,
                flame.attackBonus,
            )
        }

    @Test
    fun agonizingBlastAddsCharismaToEachBeam() =
        runTest {
            val log = fixture.log("paladin-warlock")
            val plain = fixture.load(log).attack("Eldritch Blast")
            val slot = ChoiceId("class:warlock|xphb#slot:Eldritch Invocations:2")
            val agonizing = "optfeature:agonizing blast|xphb"
            val improved =
                fixture
                    .load(
                        log + Decision.MakeChoice(slot, listOf(agonizing, "optfeature:pact of the blade|xphb")) +
                            Decision.MakeChoice(ChoiceId("$agonizing#cantrip"), listOf("spell:eldritch blast|xphb")),
                    ).attack("Eldritch Blast")

            assertEquals(2, plain.beams)
            assertEquals("1d10" to "1d10+3", plain.damage to improved.damage)
        }

    @Test
    fun potentSpellcastingAddsWisdomToTheCantripsOfItsClass() =
        runTest {
            val cleric = "class:cleric|xphb"
            val base = fixture.log("wizard-cleric")
            val seven = base.copy(decisions = base.decisions + List(4) { Decision.GainClassLevel(cleric) })
            val strikes = ChoiceId("classfeature:blessed strikes|cleric|xphb|7|xphb#option")

            fun damage(loaded: SheetFixture.Loaded) =
                listOf("Sacred Flame", "Fire Bolt").map { loaded.attack(it).damage }
            assertEquals(
                listOf("3d8", "3d10"),
                damage(fixture.load(seven + Decision.MakeChoice(strikes, listOf("Divine Strike")))),
            )
            // Wisdom 15; the wizard's cantrip gains nothing.
            assertEquals(
                listOf("3d8+2", "3d10"),
                damage(fixture.load(seven + Decision.MakeChoice(strikes, listOf("Potent Spellcasting")))),
            )
        }

    @Test
    fun featSpellsHaveTheirOwnNumbers() =
        runTest {
            val sheet = load("wizard-cleric").model

            val feat = sheet.grantedCasting.single()
            assertEquals("Magic Initiate; Wizard", feat.source.name)
            val illusion = sheet.spells.flatMap { it.spells }.single { it.entry.name == "Minor Illusion" }
            assertEquals(feat, illusion.grantedBy)
            val bolt = sheet.spells.flatMap { it.spells }.single { it.entry.name == "Fire Bolt" }
            assertNull(bolt.grantedBy)
            assertTrue(sheet.numbers.any { it.key == feat.saveDc.key })
        }

    private fun CharacterLog.withAttacks(attacks: Decision.SetAttacks) = copy(decisions = decisions + attacks)

    @Test
    fun anAttackIsCorrectedOrAddedByHand() =
        runTest {
            val log =
                fixture.log("unfinished").withAttacks(
                    Decision.SetAttacks(
                        corrections = mapOf("item:flail|xphb" to AttackText(toHit = "+9")),
                        added = listOf(AttackText("Claws", "+4", "1d6+2", "slashing")),
                    ),
                )
            val loaded = fixture.load(log)

            val flail = loaded.attack("Flail")
            assertEquals("+9", flail.attackBonus)
            assertEquals("1d8+2", flail.damage)
            assertEquals("+4", flail.computed?.attackBonus)
            val claws = loaded.attack("Claws")
            assertEquals(listOf("+4", "1d6+2", "slashing"), listOf(claws.attackBonus, claws.damage, claws.damageType))
            assertEquals(AttackKind.ByHand, claws.kind)
            assertNotNull(claws.correction)
        }

    @Test
    fun aWeaponWithANameOfItsOwnAttacksUnderIt() =
        runTest {
            val loaded =
                edited("paladin-warlock") { inventory ->
                    val sword = inventory.lines.single { it.itemId == "item:longsword|xphb" }
                    inventory.edit(sword.key) { it.copy(name = "Dawnbringer") }
                }

            val sword = loaded.attack("Dawnbringer")
            assertEquals(EntryId("item:longsword|xphb"), sword.entryId)
            assertEquals("Sap", sword.mastery)
        }

    @Test
    fun aMasteredKindOfWeaponIsMasteredInItsMagicVersions() =
        runTest {
            val loaded = edited("paladin-warlock") { it.wear("item:+1 longsword|xdmg") }

            assertEquals("Sap", loaded.attack("+1 Longsword").mastery)
            assertTrue(loaded.attack("+1 Longsword").proficient)
        }
}
