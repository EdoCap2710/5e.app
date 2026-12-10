package io.github.edocap2710.fiveeapp.core.render

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.header.Header

/**
 * Sample bodies and headers in the contract's JSON (`docs/data-format.md` sections 4 and 5), shared by the
 * previews and the tests so that both exercise the real wire format.
 */
internal object Samples {
    /** Excerpts of Fireball (XPHB) in the shape of contract section 4.2 and 4.3. */
    val fireballBody: Body by lazy { FiveeJson.decodeFromString(FIREBALL_BODY) }

    /** Fireball's header, contract section 5.3. */
    val fireballHeader: Header by lazy { FiveeJson.decodeFromString(FIREBALL_HEADER) }

    /** A monster header with ability scores, contract section 5.2. */
    val monsterHeader: Header by lazy { FiveeJson.decodeFromString(MONSTER_HEADER) }

    /** One of every block and span, with nesting. */
    val kitchenSink: Body by lazy { FiveeJson.decodeFromString(KITCHEN_SINK) }

    private const val FIREBALL_BODY = """
{"blocks":[
{"t":"p","c":["A bright streak flashes from you to a point you choose within range and then blossoms with a low roar into a fiery explosion. Each creature in a 20-foot-radius ",{"t":"a","k":"variantrule","id":"variantrule:sphere [area of effect]|xphb","c":["Sphere"]}," centered on that point makes a Dexterity saving throw, taking ",{"t":"dice","c":["8d6"],"e":"8d6"}," Fire damage on a failed save or half as much damage on a successful one."]},
{"t":"p","c":["Flammable objects in the area that aren't being worn or carried start burning."]},
{"t":"sec","title":["Using a Higher-Level Spell Slot"],"style":"run","lvl":2,"b":[
 {"t":"p","c":["The damage increases by ",{"t":"dice","c":["1d6"],"e":"1d6","scale":{"base":"8d6","levels":[4,5,6,7,8,9],"step":"1d6"}}," for each spell slot level above 3."]}]}
]}"""

    private const val FIREBALL_HEADER = """
{"subtitle":["Level 3 Evocation"],
 "fields":[
  {"k":"time","v":["Action"]},
  {"k":"range","v":["150 feet"]},
  {"k":"components","v":["V, S, M (a ball of bat guano and sulfur)"]},
  {"k":"duration","v":["Instantaneous"]},
  {"k":"classes","v":[{"t":"a","k":"class","id":"class:sorcerer|xphb","c":["Sorcerer"]},", ",
                      {"t":"a","k":"class","id":"class:wizard|xphb","c":["Wizard"]},", ",
                      {"t":"a","k":"class","id":"class:evoker|wow","c":["Evoker"]},", ",
                      {"t":"a","k":"class","id":"class:mage|wow","c":["Mage"]}]}]}"""

    private const val MONSTER_HEADER = """
{"subtitle":["Large Monstrosity, Unaligned"],
 "fields":[
  {"k":"ac","v":["14"]},
  {"k":"hp","v":["45 (",{"t":"dice","c":["6d10 + 12"],"e":"6d10+12"},")"]},
  {"k":"speed","v":["30 ft., climb 30 ft."]},
  {"k":"skills","v":["Perception +5"]},
  {"k":"senses","v":["darkvision 60 ft., passive Perception 15"]},
  {"k":"languages","v":["Common, Draconic"]},
  {"k":"cr","v":["2 (XP 450)"]},
  {"k":"homebrewKey","v":["An unknown key shows its own name."]}],
 "abilities":{"str":{"score":21,"mod":5,"save":"+9"},"dex":{"score":9,"mod":-1},"con":{"score":17,"mod":3,"save":"+7"},
              "int":{"score":7,"mod":-2},"wis":{"score":12,"mod":1},"cha":{"special":["varies"]}}}"""

