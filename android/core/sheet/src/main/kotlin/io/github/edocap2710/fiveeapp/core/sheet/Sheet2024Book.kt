package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.Skill

/**
 * The 2024 sheet as printed in the Player's Handbook (D&D Beyond offers it as `DnD_2024_Character-Sheet.pdf`, without
 * fields) in a widespread copy with form fields added: 2 pages of 603 x 774 pt, 400 fields.
 *
 * Its field names are opaque (`text_1imkp`) but start with a unique number, used below as the field id; what each id
 * is was identified by page and rectangle on rendered pages. The spellcasting ability line and the "Total" column
 * of the spell slots have no field, so those are drawn on the page ([TextTarget.PageText]).
 */
internal object Sheet2024Book {
    private const val BIG_NUMBER = 16f
    private const val NUMBER = 12f

    /** Small enough for most cells of the spell list, so its rows look alike. */
    private const val SPELL_CELL = 8f
    private const val SPELL_PAGE = 1

    /** Outer edge of the printed proficiency circles, so that the dot covers them. */
    private const val PROFICIENCY_CIRCLE_RADIUS = 3.6f

    /** Every field of the sheet; [id] extracts the leading number. */
    private val names: Map<Int, String> =
        listOf(
            "text_1imkp",
            "text_2qgox",
            "text_3bfkv",
            "text_4deth",
            "text_5mocb",
            "text_6agjh",
            "text_7lehl",
            "text_8bjml",
            "text_9efgi",
            "text_10mexx",
            "text_11dcsb",
            "text_12kvai",
            "text_13wrft",
            "text_14lvnq",
            "text_15cqja",
            "text_16wgea",
            "text_17vpmg",
            "text_18ruyf",
            "text_19lqwv",
            "text_20zbar",
            "text_21kabi",
            "text_22bxjy",
            "text_23ewgq",
            "text_24rqar",
            "text_25blbj",
            "text_26ccgh",
            "text_27jhio",
            "text_28owjh",
            "text_54bfgy",
            "text_55nptn",
            "text_56ksru",
            "text_57bjob",
            "text_58zoel",
            "text_59mfqs",
            "text_60zpuk",
            "text_61knsn",
            "text_62yaan",
            "text_63uhiv",
            "text_64odvk",
            "text_65hnhb",
            "text_66djlf",
            "text_67cr",
            "text_68bipd",
            "text_69srmm",
            "text_70obrk",
            "text_71pflk",
            "text_72gnbq",
            "text_73cwxt",
            "text_74rkfi",
            "text_75pauh",
            "text_76vfsc",
            "text_77nads",
            "checkbox_78ywrl",
            "checkbox_79gwxi",
            "checkbox_80xjpq",
            "checkbox_81xqwc",
            "checkbox_82wlwz",
            "checkbox_83uays",
            "checkbox_84cpmm",
            "checkbox_85xlev",
            "checkbox_86iksy",
            "checkbox_87keam",
            "checkbox_88iabv",
            "textarea_89gsxf",
            "textarea_90mfnr",
            "textarea_91jawi",
            "textarea_92aaks",
            "textarea_93szqe",
            "textarea_94ci",
            "text_95mtme",
            "text_96nzoa",
            "text_97iydj",
            "text_98wnad",
            "text_99bdzl",
            "text_100zmbl",
            "text_101ohoi",
            "text_102yibj",
            "text_103rlae",
            "text_104qwkw",
            "text_105gvuz",
            "text_106vkdo",
            "text_107qvwl",
            "text_108aybq",
            "text_109slbn",
            "text_110lbdh",
            "text_111ubex",
            "text_112omg",
            "text_113tpwa",
            "text_114lhuk",
            "text_115pcxn",
            "text_116sohv",
            "text_117fabc",
            "text_118cokl",
            "checkbox_119phvx",
            "checkbox_120drb",
            "checkbox_121xgrv",
            "checkbox_122zffm",
            "checkbox_123smy",
            "checkbox_124zscb",
            "checkbox_125msvq",
            "checkbox_126dqaq",
            "checkbox_127neck",
            "checkbox_128cefr",
            "checkbox_129tlov",
            "checkbox_130ukqx",
            "checkbox_131jtbq",
            "checkbox_132oesm",
            "checkbox_133fsnv",
            "checkbox_134uxes",
            "checkbox_135smcx",
            "checkbox_136eqsh",
            "checkbox_137bkvv",
            "checkbox_138hfaf",
            "checkbox_139xewc",
            "checkbox_140asxv",
            "checkbox_141tzzj",
            "checkbox_142llnt",
            "checkbox_143wmsd",
            "checkbox_144ypdo",
            "checkbox_145rsbk",
            "checkbox_146rcj",
            "checkbox_147dpvm",
            "checkbox_148pgfy",
            "checkbox_149fdie",
            "checkbox_150mpij",
            "checkbox_151rogi",
            "checkbox_152mibc",
            "checkbox_153ylth",
            "checkbox_154nskw",
            "checkbox_155igkk",
            "checkbox_156dpdh",
            "checkbox_157mcmr",
            "checkbox_158tnpw",
            "checkbox_159ykcu",
            "checkbox_160leix",
            "checkbox_161puyr",
            "checkbox_162tygu",
            "checkbox_163waps",
            "checkbox_164vghx",
            "checkbox_165zsg",
            "checkbox_166rrhd",
            "checkbox_167ftoe",
            "checkbox_168wqfx",
            "checkbox_169vree",
            "checkbox_170xhdq",
            "checkbox_171wuib",
            "checkbox_172yxmq",
            "checkbox_173fcki",
            "checkbox_174ux",
            "checkbox_175jjkg",
            "checkbox_176hwey",
            "checkbox_177gcrg",
            "checkbox_178mfym",
            "checkbox_179rogc",
            "checkbox_180wozz",
            "checkbox_181xloo",
            "checkbox_182fzje",
            "checkbox_183jbbp",
            "checkbox_184cqbx",
            "checkbox_185eyvk",
            "checkbox_186byvu",
            "checkbox_187vtmi",
            "checkbox_188nykl",
            "checkbox_189xfur",
            "checkbox_190psyl",
            "checkbox_191mrty",
            "checkbox_192mbn",
            "checkbox_193lbfy",
            "checkbox_194dlof",
            "checkbox_195knvm",
            "checkbox_196zsjg",
            "checkbox_197btgs",
            "checkbox_198ylpb",
            "checkbox_199bnrg",
            "checkbox_200yvql",
            "checkbox_201blxv",
            "checkbox_202etpy",
            "checkbox_203kayy",
            "checkbox_204fvv",
            "checkbox_205vyoc",
            "checkbox_206bbas",
            "checkbox_207eqsq",
            "checkbox_208szzi",
            "checkbox_209cyju",
            "checkbox_210kdhg",
            "checkbox_211ytvj",
            "checkbox_212askh",
            "checkbox_213mjyz",
            "checkbox_214apke",
            "checkbox_215jxzh",
            "checkbox_216apsx",
            "checkbox_217iidt",
            "checkbox_218yxjn",
            "checkbox_219bduk",
            "checkbox_220gshh",
            "checkbox_221jhtt",
            "checkbox_222vhxa",
            "checkbox_223shy",
            "checkbox_224zwyr",
            "checkbox_225xkfx",
            "checkbox_226hdqs",
            "checkbox_227ktzl",
            "checkbox_228tcym",
            "checkbox_229denx",
            "checkbox_230hvot",
            "checkbox_231dimi",
            "checkbox_232djkv",
            "checkbox_233cbqw",
            "checkbox_234tauj",
            "checkbox_235ofts",
            "checkbox_236shat",
            "checkbox_237xylb",
            "checkbox_238izpl",
            "checkbox_239oups",
            "checkbox_240szbj",
            "checkbox_241yngw",
            "checkbox_242wdhz",
            "checkbox_243yotb",
            "checkbox_244wrfp",
            "checkbox_245mnu",
            "checkbox_246hqns",
            "checkbox_247lffe",
            "checkbox_248scbg",
            "checkbox_249voxf",
            "checkbox_250mjvi",
            "checkbox_251dtie",
            "checkbox_252naxc",
            "checkbox_253mbyq",
            "checkbox_254ypds",
            "checkbox_255ltdr",
            "checkbox_256gnfj",
            "checkbox_257pzgq",
            "checkbox_258imyr",
            "textarea_259fnwq",
            "textarea_260nudr",
            "text_262lxdq",
            "text_263nbcj",
            "text_264exxd",
            "text_265qztg",
            "text_266ykte",
            "text_267yykj",
            "text_268lycv",
            "text_269bzjf",
            "text_270axdp",
            "text_271dmmw",
            "text_272rsuk",
            "textarea_273pluw",
            "textarea_274seuz",
            "text_275cexd",
            "text_276tnnb",
            "text_277ozpu",
            "text_278naaw",
            "text_279pbow",
            "text_280sjlk",
            "text_281pirp",
            "text_282ncxo",
            "text_283dvfl",
            "text_284xpfb",
            "text_285hhix",
            "text_286sxcn",
            "text_287swf",
            "text_288woyc",
            "text_289qjuu",
            "text_290yetj",
            "text_291kfeq",
            "text_292feom",
            "text_293caxd",
            "text_294mbxc",
            "text_295mhkj",
            "text_296nuzy",
            "text_297ormh",
            "text_298dend",
            "text_299jfya",
            "text_300sbgt",
            "text_301jjge",
            "text_302sawd",
            "text_303lxiz",
            "text_304nwpr",
            "text_305gycb",
            "text_306noh",
            "text_307kiz",
            "text_308oany",
            "text_309vlmr",
            "text_310iatm",
            "text_311eska",
            "text_312trhs",
            "text_313jros",
            "text_314gyue",
            "text_315plkl",
            "text_316ndrn",
            "text_317gkbw",
            "text_318ogf",
            "text_319huqd",
            "text_320kzak",
            "text_321ucnv",
            "text_322wcdj",
            "text_323kmpj",
            "text_324jzvi",
            "text_325xpvz",
            "text_326ydhp",
            "text_327kpws",
            "text_328uom",
            "text_329yurm",
            "text_330jyte",
            "text_331jfme",
            "text_332xoqp",
            "text_333ekrb",
            "text_334zias",
            "text_335znlw",
            "text_336ipws",
            "text_337wzyu",
            "text_338ytza",
            "text_339arfm",
            "text_340ccjc",
            "text_341ifjx",
            "text_342porh",
            "text_343pgkv",
            "text_344avnr",
            "text_345dqn",
            "text_346kmra",
            "text_347zdgy",
            "text_348rbre",
            "text_349jhxa",
            "text_350bvre",
            "text_351cwtu",
            "text_352kpni",
            "text_353ealo",
            "text_354rrdf",
            "text_355thdu",
            "text_356jgbg",
            "text_357fywm",
            "text_358ttbz",
            "text_359sdzx",
            "text_360qkby",
            "text_361zakc",
            "text_362lmcs",
            "text_363wmjv",
            "text_364cpss",
            "text_365zoza",
            "text_366kvbn",
            "text_367lrli",
            "text_368gjzj",
            "text_369ncpf",
            "text_370fitk",
            "text_371nwgj",
            "text_372pdui",
            "text_373ldhy",
            "text_374zkkr",
            "text_375zhpt",
            "text_376igdr",
            "text_377akvu",
            "text_378ongo",
            "text_379isil",
            "text_380vqyg",
            "text_381ozpu",
            "text_382pvih",
            "text_383fvoy",
            "text_384nbpp",
            "text_385otxt",
            "text_386cqq",
            "text_387rwzj",
            "text_388fzpy",
            "text_389njna",
            "text_390xssq",
            "text_391ujd",
            "text_392jwxs",
            "text_393yigx",
            "text_394kcfb",
            "text_395sjli",
            "text_396fpbx",
            "text_397ytaj",
            "text_398joio",
            "text_399zzff",
            "text_400jtrv",
            "text_401evaj",
            "text_402rmvx",
            "text_403alrh",
            "text_404cd",
            "text_405dpvo",
            "text_406wdqh",
            "text_407rgml",
            "text_408ekxz",
            "text_409bfis",
            "text_410ntrj",
            "text_411ozsg",
            "text_412awsp",
            "text_413nmfu",
            "text_414zrqc",
            "text_415wftz",
            "text_416aaoo",
            "text_417ssbh",
            "text_418ffqz",
            "text_419cgqy",
            "text_420inil",
            "text_421kyai",
            "text_422beva",
            "text_423zfql",
            "text_424reea",
            "text_425sosz",
            "text_427aebp",
        ).associateBy(::id)

