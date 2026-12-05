package com.wriggleblast.game
import java.io.File
fun main(){
    val base=File("app/src/main/assets")
    val raw=File(base,"studio030/catalog.tsv").readLines().filter{it.isNotBlank()}.map{it.substringBefore('\t')}.toSet()
    val pack=linkedMapOf<String,List<String>>()
    for((file,prefix) in listOf("original_audio/catalog.tsv" to "","revised_audio/catalog.tsv" to "revised_"))File(base,file).forEachLine{line->val parts=line.split('\t');if(parts.size==7)pack[prefix+parts[0]]=parts[6].split(',')}
    val music=PackAudioRules.musicIds.associateWith{PackAudioRules.musicResource(it)}
    val foley=linkedMapOf<String,MutableList<String>>()
    File(base,"foley031/candidates.tsv").forEachLine{val p=it.split('\t');if(p.size==6)foley.getOrPut(p[0]){mutableListOf()}.add(p[1])}
    val rows=StudioCatalog(raw,pack,music,music.keys.toList(),foley).entries
    check(foley.values.flatten().all{a->rows.any{a in it.assets}})
    for((key,assets) in foley){val row=rows.single{it.id==key||it.id=="foley:"+key};check(assets.all{it in row.assets});if(row.selectable){check(row.assets.first() !in assets);check(StudioBrowserRules.candidates(row,row.assets.first(),raw).first()==row.assets.first())};if(key.startsWith("character_"))check(!row.selectable)}
    check(foley["fish_contact"].orEmpty().any{it.endsWith("_crunch")||it.endsWith("_toast_bite")})
    check(foley.keys.none{it.startsWith("duck_")||it.startsWith("piano_")||it.startsWith("safe_")||it.startsWith("tire_")})
    val eventKeys=StudioRules.events(StudioRules.importantKeys,StudioRules.fallKeys,StudioRules.polishKeys,StudioRules.packEvents.toList())
    val active=rows.filter{it.id in eventKeys&&!it.id.startsWith("turbo_")&&!it.id.startsWith("snatch_")}
    val missing=active.filter{e->e.assets.none{it in raw}}.map{it.id}
    val absent=rows.flatMap{it.assets}.filter{it!="unavailable"&&it !in raw}.distinct()
    val exposed=rows.flatMap{it.assets}.filter{it in raw}.toSet()
    val unmapped=raw-exposed
    println("STUDIO_CATALOG rows="+rows.size+" declaredEvents="+active.size+" characterReactions="+rows.count{it.category=="Characters"&&it.assets.any{a->a in raw}}+" individualAssets="+exposed.size+" alternativeVariants="+active.sumOf{(it.assets.size-1).coerceAtLeast(0)}+" musicTracks="+music.size+" unavailableReferenceEntries="+rows.count{e->e.id !in eventKeys&&e.assets.none{it in raw}}+" missingEvents="+missing+" absentAssets="+absent+" unmappedRaw="+unmapped)
    check(rows.map{it.id}.distinct().size==rows.size)
    check(missing.isEmpty()&&absent.isEmpty()&&unmapped.isEmpty())
    check(StudioRules.lifecycleKeys().all{k->active.any{it.id==k}})
    check(music.size==8&&"harbor_theme_2" !in raw)
}
