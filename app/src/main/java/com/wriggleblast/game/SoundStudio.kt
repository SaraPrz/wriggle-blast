package com.wriggleblast.game

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.media.MediaPlayer
import android.media.AudioAttributes
import android.text.TextWatcher
import android.text.Editable
import android.view.View
import android.widget.*

/** A separate landscape review workspace. Audition state is never a gameplay preference. */
internal class SoundStudio(
    private val ctx:Context, private val prefs:SharedPreferences, private val style:String,
    private val music:Map<String,String>, private val musicTitles:List<String>,
    private val important:Set<String>, private val falls:List<String>, private val polish:List<String>, private val legacy:List<String>,
    private val selected:(String,String)->String, private val isolate:(Boolean)->Unit, private val focus:()->Boolean,
    private val use:(String,String)->Unit, private val reset:(String)->Unit,private val selectMusic:(String)->Unit, private val diagnostics:()->String, private val closed:()->Unit, private val initialCategory:String="All sounds"
){
    private data class Entry(val id:String,val title:String,val category:String,val assets:List<String>,val selectable:Boolean=false,val changed:Boolean=false)
    private val dialog=Dialog(ctx,android.R.style.Theme_Material_NoActionBar_Fullscreen)
    private val allRaw=R.raw::class.java.fields.map{it.name}.toSet()
    private val metadata=linkedMapOf<String,Pair<Float,Float>>()
    init{try{ctx.assets.open("studio030/catalog.tsv").bufferedReader().useLines{lines->lines.forEach{line->val v=line.split('\t');if(v.size==3)metadata[v[0]]=v[1].toFloat() to v[2].toFloat()}}}catch(_:Exception){}}
    private val entries=mutableListOf<Entry>()
    private val used=mutableSetOf<String>()
    private var player:MediaPlayer?=null
    private var mixPlayer:MediaPlayer?=null
    private var generation=0
    private val handler=android.os.Handler(android.os.Looper.getMainLooper())
    private var gateCycleActive=false
    private var current:Entry?=null
    private var asset=""
    private var category=initialCategory
    private var filter="All"
    private var query=""
    private var isolated=true
    private lateinit var list:LinearLayout
    private lateinit var detail:LinearLayout
    private lateinit var status:TextView
    private lateinit var progress:TextView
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
        entries+=Entry(id,name,cat,available,selectable&&available.any{it in allRaw},changed);used+=available.filter{it!="unavailable"}
    }
    init{
        val pack=linkedMapOf<String,List<String>>()
        for((file,prefix) in listOf("original_audio/catalog.tsv" to "","revised_audio/catalog.tsv" to "revised_")){
            ctx.assets.open(file).bufferedReader().useLines{lines->lines.forEach{line->val parts=line.split('\t');if(parts.size==7)pack[prefix+parts[0]]=parts[6].split(',')}}
        }
        val events=StudioRules.events(important,falls,polish,legacy).sorted()
        for(key in events){
            val candidates=CueChoices.candidates(key)
            val direct=if(key in falls)listOf("wb29_"+key)else listOf("wb28_"+key,"wb27_"+key,"wb26_"+key).filter{it in allRaw}
            val fallback=(legacy.indexOf(key).takeIf{it>=0}?:StudioRules.fallbackIndices[key])?.let{i->listOf("fx_"+i,"alt_"+i,"original_"+i,"pack_fx_"+i).filter{it in allRaw}}?:emptyList()
            val snatch=when(key){"snatch_activate"->listOf("fx_10");"snatch_transfer"->listOf("alt_3","fx_3");else->emptyList()}
            val assets=(candidates+direct+pack[key].orEmpty()+pack["revised_"+key].orEmpty()+fallback+snatch).distinct()
            add(key,title(key),if(key.startsWith("turbo_"))"Legacy & reference"else category(key),assets,StudioRules.selectable(key),candidates.any{it.startsWith("wb30_")})
        }
        for((key,assets) in pack)if(key !in events&&key !in music.keys&&assets.none{it== "harbor_theme_2"}){
            val species=PackAudioRules.species.indexOfFirst{key.startsWith(it+"_")||key.endsWith("_"+it)&&key.startsWith("sink_vox_")}
            val voice=species>=0
            val name=if(voice)Captains.name(species)+" · "+title(key.removePrefix(PackAudioRules.species[species]+"_"))else title(key)
            add("reference:"+key,name,if(voice)"Characters"else "Legacy & reference",assets)
        }
        for(i in PackAudioRules.species.size until 10)add("reference:captain_$i",Captains.name(i)+" · no supplied individual voice", "Characters",emptyList())
        for((i,key) in music.keys.withIndex())add("music:"+key,musicTitles[i],"Music",listOf(music.getValue(key)))
        for(raw in (allRaw-used).sorted())if(raw!="harbor_theme_2"&&!raw.startsWith("original_pack_music_"))add("asset:"+raw,title(raw),"Legacy & reference",listOf(raw))
        android.util.Log.i("WriggleAudio","Sound Studio entries="+entries.size+" preview assets="+used.size+" missing="+used.count{it !in allRaw}+" active music="+music.size+" character entries="+entries.count{it.category=="Characters"})
    }
    private fun label(text:String,size:Float=14f)=TextView(ctx).apply{this.text=text;textSize=size;setTextColor(0xfff0e7cf.toInt());setPadding(5,3,5,3)}
    private fun button(text:String,action:()->Unit)=Button(ctx).apply{this.text=text;isAllCaps=false;minHeight=42;setOnClickListener{action()}}
    private fun row()=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
    private fun column()=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
    private fun key(e:Entry,a:String)="studio030.review."+e.id+"."+a
    private fun rated(e:Entry)=e.assets.any{prefs.getInt(key(e,it)+".rating",0)>0||prefs.getString(key(e,it)+".status","Not tested")!="Not tested"}
    private fun chosen(e:Entry):String=if(e.category=="Characters")"Reference · voice opt-in separate" else if(e.id.startsWith("turbo_"))"Retired · reference only"else if(e.selectable)selected(e.id,e.assets.first())else if(e.id.startsWith("music:"))if(prefs.getString("musicTrackId","faster_does_it")==e.id.removePrefix("music:"))e.assets.first() else "Not selected" else "Preset-dependent / reference"
    fun show(){
        val root=column().apply{setPadding(12,6,12,6);setBackgroundColor(0xff183646.toInt())}
        val head=row();head.addView(label("SOUND STUDIO",23f),LinearLayout.LayoutParams(0,-2,1f));head.addView(button("Copy reviewed"){export(false)});head.addView(button("Copy all"){export(true)});head.addView(button("Diagnostics"){val clip=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clip.setPrimaryClip(ClipData.newPlainText("Audio diagnostics",diagnostics()));status.text="Diagnostics copied"});head.addView(button("Back"){close()});root.addView(head)
        progress=label("",12f);root.addView(progress)
        val filters=row()
        val cats=listOf("All sounds")+entries.map{it.category}.distinct().sorted()
        val nav=Spinner(ctx);nav.adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,cats);nav.setSelection(cats.indexOf(category).coerceAtLeast(0));filters.addView(nav,LinearLayout.LayoutParams(0,-2,1f))
        val search=EditText(ctx).apply{hint="Search sounds or assets";setSingleLine(true);setTextColor(Color.WHITE);setHintTextColor(0xffb3c5ca.toInt())};filters.addView(search,LinearLayout.LayoutParams(0,-2,1.5f))
        val fs=listOf("All","Untested","Approved","Rejected","Low-rated","Changed");val filterView=Spinner(ctx);filterView.adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,fs);filters.addView(filterView,LinearLayout.LayoutParams(0,-2,1f));root.addView(filters)
        val body=row();root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        list=column();body.addView(ScrollView(ctx).apply{addView(list)},LinearLayout.LayoutParams(0,-1,1f))
        detail=column();body.addView(ScrollView(ctx).apply{addView(detail)},LinearLayout.LayoutParams(0,-1,1.5f))
        val foot=row();foot.addView(button("Stop"){stop()});foot.addView(button("Isolated / mix"){isolated=!isolated;isolate(isolated);status.text=if(isolated)"Isolated · music paused"else "Mix · music enabled"});foot.addView(button("Reset review"){android.app.AlertDialog.Builder(ctx).setMessage("Reset review ratings and comments only?").setNegativeButton("Cancel",null).setPositiveButton("Reset"){_,_->val ed=prefs.edit();prefs.all.keys.filter{it.startsWith("studio030.review.")}.forEach{ed.remove(it)};ed.apply();refreshList();render()}.show()});status=label("Choose a sound",12f);foot.addView(status,LinearLayout.LayoutParams(0,-2,1f));root.addView(foot)
        fun listen(sp:Spinner,action:(Int)->Unit){sp.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){action(position)};override fun onNothingSelected(parent:AdapterView<*>?){}}}
        listen(nav){category=cats[it];refreshList()};listen(filterView){filter=fs[it];refreshList()}
        search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){query=s.toString();refreshList()};override fun afterTextChanged(e:Editable?){} })
        dialog.setContentView(root);dialog.setOnDismissListener{stop();isolate(false);closed()};dialog.show();dialog.window?.setLayout(-1,-1);isolate(true);refreshList()
    }
    private fun refreshList(){
        list.removeAllViews();val group=entries.filter{category=="All sounds"||it.category==category}
        progress.text="Reviewed "+entries.count(::rated)+"/"+entries.size+" · Category "+group.count(::rated)+"/"+group.size+" · "+style
        val matching=group.filter{e->(query.isBlank()||(e.title+" "+e.id+" "+e.assets.joinToString(" ")).contains(query,true))&&when(filter){"Untested"->!rated(e);"Approved","Rejected"->e.assets.any{prefs.getString(key(e,it)+".status","")==filter};"Low-rated"->e.assets.any{prefs.getInt(key(e,it)+".rating",0) in 1..2};"Changed"->e.changed;else->true}}
        for(e in matching)list.addView(button((if(rated(e))"✓ "else "")+e.title+" · "+e.assets.size){stop();current=e;asset=if(e.selectable)chosen(e).takeIf{it in e.assets}?:e.assets.first()else e.assets.first();render()})
    }
    private fun render(){
        detail.removeAllViews();val e=current?:return
        detail.addView(label(e.title,20f));detail.addView(label(e.category+" · "+e.id+"\nGameplay: "+chosen(e)))
        val variants=Spinner(ctx);variants.adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,e.assets.map{it+(if(it !in allRaw)" · unavailable"else if(it==chosen(e))" · selected"else "")});variants.setSelection(e.assets.indexOf(asset).coerceAtLeast(0));detail.addView(variants)
        val meta=label(assetMeta(asset));detail.addView(meta)
        val actions=row();actions.addView(button("Play / replay"){audition(asset)});actions.addView(button("Stop"){stop()});detail.addView(actions)
        if(e.selectable){val choose=row();choose.addView(button("Use this sound"){if(asset in e.assets&&asset in allRaw&&(metadata[asset]?.first?:0f)<4.8f){use(e.id,asset);status.text="Saved gameplay sound";render()}else status.text="Unavailable or too long for the gameplay mixer"});choose.addView(button("Recommended"){reset(e.id);render()});detail.addView(choose);val options=row();options.addView(button("Reject all"){val ed=prefs.edit();for(a in e.assets)ed.putString(key(e,a)+".status","Rejected");ed.apply();refreshList();reviewReset(e)});if(StudioRules.safeDisable(e.id))options.addView(button("Disable"){use(e.id,"disabled");render()});detail.addView(options)}
        if(e.category=="Characters"){
            val captain=PackAudioRules.species.indexOfFirst{species->e.id.removePrefix("reference:").let{it.startsWith(species+"_")||it.startsWith("sink_vox_")&&it.endsWith("_"+species)}}
            if(captain>=0)detail.addView(CheckBox(ctx).apply{text="Enable "+Captains.name(captain)+" reactions in gameplay (Original / Harbor presets only)";isChecked=prefs.getBoolean(StudioRules.voicePreference(captain),false);setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean(StudioRules.voicePreference(captain),checked).apply()}})
        }
        if(e.category=="Gate")detail.addView(button("Gate cycle preview"){gateCycle()})
        if(e.id.startsWith("music:"))detail.addView(button("Use this track"){selectMusic(e.id.removePrefix("music:"));status.text="Saved gameplay track";render()})
        val review=column();detail.addView(review)
        fun reviewForm(){
            review.removeAllViews();val k=key(e,asset)
            val stars=RatingBar(ctx,null,android.R.attr.ratingBarStyleSmall).apply{numStars=5;stepSize=1f;isIndicator=false;rating=prefs.getInt(k+".rating",0).toFloat();setOnRatingBarChangeListener{_,r,_->prefs.edit().putInt(k+".rating",r.toInt()).apply();refreshList()}};review.addView(stars)
            val states=listOf("Not tested","Approved","Rejected","Keep current");val spinner=Spinner(ctx);spinner.adapter=ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,states);spinner.setSelection(states.indexOf(prefs.getString(k+".status","Not tested")).coerceAtLeast(0));review.addView(spinner)
            spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){prefs.edit().putString(k+".status",states[position]).apply();refreshList()};override fun onNothingSelected(parent:AdapterView<*>?){}}
            val note=EditText(ctx).apply{hint="Short feedback";setTextColor(Color.WHITE);setText(prefs.getString(k+".note",""));setSingleLine(false)};review.addView(note)
            review.addView(CheckBox(ctx).apply{text="I heard this in live gameplay";isChecked=prefs.getBoolean(k+".confirmed",false);setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean(k+".confirmed",checked).apply()}})
            note.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){prefs.edit().putString(k+".note",s.toString()).apply()};override fun afterTextChanged(e:Editable?){} })
        }
        variants.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){val next=e.assets[position];if(next!=asset)stop();asset=next;meta.text=assetMeta(asset);reviewForm()};override fun onNothingSelected(parent:AdapterView<*>?){}}
        reviewForm()
    }
    private fun reviewReset(e:Entry){current=e;render()}
    private fun assetMeta(name:String):String="Asset: "+name+(metadata[name]?.let{" · "+"%.2f".format(java.util.Locale.US,it.first)+"s"}?:"")+(if(name in allRaw)""else " · unavailable")
    private fun audition(name:String,cycle:Boolean=false,review:Entry?=current){
        if(!cycle)stop()else{generation++;player?.release();player=null};if(!focus()){status.text="Audio focus unavailable";return}
        val res=ctx.resources.getIdentifier(name,"raw",ctx.packageName);if(res==0){status.text="Unavailable: "+name;return}
        val token=++generation
        try{
            val mp=MediaPlayer.create(ctx,res)?:error("Cannot prepare asset")
            player=mp;val level=metadata[name]?.second?.let{(.10f/it.coerceAtLeast(.001f)).coerceIn(.18f,.85f)}?:.65f;mp.setVolume(level,level);mp.setOnCompletionListener{if(token==generation){if(gateCycleActive){player?.release();player=null}else{stop();status.text="Finished: "+name}}};mp.setOnErrorListener{_,_,_->if(token==generation){stop();status.text="Playback error: "+name};true}
            mp.start();if(!isolated&&!cycle&&review?.category!="Music"){try{val other=ctx.resources.getIdentifier("fx_0","raw",ctx.packageName);if(other!=0){mixPlayer=MediaPlayer.create(ctx,other);mixPlayer?.setVolume(.22f,.22f);mixPlayer?.start()}}catch(_:Exception){mixPlayer?.release();mixPlayer=null}};review?.let{prefs.edit().putString(key(it,name)+".heard",if(isolated)"Isolated preview"else "Mix preview").apply()};status.text="Playing "+name+" · "+(mp.duration/1000f)+"s"
        }catch(ex:Exception){stop();status.text="Preview failed: "+ex.javaClass.simpleName}
    }
    private fun gateCycle(){stop();gateCycleActive=true;for((key,at) in listOf("gate_close" to 0L,"gate_relocate" to 400L,"gate_open" to 1400L)){val e=entries.firstOrNull{it.id==key}?:continue;handler.postDelayed({if(gateCycleActive&&dialog.isShowing)audition(chosen(e).takeIf{it in e.assets}?:e.assets.first(),true,e)},at)};handler.postDelayed({stop();status.text="Gate cycle finished"},1900L)}
    fun stop(){gateCycleActive=false;handler.removeCallbacksAndMessages(null);generation++;player?.release();player=null;mixPlayer?.release();mixPlayer=null;if(::status.isInitialized)status.text="Stopped"}
    fun close(){if(dialog.isShowing)dialog.dismiss()else stop()}
    private fun export(all:Boolean){
        val info=ctx.packageManager.getPackageInfo(ctx.packageName,0);val out=StringBuilder("Wriggle Blast "+(info.versionName?:"")+" code="+info.versionCode+"\n"+diagnostics().substringBefore('\n')+"\n")
        for(e in entries)for(a in e.assets){val k=key(e,a);val rating=prefs.getInt(k+".rating",0);val state=prefs.getString(k+".status","Not tested");val note=prefs.getString(k+".note","");if(!all&&rating==0&&state=="Not tested"&&note.isNullOrBlank()&&!prefs.getBoolean(k+".confirmed",false))continue
            out.appendLine(e.id+" | "+e.title+" | "+a+" | rating="+(if(rating==0)"N/T"else rating.toString())+" | "+state+" | selected="+chosen(e)+" | heard="+prefs.getString(k+".heard","Not tested")+" | live="+prefs.getString(k+".live","Not confirmed")+" | confirmedLive="+prefs.getBoolean(k+".confirmed",false)+" | "+note)
        }
        val clipboard=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clipboard.setPrimaryClip(ClipData.newPlainText("Sound Studio feedback",out.toString()));status.text="Feedback copied"
    }
}