    /** The field number of a field name such as `checkbox_119phvx`. */
    fun id(name: String): Int = name.substringAfter('_').takeWhile(Char::isDigit).toInt()

    private fun name(id: Int): String = checkNotNull(names[id]) { "no field $id on the 2024 sheet" }

    private fun box(
        id: Int,
        align: TextAlign? = null,
        maxFontSize: Float? = null,
    ) = listOf(TextTarget.Box(name(id), align, maxFontSize))

    private fun number(
        id: Int,
        maxFontSize: Float = NUMBER,
    ) = box(id, TextAlign.Center, maxFontSize)

    /** Check box [id] with its on-state; the sheet uses a different state name per group of boxes. */
    private fun check(id: Int): MarkTarget.CheckBox {
        val onState =
            when (id) {
                in 78..81 -> "Yes_priu"
                in 82..88 -> "Yes_sceo"
                in 119..192 -> "Yes_lyky"
                in 193..244 -> "Yes_xpyh"
                in 245..255 -> "Yes_hqrv"
                in 256..258 -> "Yes_hlfw"
                else -> error("field $id is not a check box")
            }
        return MarkTarget.CheckBox(name(id), onState)
    }

    /** Proficiency check box [id], drawn as a dot: the boxes of the form sit beside the printed circles. */
    private fun dot(id: Int): MarkTarget.CheckBox {
        val (x, y) = checkNotNull(proficiencyCircles[id]) { "no printed circle for field $id" }
        return check(id).copy(circle = PrintedCircle(x, y, PROFICIENCY_CIRCLE_RADIUS))
    }