    private const val KITCHEN_SINK = """
{"blocks":[
{"t":"sec","title":["Chapter Heading"],"style":"h","lvl":0,"b":[
 {"t":"p","c":["Plain text with ",{"t":"b","c":["bold"]},", ",{"t":"i","c":["italic"]},", ",{"t":"u","c":["underline"]},", ",{"t":"s","c":["strike"]},", x",{"t":"sup","c":["2"]}," and H",{"t":"sub","c":["2"]},"O, ",{"t":"code","c":["code"]},", ",{"t":"sc","c":["small caps"]},", ",{"t":"note","c":["a note"]},", ",{"t":"url","href":"https://example.com","c":["a web link"]}," and ",{"t":"b","c":["bold with ",{"t":"i","c":["nested italic"]}]},"."]},
 {"t":"sec","title":["Section"],"style":"h","lvl":1,"b":[
  {"t":"p","c":["A level-one heading above this paragraph."]},
  {"t":"sec","title":["Subsection"],"style":"h","lvl":2,"b":[
   {"t":"p","c":["Level two. Roll ",{"t":"dice","c":["2d6 × 1,000"],"e":"2d6","mul":1000}," gp or an attack at ",{"t":"dice","c":["+7"],"e":"1d20+7","mode":"d20"},"."]}]},
  {"t":"sec","title":["Run-in title"],"style":"run","lvl":2,"b":[
   {"t":"p","c":["The title is bold italic at the start of this paragraph."]}]},
  {"t":"sec","title":["Hit:"],"style":"run","lvl":3,"b":[
   {"t":"p","c":["A title that already ends in a colon gets no period."]}]}]}]},
{"t":"list","style":"bullet","items":[
 {"b":[{"t":"p","c":["First bullet"]}]},
 {"b":[{"t":"p","c":["Second bullet with a nested list"]},{"t":"list","style":"bullet","items":[
   {"b":[{"t":"p","c":["Nested bullet"]},{"t":"list","style":"bullet","items":[{"b":[{"t":"p","c":["Deeper bullet"]}]}]}]}]}]}]},
{"t":"list","style":"plain","items":[{"b":[{"t":"p","c":["A plain list item without a marker."]}]},{"b":[{"t":"p","c":["Another one."]}]}]},
{"t":"list","style":"hang","items":[
 {"title":["At will:"],"b":[{"t":"p","c":[{"t":"a","k":"spell","id":"spell:light|xphb","c":["light"]},", ",{"t":"a","k":"spell","id":"spell:mage hand|xphb","c":["mage hand"]},", prestidigitation, and several more names so that the line wraps onto a second line"]}]},
 {"title":["1/day each:"],"b":[{"t":"p","c":[{"t":"a","k":"spell","id":"spell:fireball|xphb","c":["fireball"]}]}]}]},
{"t":"table","caption":["Wild Magic Surge"],"roll":"1d8","cols":[{"label":["d8"],"align":"c","w":2},{"label":["Effect"],"w":8},{"label":["Damage"],"align":"r"}],
 "rows":[[{"c":["1"]},{"c":["You glow with a pale light until the end of your next turn."]},{"c":["—"]}],
         [{"c":["2"]},{"b":[{"t":"p","c":["A cell with blocks."]},{"t":"list","style":"bullet","items":[{"b":[{"t":"p","c":["Inside"]}]}]}]},{"c":["1d6"]}],
         [{"c":["3–4"],"span":2}],
         [{"c":["5"]},{"c":["Short row"]}]],
 "foot":[["Rows may be shorter than the columns."]]},
{"t":"inset","style":"note","title":["Designer note"],"b":[{"t":"p","c":["A boxed sidebar."]}]},
{"t":"inset","style":"readaloud","b":[{"t":"p","c":["The air shimmers with heat as you step into the cavern."]}]},
{"t":"inset","style":"variant","title":["Variant: Flanking"],"b":[{"t":"p","c":["Optional rule text."]}]},
{"t":"quote","b":[{"t":"p","c":["Fire is a good servant but a bad master."]}],"by":["A Wizard"],"from":[{"t":"i","c":["Tome of Flames"]}]},
{"t":"hr"},
{"t":"img","path":"spells/PHB/Fireball.webp","w":792,"h":1000,"title":["Fireball"],"credit":"Artist Name"}
]}"""
}
