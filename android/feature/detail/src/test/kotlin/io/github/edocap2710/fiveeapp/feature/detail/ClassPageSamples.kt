package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.ListItem

/** A small Paladin shaped like a contract §4.3 class body, with its subclasses, for class page tests. */
internal object ClassPageSamples {
    val layOnHands = EntryId("classfeature:lay on hands|paladin|xphb|1|xphb")
    val channelDivinity = EntryId("classfeature:channel divinity|paladin|xphb|3|xphb")
    val paladinSubclass = EntryId("classfeature:paladin subclass|paladin|xphb|3|xphb")
    val extraAttack = EntryId("classfeature:extra attack|paladin|xphb|5|xphb")
    val subclassFeature = EntryId("classfeature:subclass feature|paladin|xphb|7|xphb")

    val devotion = EntryId("subclass:devotion|paladin|xphb|xphb")
    val devotionWow = EntryId("subclass:devotion|paladin|xphb|wow")
    val glory = EntryId("subclass:glory|paladin|xphb|xphb")

    val sacredWeapon = EntryId("subclassfeature:sacred weapon|paladin|xphb|devotion|xphb|3|xphb")
    val auraOfDevotion = EntryId("subclassfeature:aura of devotion|paladin|xphb|devotion|xphb|7|xphb")

    val progression = Block.Table(caption = listOf(Inline.Text("Paladin")))
    val hitPoints = Block.Section(title = listOf(Inline.Text("Hit Points")), blocks = listOf(paragraph("1d10")))

    val features =
        listOf(layOnHands, channelDivinity, paladinSubclass, extraAttack, subclassFeature).map {
            section("classfeature", it)
        }

    val classFeatures = Block.Section(title = listOf(Inline.Text(ClassLayout.CLASS_FEATURES)), blocks = features)

    val subclassList =
        Block.Section(
            title = listOf(Inline.Text(ClassLayout.SUBCLASSES)),
            blocks =
                listOf(
                    Block.ListBlock(
                        items =
                            listOf(devotion, devotionWow, glory).map { id ->
                                ListItem(blocks = listOf(Block.Paragraph(listOf(link("subclass", id)))))
                            },
                    ),
                ),
        )

    val classBlocks = listOf(progression, hitPoints, classFeatures, subclassList)

    val featureLevels =
        mapOf(layOnHands to 1, channelDivinity to 3, paladinSubclass to 3, extraAttack to 5, subclassFeature to 7)

    val devotionIntro = paragraph("Uphold justice.")
    val sacredWeaponSection = section("subclassfeature", sacredWeapon)
    val auraSection = section("subclassfeature", auraOfDevotion)
    val devotionBlocks = listOf(devotionIntro, sacredWeaponSection, auraSection)
    val devotionLevels = mapOf(sacredWeapon to 3, auraOfDevotion to 7)

    val subclassRows =
        listOf(
            row(
                "Oath of Devotion",
                EntryVersion(devotion, "XPHB", Edition.Modern),
                EntryVersion(devotionWow, "WoW", Edition.Modern),
            ),
            row("Oath of Glory", EntryVersion(glory, "XPHB", Edition.Modern)),
        )

    fun row(
        name: String,
        vararg versions: EntryVersion,
    ) = EntrySummary(
        id = versions.first().id,
        kind = Kind.Subclass,
        name = name,
        source = versions.first().source,
        subtitle = "Paladin Subclass",
        versions = versions.toList(),
    )

    fun paragraph(text: String) = Block.Paragraph(listOf(Inline.Text(text)))

    fun link(
        kind: String,
        id: EntryId,
    ) = Inline.Link(kind, id, listOf(Inline.Text(id.value)))

    fun section(
        kind: String,
        id: EntryId,
    ) = Block.Section(title = listOf(link(kind, id)), level = 1, blocks = listOf(paragraph(id.value)))
}