    /** Proficiency check box -> centre of the circle printed under it. */
    private val proficiencyCircles =
        mapOf(
            119 to (127.76f to 585.89f),
            120 to (127.76f to 566.32f),
            121 to (127.76f to 552.28f),
            122 to (127.76f to 538.24f),
            123 to (127.76f to 524.2f),
            124 to (127.76f to 510.16f),
            125 to (21.59f to 508.54f),
            126 to (21.59f to 488.98f),
            127 to (21.5f to 390.75f),
            128 to (21.5f to 371.18f),
            129 to (21.5f to 357.14f),
            130 to (21.5f to 343.1f),
            131 to (21.59f to 244.88f),
            245 to (127.76f to 411.99f),
            246 to (127.76f to 392.42f),
            247 to (127.76f to 378.38f),
            248 to (127.76f to 364.34f),
            249 to (127.76f to 350.3f),
            250 to (127.76f to 336.26f),
            251 to (127.76f to 238.05f),
            252 to (127.76f to 218.48f),
            253 to (127.76f to 204.44f),
            254 to (127.76f to 190.4f),
            255 to (127.76f to 176.36f),
        )

    /** Ability -> (modifier, score, save proficiency box, save bonus). */
    private val abilityFields =
        mapOf(
            Ability.Strength to listOf(17, 23, 125, 60),
            Ability.Dexterity to listOf(18, 26, 127, 68),
            Ability.Constitution to listOf(21, 28, 131, 72),
            Ability.Intelligence to listOf(19, 24, 119, 54),
            Ability.Wisdom to listOf(20, 25, 245, 62),
            Ability.Charisma to listOf(22, 27, 251, 73),
        )

