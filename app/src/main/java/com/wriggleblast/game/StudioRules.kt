package com.wriggleblast.game

internal object StudioRules {
    val additional=setOf("snatch_activate","snatch_transfer","snatch_rejected","gate_open","gate_close","gate_relocate","ceiling_warning","supply_release","supply_splash","round_complete","draw_jingle","reward_pickup","victory_jingle","defeat_jingle","gentle_water_ambience","item_armed","item_unavailable","mystery_open","mystery_collection","sink_layer_creak","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear","cue_victory","cue_defeat")
    fun events(important:Set<String>,falls:List<String>,polish:List<String>,legacy:List<String>):Set<String> = (important+falls+polish+legacy.filter{it.isNotBlank()}+CueChoices.options.keys+additional+fallbackIndices.keys+PackAudioRules.curatedPackEvents+setOf("projectile_bounce","block_recolor","item_select")+Item.values().map{it.audioKey}).toSet()
    val fallbackIndices=mapOf("projectile_miss" to 19,"block_water_impact" to 2,"ceiling_warning" to 22,"reward_pickup" to 3,"draw_jingle" to 5,"round_complete" to 5,"mystery_collection" to 3,"mystery_open" to 6,"item_armed" to 10,"item_unavailable" to 6,"snatch_rejected" to 6,"snatch_activate" to 10,"snatch_transfer" to 3)
    fun voicePreference(captain:Int)="voice030.captain."+captain
    fun safeDisable(key:String)=key in setOf("button_tap","button_back","menu_open","character_select","item_select")
    fun selectable(key:String)=!key.startsWith("turbo_")&&key !in setOf("gentle_water_ambience","cue_victory","cue_defeat","sink_layer_creak","sink_layer_splash","sink_layer_bubbles","sink_layer_disappear")
}
