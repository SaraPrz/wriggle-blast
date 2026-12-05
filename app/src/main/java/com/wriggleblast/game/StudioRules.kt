package com.wriggleblast.game

internal object StudioRules {
    val cartoonKeys=setOf("cannon_fire","cannon_reload","bomb_launch","bomb_explosion","shotgun_fire","shotgun_hit","laser_fire","laser_cut","dynamite_launch","dynamite_fuse","dynamite_explosion","meteor_warning","meteor_descent","meteor_impact","mine_activate","mine_splash","mine_fuse","mine_explosion","piranha_activate","fish_armed","fish_contact","freeze_activate","freeze_expire","reverse_activate","reverse_expire","shield_activate","shield_absorb","shield_break","heal_activate","mystery_collection","mystery_open","mystery_reveal","block_match_small","block_match_medium","block_match_large","block_recolor","projectile_bounce","direct_hit","small_splash","block_water_impact","button_tap","victory_jingle","defeat_jingle")
    val polishKeys=listOf("laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","fish_armed","fish_contact","fish_expire","mine_activate","mine_armed","mine_contact","mine_expire","reverse_activate","reverse_expire","freeze_activate","freeze_expire","turbo_activate","turbo_expire","shield_activate","shield_absorb","shield_break","shield_expire","item_protected","heal_activate","pump_activate","tide_activate","bomb_launch","bomb_explosion","block_match_small","block_match_medium","block_match_large","sink_creak","sink_splash","sink_bubbles","button_tap","falling_warning","anvil_impact","safe_impact")+cartoonKeys
    val newMineKeys=setOf("mine_splash","mine_fuse","mine_explosion","mystery_reveal","mystery_collection","mystery_open","snatch_activate","snatch_transfer","snatch_rejected")
    val newWeaponKeys=setOf("dynamite_launch","dynamite_fuse","dynamite_explosion","meteor_warning","meteor_descent","meteor_impact")
    val importantKeys=newMineKeys.filterNot{it.startsWith("snatch_")}.toSet()+newWeaponKeys+setOf("laser_fire","laser_cut","shotgun_fire","shotgun_hit","piranha_activate","fish_armed","fish_contact","fish_expire","mine_activate","mine_armed","mine_contact","mine_expire","reverse_activate","reverse_expire","freeze_activate","freeze_expire","turbo_activate","turbo_expire","shield_activate","shield_absorb","shield_break","shield_expire","item_protected","heal_activate","pump_activate","tide_activate","bomb_launch","bomb_explosion")
    val fallKeys=HazardKind.values().flatMap{listOf(it.descentCue,it.impactCue,it.cue+"_water")}+listOf("hazard_settle","hazard_settle_light","block_rebound","block_rebound_water")
    val packEvents=arrayOf("cannon_fire","direct_hit","small_splash","item_pickup","bomb_explosion","victory_jingle","button_tap","round_countdown","round_start","defeat_jingle","cannon_reload","block_match_small","gate_open","direct_hit","","water_rising","heal_activate","block_recolor","bomb_launch","falling_warning","tire_bounce","falling_warning","anvil_impact","","","pump_activate","shield_activate")
    val additional=setOf("snatch_activate","snatch_transfer","snatch_rejected","gate_open","gate_close","gate_relocate","ceiling_warning","supply_release","supply_splash","round_complete","draw_jingle","reward_pickup","victory_jingle","defeat_jingle","gentle_water_ambience","item_armed","item_unavailable","mystery_open","mystery_collection","sink_layer_creak","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear","cue_victory","cue_defeat")
    fun events(important:Set<String>,falls:List<String>,polish:List<String>,legacy:List<String>):Set<String> = (important+falls+polish+legacy.filter{it.isNotBlank()}+CueChoices.options.keys+additional+fallbackIndices.keys+PackAudioRules.curatedPackEvents+setOf("projectile_bounce","block_recolor","item_select")+lifecycleKeys()).toSet()
    fun lifecycleKeys():Set<String>{
        val item=Item.values().flatMap{k->ItemStage.values().flatMap{stage->listOf(0f,1f).mapNotNull{amount->ItemAudioRules.key(ItemEvent(1,0,1,k.ordinal,stage.ordinal,amount,0f))}}}
        val fall=(-1 until HazardKind.values().size).flatMap{k->FallAudioStage.values().mapNotNull{stage->FallAudioRules.key(FallAudioEvent(1,1,0,k,stage.ordinal,0f))}}
        return (item+fall).toSet()
    }
    val fallbackIndices=mapOf("projectile_bounce" to 1,"item_select" to 6,"supply_release" to 22,"supply_splash" to 2,"projectile_miss" to 19,"block_water_impact" to 2,"ceiling_warning" to 22,"reward_pickup" to 3,"draw_jingle" to 5,"round_complete" to 5,"mystery_collection" to 3,"mystery_open" to 6,"item_armed" to 10,"item_unavailable" to 6,"snatch_rejected" to 6,"snatch_activate" to 10,"snatch_transfer" to 3)
    fun voicePreference(captain:Int)="voice030.captain."+captain
    fun safeDisable(key:String)=key in setOf("button_tap","button_back","menu_open","character_select","item_select")
    fun selectable(key:String)=!key.startsWith("turbo_")&&!key.startsWith("snatch_")&&key !in setOf("gentle_water_ambience","cue_victory","cue_defeat","sink_layer_creak","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear")
}