    /** Skill -> (proficiency box, bonus). */
    private val skillFields =
        mapOf(
            Skill.Athletics to (126 to 61),
            Skill.Acrobatics to (128 to 69),
            Skill.SleightOfHand to (129 to 70),
            Skill.Stealth to (130 to 71),
            Skill.Arcana to (120 to 55),
            Skill.History to (121 to 56),
            Skill.Investigation to (122 to 57),
            Skill.Nature to (123 to 58),
            Skill.Religion to (124 to 59),
            Skill.AnimalHandling to (246 to 63),
            Skill.Insight to (247 to 64),
            Skill.Medicine to (248 to 65),
            Skill.Perception to (249 to 66),
            Skill.Survival to (250 to 67),
            Skill.Deception to (252 to 74),
            Skill.Intimidation to (253 to 75),
            Skill.Performance to (254 to 76),
            Skill.Persuasion to (255 to 77),
        )

    private const val ATTACK_ROWS = 6
    private const val SPELL_ROWS = 30
    private const val ATTUNEMENT_SLOTS = 3

    /** Expended-slot check boxes per spell level. */
    private val slotMarks =
        mapOf(
            1 to (133..136),
            2 to (137..139),
            3 to (140..142),
            4 to (143..145),
            5 to (146..148),
            6 to (149..150),
            7 to (151..152),
            8 to (153..153),
            9 to (154..154),
        )