internal data class StudioEntry(val id:String,val title:String,val category:String,val assets:List<String>,val selectable:Boolean=false,val changed:Boolean=false)
internal class StudioCatalog(private val allRaw:Set<String>,private val pack:Map<String,List<String>>,private val music:Map<String,String>,private val musicTitles:List<String>,private val foley:Map<String,List<String>> = emptyMap()){
    private val falls=StudioRules.fallKeys
    private val important=StudioRules.importantKeys
    private val polish=StudioRules.polishKeys
    private val legacy=StudioRules.packEvents.toList()
    val entries=mutableListOf<StudioEntry>()
    private val used=mutableSetOf<String>()
    private fun title(s:String)=s.replace('_',' ').replaceFirstChar{it.uppercase()}
    private fun category(key:String)=when{
        key.startsWith("gate_")->"Gate"
        key in falls||key.contains("anvil")||key.contains("safe_")||key.contains("duck")||key.contains("tire")||key.startsWith("falling_")->"Falling objects"
        key.startsWith("block_")->"Blocks"
        key.startsWith("supply_")||key.startsWith("item_")||key.startsWith("mystery_")||key.startsWith("reward_")->"Crates & inventory"
        key.startsWith("cannon_")||key.startsWith("projectile_")||key=="direct_hit"->"Cannon"
        key.startsWith("water_")||key.contains("splash")||key.startsWith("sink_")||key.contains("ambience")||key=="ceiling_warning"->"Water & environment"
        key.startsWith("button_")||key.startsWith("round_")||key.endsWith("jingle")||key.startsWith("menu_")||key.startsWith("match_")->"Interface & match"
        else->"Weapons & items"
    }
    private fun add(id:String,name:String,cat:String,assets:List<String>,selectable:Boolean=false,changed:Boolean=false){
        val available=assets.distinct().ifEmpty{listOf("unavailable")}
        entries+=StudioEntry(id,name,cat,available,selectable&&available.any{it in allRaw},changed);used+=available.filter{it!="unavailable"}
    }
    init{
        val events=StudioRules.events(important,falls,polish,legacy).sorted()
        for(key in events){
            val candidates=CueChoices.candidates(key)
            val direct=if(key in falls)listOf("wb29_"+key)else listOf("wb30_"+key,"wb28_"+key,"wb27_"+key,"wb26_"+key).filter{it in allRaw}
            val fallback=(legacy.indices.filter{legacy[it]==key}+listOfNotNull(StudioRules.fallbackIndices[key])).distinct().flatMap{i->listOf("fx_"+i,"alt_"+i,"original_"+i,"pack_fx_"+i).filter{it in allRaw}}
            val snatch=when(key){"snatch_activate"->listOf("fx_10");"snatch_transfer"->listOf("alt_3","fx_3");else->emptyList()}
            val assets=(candidates+direct+pack[key].orEmpty()+pack["revised_"+key].orEmpty()+fallback+snatch+foley[key].orEmpty().filter{it in allRaw}).distinct()
            add(key,title(key),if(key.startsWith("turbo_")||key.startsWith("snatch_"))"Legacy & reference"else category(key),assets,StudioRules.selectable(key),candidates.any{it.startsWith("wb30_")})
        }
        for((key,assets) in foley)if(key !in events)add("foley:"+key,title(key),if(key.startsWith("character_"))"Characters"else "Legacy & reference",assets.filter{it in allRaw})
        for((key,assets) in pack)if(key !in events&&key !in music.keys&&assets.none{it== "harbor_theme_2"}){
            val species=PackAudioRules.species.indexOfFirst{key.startsWith(it+"_")||key.endsWith("_"+it)&&key.startsWith("sink_vox_")}
            val voice=species>=0
            val name=if(voice)Captains.name(species)+" · "+title(key.removePrefix(PackAudioRules.species[species]+"_"))else title(key)
            add("reference:"+key,name,if(voice)"Characters"else "Legacy & reference",assets)
        }
        for(i in PackAudioRules.species.size until 10)add("reference:captain_$i",Captains.name(i)+" · no supplied individual voice", "Characters",emptyList())
        for((i,key) in music.keys.withIndex())add("music:"+key,musicTitles[i],"Music",listOf(music.getValue(key)))
        for(raw in (allRaw-used).sorted())if(raw!="harbor_theme_2"&&!raw.startsWith("original_pack_music_"))add("asset:"+raw,title(raw),"Legacy & reference",listOf(raw))
    }
}

/** Main browser vocabulary. The full catalog remains authoritative and available in Advanced. */
internal object StudioBrowserRules {
    val categories=listOf("Characters","Weapons","Falling objects","Blocks","Water & boats","Gate","Mystery crates","Interface","Music","Advanced")
    fun category(e:StudioEntry)=when(e.category){
        "Cannon","Weapons & items"->"Weapons"
        "Water & environment"->"Water & boats"
        "Crates & inventory"->"Mystery crates"
        "Interface & match"->"Interface"
        "Legacy & reference"->"Advanced"
        else->e.category
    }
    fun initial(value:String)=when(value){
        "All sounds"->"Weapons"
        "Cannon","Weapons & items"->"Weapons"
        "Water & environment"->"Water & boats"
        "Crates & inventory"->"Mystery crates"
        "Interface & match"->"Interface"
        "Legacy & reference"->"Advanced"
        else->value.takeIf{it in categories}?:"Weapons"
    }
    fun name(e:StudioEntry):String{
        val k=e.id
        val hazard=HazardKind.values().firstOrNull{k.startsWith(it.cue+"_")}
        if(hazard!=null){
            val suffix=k.removePrefix(hazard.cue+"_")
            return hazard.title+" — "+when(suffix){"fall"->"Falling sound";"impact"->"Impact";"water"->"Water contact";else->suffix.replace('_',' ')}
        }
        return when(k){
            "cannon_fire"->"Bazooka — Fire"
            "cannon_reload"->"Bazooka — Reload"
            "direct_hit"->"Projectile — Direct hit"
            "small_splash"->"Water — Small splash"
            "gate_close"->"Gate — Close"
            "gate_relocate"->"Gate — Slide"
            "gate_open"->"Gate — Open"
            "freeze_activate"->"Freeze — Ice forms"
            "freeze_expire"->"Freeze — Thaw"
            "mystery_collection"->"Mystery crate — Collect"
            "mystery_open"->"Mystery crate — Open"
            "mystery_reveal"->"Mystery crate — Reveal"
            "fish_contact"->"Piranha — Bite"
            "fish_armed"->"Piranha — Swim"
            "block_recolor"->"Blocks — Recolor"
            else->e.title
        }
    }
    fun candidates(e:StudioEntry,selected:String,available:Set<String>):List<String>{
        val valid=e.assets.filter{it in available}.distinct()
        return if(valid.isEmpty())e.assets else (listOf(selected).filter{it in valid}+valid).distinct()
    }
    fun mainEntries(entries:List<StudioEntry>,category:String)=entries.filter{category=="Advanced"||category(it)==category}
}