    /** The blank "Total" line of each spell slot level (three columns of three levels). */
    private fun slotTotalRect(level: Int): PdfRect {
        val columns = listOf(181.8f to 196.2f, 269.9f to 284.3f, 348.4f to 362.8f)
        val lines = listOf(679.7f, 665.6f, 651.6f)
        val (x0, x1) = columns[(level - 1) / 3]
        val line = lines[(level - 1) % 3]
        return PdfRect(x0, line + 0.5f, x1, line + 9.5f)
    }

    /** The blank line above "Spellcasting ability". */
    private val spellcastingAbilityRect = PdfRect(26f, 742.5f, 133f, 756f)

    /** Spell list row -> (concentration, ritual, material) boxes; row 22 has them in reverse id order. */
    private fun spellTagBoxes(row: Int): List<Int> {
        val first = 155 + 3 * row
        val boxes = listOf(first, first + 1, first + 2)
        return if (row == 22) boxes.reversed() else boxes
    }

    val template: SheetTemplate by lazy { SheetTemplate(SheetLayout.Sheet2024Book, texts(), marks(), emptyMap()) }

    private fun texts(): Map<SheetField.Text, List<TextTarget>> =
        buildMap {
            put(SheetText.CharacterName, box(1))
            put(SheetText.Background, listOf(TextTarget.Column(name(2), 0f, 0.53f)))
            put(SheetText.Class, listOf(TextTarget.Column(name(2), 0.55f, 1f)))
            put(SheetText.Species, listOf(TextTarget.Column(name(3), 0f, 0.53f)))
            put(SheetText.Subclass, listOf(TextTarget.Column(name(3), 0.55f, 1f)))
            put(SheetText.Level, number(4, BIG_NUMBER))
            put(SheetText.ExperiencePoints, number(5))
            put(SheetText.ArmorClass, number(6, BIG_NUMBER))
            put(SheetText.ShieldBonus, number(7))
            put(SheetText.HitPointsCurrent, number(8, BIG_NUMBER))
            put(SheetText.HitPointMaximum, number(9, BIG_NUMBER))
            put(SheetText.HitPointsTemporary, number(10, BIG_NUMBER))
            put(SheetText.HitDiceSpent, number(11))
            put(SheetText.HitDiceTotal, number(12))
            put(SheetText.ProficiencyBonus, number(427, BIG_NUMBER))
            put(SheetText.Initiative, number(13, BIG_NUMBER))
            put(SheetText.Speed, listOf(TextTarget.Box(name(14), TextAlign.Center, NUMBER, stacked = true)))
            put(SheetText.Size, number(15))
            put(SheetText.PassivePerception, number(16, BIG_NUMBER))
            abilityFields.forEach { (ability, ids) ->
                put(AbilityModifier(ability), number(ids[0], BIG_NUMBER))
                put(AbilityScore(ability), number(ids[1]))
                put(SavingThrowBonus(ability), number(ids[3]))
            }
            skillFields.forEach { (skill, ids) -> put(SkillBonus(skill), number(ids.second)) }
            put(SheetText.WeaponProficiencies, box(89))
            put(SheetText.ToolProficiencies, box(90))
            for (row in 0 until ATTACK_ROWS) {
                put(AttackCell(row, AttackColumn.Name), box(95 + row))
                put(AttackCell(row, AttackColumn.AttackBonus), number(101 + row))
                put(AttackCell(row, AttackColumn.Damage), box(107 + row))
                put(AttackCell(row, AttackColumn.Notes), box(113 + row))
            }
            put(SheetText.ClassFeatures, listOf(TextTarget.Flow(listOf(name(93), name(94)))))
            put(SheetText.SpeciesTraits, box(91))
            put(SheetText.Feats, box(92))
            put(
                SheetText.SpellcastingAbility,
                listOf(TextTarget.PageText(SPELL_PAGE, spellcastingAbilityRect, TextAlign.Left)),
            )
            put(SheetText.SpellcastingModifier, number(270, BIG_NUMBER))
            put(SheetText.SpellSaveDc, number(271, BIG_NUMBER))
            put(SheetText.SpellAttackBonus, number(272, BIG_NUMBER))
            for (level in 1..9) {
                put(SpellSlotsTotal(level), listOf(TextTarget.PageText(SPELL_PAGE, slotTotalRect(level))))
            }
            for (row in 0 until SPELL_ROWS) {
                put(SpellListCell(row, SpellColumn.Level), number(276 + row, SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Name), box(306 + row, maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.CastingTime), box(336 + row, maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Range), box(366 + row, maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Notes), box(396 + row, maxFontSize = SPELL_CELL))
            }
            put(SheetText.Appearance, box(273))
            put(SheetText.Backstory, box(274))
            put(SheetText.Alignment, box(275))
            put(SheetText.Languages, box(259))
            put(SheetText.Equipment, box(260))
            for (slot in 0 until ATTUNEMENT_SLOTS) put(AttunedItem(slot), box(262 + slot))
            put(SheetText.CopperPieces, number(265))
            put(SheetText.SilverPieces, number(266))
            put(SheetText.ElectrumPieces, number(267))
            put(SheetText.GoldPieces, number(268))
            put(SheetText.PlatinumPieces, number(269))
        }

    private fun marks(): Map<SheetField.Mark, MarkTarget> =
        buildMap {
            put(SheetMark.ShieldEquipped, check(82))
            put(SheetMark.Inspiration, check(132))
            for (index in 0..2) {
                put(DeathSaveSuccess(index), check(83 + index))
                put(DeathSaveFailure(index), check(86 + index))
            }
            abilityFields.forEach { (ability, ids) -> put(SavingThrowProficiency(ability), dot(ids[2])) }
            skillFields.forEach { (skill, ids) -> put(SkillProficiency(skill), dot(ids.first)) }
            ArmorTraining.entries.forEach { training -> put(ArmorTrainingMark(training), check(78 + training.ordinal)) }
            slotMarks.forEach { (level, ids) ->
                ids.forEachIndexed { index, id -> put(SpellSlotExpendedMark(level, index), check(id)) }
            }
            for (row in 0 until SPELL_ROWS) {
                spellTagBoxes(row).forEachIndexed { index, id ->
                    put(SpellListTag(row, SpellTag.entries[index]), check(id))
                }
            }
            for (slot in 0 until ATTUNEMENT_SLOTS) put(AttunedItemMark(slot), check(256 + slot))
        }
}
