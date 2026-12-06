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
    private val dialog=Dialog(ctx,android.R.style.Theme_Material_NoActionBar_Fullscreen)
    private val allRaw=R.raw::class.java.fields.map{it.name}.toSet()
    private val metadata=linkedMapOf<String,Pair<Float,Float>>()
    init{try{ctx.assets.open("studio030/catalog.tsv").bufferedReader().useLines{lines->lines.forEach{line->val v=line.split('\t');if(v.size==3)metadata[v[0]]=v[1].toFloat() to v[2].toFloat()}}}catch(_:Exception){}}
    private val foleyInfo=linkedMapOf<String,List<String>>()
    private val foleyTitles=linkedMapOf<String,String>()
    private val entries=mutableListOf<StudioEntry>()
    private var player:MediaPlayer?=null
    private var auditionFile:java.io.File?=null
    private var mixPlayer:MediaPlayer?=null
    private var generation=0
    private val handler=android.os.Handler(android.os.Looper.getMainLooper())
    private var gateCycleActive=false
    private var current:StudioEntry?=null
    private var asset=""
    private var candidateOrder=emptyList<String>()
    private var category=StudioBrowserRules.initial(initialCategory)
    private var isolated=true
    private var query=""
    private var visible=emptyList<StudioEntry>()
    private lateinit var list:ListView
    private lateinit var detail:LinearLayout
    private lateinit var status:TextView
    private lateinit var progress:TextView
    private lateinit var categoryStrip:LinearLayout
    private lateinit var adapter:ArrayAdapter<String>
    init{
        val pack=linkedMapOf<String,List<String>>()
        for((file,prefix) in listOf("original_audio/catalog.tsv" to "","revised_audio/catalog.tsv" to "revised_")){
            ctx.assets.open(file).bufferedReader().useLines{lines->lines.forEach{line->val parts=line.split('\t');if(parts.size==7)pack[prefix+parts[0]]=parts[6].split(',')}}
        }
        val foley=linkedMapOf<String,MutableList<String>>()
        try{ctx.assets.open("foley031/candidates.tsv").bufferedReader().useLines{lines->lines.forEach{val p=it.split('\t');if(p.size==6&&p[1] in allRaw){foley.getOrPut(p[0]){mutableListOf()}.add(p[1]);foleyInfo[p[1]]=p}}}}catch(_:Exception){}
        try{val data=org.json.JSONObject(ctx.assets.open("foley031/provenance.json").bufferedReader().use{it.readText()}).getJSONArray("sources");for(i in 0 until data.length()){val src=data.getJSONObject(i);foleyTitles[src.getString("id")]=src.getString("title")}}catch(_:Exception){}
        entries+=StudioCatalog(allRaw,pack,music,musicTitles,foley).entries
    }
    private fun dp(value:Int)=(value*ctx.resources.displayMetrics.density+.5f).toInt()
    private fun label(text:String,size:Float=14f)=TextView(ctx).apply{
        this.text=text;textSize=size;setTextColor(0xfff0e7cf.toInt());setPadding(dp(5),dp(2),dp(5),dp(2))
    }
    private fun button(text:String,action:()->Unit)=Button(ctx).apply{
        this.text=text;isAllCaps=false;minHeight=dp(44);minimumHeight=dp(44);setPadding(dp(8),0,dp(8),0);textSize=13f;setOnClickListener{action()}
    }
    private fun row()=LinearLayout(ctx).apply{orientation=LinearLayout.HORIZONTAL}
    private fun column()=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
    private fun fill(r:LinearLayout,text:String,action:()->Unit){r.addView(button(text,action),LinearLayout.LayoutParams(0,-2,1f))}
    private fun key(e:StudioEntry,a:String)="studio030.review."+e.id+"."+a
    private fun reviewed(e:StudioEntry,a:String):Boolean{val k=key(e,a);return prefs.getInt(k+".rating",0)>0||prefs.getString(k+".status","Not tested")!="Not tested"||!prefs.getString(k+".note","").isNullOrBlank()||prefs.getBoolean(k+".confirmed",false)||prefs.getString("studio030.preferred."+e.id,null)==a}
    private fun rated(e:StudioEntry)=e.assets.any{reviewed(e,it)}
    private fun chosen(e:StudioEntry):String=if(e.category=="Characters")"Reference · voice opt-in separate" else if(e.id.startsWith("turbo_"))"Retired · reference only"else if(e.selectable)selected(e.id,e.assets.first())else if(e.id.startsWith("music:"))if(prefs.getString("musicTrackId","faster_does_it")==e.id.removePrefix("music:"))e.assets.first() else "Not selected" else "Preset-dependent / reference"
    fun show(){
        val root=column().apply{setPadding(dp(10),dp(4),dp(10),dp(4));setBackgroundColor(0xff183646.toInt())}
        val head=row();head.gravity=android.view.Gravity.CENTER_VERTICAL
        head.addView(label("Sound Studio",22f),LinearLayout.LayoutParams(0,-2,1f))
        head.addView(button("Foley previews"){foleyPreview()})
        head.addView(button("Copy Feedback"){export(false)})
        head.addView(button("Back"){close()});root.addView(head)
        val strip=HorizontalScrollView(ctx).apply{isHorizontalScrollBarEnabled=false}
        categoryStrip=row();strip.addView(categoryStrip);root.addView(strip)
        for(cat in StudioBrowserRules.categories)categoryStrip.addView(button(cat){changeCategory(cat)})
        progress=label("",12f);root.addView(progress)
        val body=row();root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        list=ListView(ctx).apply{choiceMode=ListView.CHOICE_MODE_SINGLE;dividerHeight=dp(1)}
        adapter=ArrayAdapter(ctx,android.R.layout.simple_list_item_activated_1,mutableListOf<String>())
        list.adapter=adapter;body.addView(list,LinearLayout.LayoutParams(0,-1,1f))
        detail=column().apply{setPadding(dp(12),0,0,0)}
        // One list and one compact review card. Comments and technical details open only on demand.
        body.addView(ScrollView(ctx).apply{isFillViewport=true;addView(detail)},LinearLayout.LayoutParams(0,-1,1.55f))
        status=label("Choose a sound",12f).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END}
        root.addView(status)
        list.setOnItemClickListener{_,_,index,_->visible.getOrNull(index)?.let{openEntry(it)}}
        dialog.setContentView(root);dialog.setOnDismissListener{stop();isolate(false);closed()}
        dialog.show();dialog.window?.setLayout(-1,-1);isolate(true);changeCategory(category)
    }
    private fun foleyName(a:String):String=foleyInfo[a]?.let{foleyTitles[it[2]]?:it[2].replace('_',' ')}?:a
    private fun foleyPreview(){
        val choices=visible.flatMap{e->e.assets.filter{it.startsWith("foley031_")&&it in allRaw}.map{e to it}}
        if(choices.isEmpty()){status.text="No verified Foley alternatives in this category";return}
        stop()
        android.app.AlertDialog.Builder(ctx).setTitle("Recorded Foley · unreviewed").setItems(choices.map{StudioBrowserRules.name(it.first)+" — "+foleyName(it.second)}.toTypedArray()){_,i->val(e,a)=choices[i];openEntry(e);asset=a;render();audition(a)}.setNegativeButton("Back",null).show()
    }
    private fun changeCategory(next:String){
        stop();category=next;query=""
        for(i in 0 until categoryStrip.childCount){val v=categoryStrip.getChildAt(i) as Button;v.alpha=if(v.text.toString()==category)1f else .62f}
        visible=StudioBrowserRules.mainEntries(entries,category)
        refreshList()
        visible.firstOrNull()?.let{openEntry(it)}?:run{current=null;render()}
    }
    private fun refreshList(){
        visible=StudioBrowserRules.mainEntries(entries,category).filter{query.isBlank()||(StudioBrowserRules.name(it)+" "+it.id+" "+it.assets.joinToString()).contains(query,true)}
        adapter.clear();adapter.addAll(visible.map{e->(if(rated(e))"✓  "else "")+StudioBrowserRules.name(e)});adapter.notifyDataSetChanged()
        val index=visible.indexOf(current);if(index>=0)list.setItemChecked(index,true)
        val currentGame=entries.filter{StudioBrowserRules.category(it)!="Advanced"}
        progress.text="Reviewed "+currentGame.count(::rated)+"/"+currentGame.size+" · "+category+" "+visible.count(::rated)+"/"+visible.size
        android.util.Log.i("WriggleRuntime","studio category=$category count=${visible.size} events=${visible.joinToString(","){it.id}}")
    }
    private fun openEntry(e:StudioEntry){
        stop();current=e;candidateOrder=StudioBrowserRules.candidates(e,chosen(e),allRaw);asset=candidateOrder.firstOrNull()?:"unavailable"
        val index=visible.indexOf(e);if(index>=0){list.setItemChecked(index,true);list.smoothScrollToPosition(index)}
        render()
    }
    private fun move(offset:Int){if(visible.isNotEmpty())openEntry(visible[Math.floorMod(visible.indexOf(current)+offset,visible.size)])}
    private fun variant(){
        if(candidateOrder.size<2)return
        val next=(candidateOrder.indexOf(asset)+1)%candidateOrder.size
        stop();asset=candidateOrder[next];render();audition(asset)
    }
    private fun saveReview(e:StudioEntry,value:String){
        if(asset !in allRaw){status.text="This sound is unavailable";return}
        prefs.edit().putString(key(e,asset)+".status",value).apply();refreshList();render()
    }
    private fun comment(e:StudioEntry){
        val k=key(e,asset);val note=EditText(ctx).apply{hint="Optional feedback";setText(prefs.getString(k+".note",""));minLines=2}
        android.app.AlertDialog.Builder(ctx).setTitle(StudioBrowserRules.name(e)).setView(note)
            .setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->prefs.edit().putString(k+".note",note.text.toString()).apply();refreshList();render()}.show()
    }
    private fun details(e:StudioEntry){
        val source=foleyInfo[asset]?.let{"\nSource: "+foleyName(asset)+"\n"+it[3]+"\nLicense: "+it[4]+"\nOutput SHA-256: "+it[5]+"\nTechnical candidate; subjective quality unreviewed."}?:""
        val message="Event: "+e.id+"\n"+assetMeta(asset)+source+"\nGameplay: "+chosen(e)+"\nPreferred: "+prefs.getString("studio030.preferred."+e.id,"Not chosen")
        android.app.AlertDialog.Builder(ctx).setTitle("Sound details").setMessage(message).setPositiveButton("Done",null).show()
    }
    private fun advanced(){
        val options=arrayOf("Search library","Copy all entries","Copy audio diagnostics","Toggle representative mix","Reset feedback")
        android.app.AlertDialog.Builder(ctx).setTitle("Advanced Library").setItems(options){_,i->
            when(i){
                0->{val search=EditText(ctx).apply{hint="Sound or resource ID";setText(query)};android.app.AlertDialog.Builder(ctx).setTitle("Search").setView(search).setPositiveButton("Search"){_,_->query=search.text.toString();refreshList();visible.firstOrNull()?.let{openEntry(it)}}.setNegativeButton("Cancel",null).show()}
                1->export(true)
                2->{val clip=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clip.setPrimaryClip(ClipData.newPlainText("Audio diagnostics",diagnostics()));status.text="Diagnostics copied"}
                3->{stop();isolated=!isolated;isolate(isolated);status.text=if(isolated)"Isolated"else "Representative mix"}
                4->android.app.AlertDialog.Builder(ctx).setMessage("Reset review feedback only? Gameplay choices stay saved.").setNegativeButton("Cancel",null).setPositiveButton("Reset"){_,_->val ed=prefs.edit();prefs.all.keys.filter{it.startsWith("studio030.review.")||it.startsWith("studio030.preferred.")}.forEach{ed.remove(it)};ed.apply();refreshList();render()}.show()
            }
        }.show()
    }
    private fun render(){
        detail.removeAllViews()
        val e=current
        if(e==null){detail.addView(label("No sounds in this view"));return}
        val available=asset in allRaw
        val k=key(e,asset)
        val title=label(StudioBrowserRules.name(e),20f).apply{maxLines=2};detail.addView(title)
        val index=candidateOrder.indexOf(asset)+1
        val committed=chosen(e)
        val summary=when{!available->"Unavailable — no supplied recording";committed==asset->"Current gameplay sound";index==1->"Recommended preview";else->"Alternative "+index}
        detail.addView(label(summary+"  ·  "+index+"/"+candidateOrder.size+if(category=="Advanced")"  ·  "+asset else "",12f))
        if(asset in foleyInfo)detail.addView(label("Recorded Foley · "+foleyName(asset)+" · technical candidate; review "+prefs.getString(k+".status","Not tested"),12f))
        android.util.Log.i("WriggleRuntime","studio event=${e.id} asset=$asset committed=$committed available=$available")
        val playback=row();fill(playback,"▶ Play"){audition(asset)};fill(playback,"■ Stop"){stop()};fill(playback,if(candidateOrder.size>1)"A/B · Next sound" else "One recording"){variant()};detail.addView(playback)
        val stars=row();val rating=prefs.getInt(k+".rating",0)
        for(n in 1..5)fill(stars,if(rating==n)"★ $n"else n.toString()){if(available){prefs.edit().putInt(k+".rating",n).apply();refreshList();render()}}
        detail.addView(stars)
        val state=prefs.getString(k+".status","Not tested")
        val feedback=row();fill(feedback,if(state=="Approved")"✓ Like"else "Like"){saveReview(e,"Approved")};fill(feedback,if(state=="Rejected")"✓ Dislike"else "Dislike"){saveReview(e,"Rejected")};fill(feedback,"Comment"){comment(e)};detail.addView(feedback)
        val choose=row()
        fill(choose,if(prefs.getString("studio030.preferred."+e.id,null)==asset)"✓ Preferred"else "Prefer"){if(available){prefs.edit().putString("studio030.preferred."+e.id,asset).apply();refreshList();render();status.text="Feedback preference saved; gameplay unchanged"}}
        if(e.selectable)fill(choose,if(committed==asset)"✓ In game"else "Use this sound"){if(available&&(metadata[asset]?.first?:Float.MAX_VALUE)<4.8f){use(e.id,asset);render();status.text="Gameplay selection saved"}else status.text="Recording unavailable or too long for gameplay"}
        else if(e.id.startsWith("music:"))fill(choose,if(committed==asset)"✓ In game"else "Use this track"){selectMusic(e.id.removePrefix("music:"));render();status.text="Music selection saved"}
        detail.addView(choose)
        val nav=row();fill(nav,"‹ Previous"){move(-1)};fill(nav,"Next ›"){move(1)};detail.addView(nav)
        if(e.category=="Characters"){
            val captain=PackAudioRules.species.indexOfFirst{species->e.id.removePrefix("reference:").let{it.startsWith(species+"_")||it.startsWith("sink_vox_")&&it.endsWith("_"+species)}}
            if(captain>=0)detail.addView(CheckBox(ctx).apply{text="Enable "+Captains.name(captain)+" reactions in gameplay";isChecked=prefs.getBoolean(StudioRules.voicePreference(captain),false);setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean(StudioRules.voicePreference(captain),checked).apply()}})
        }
        if(category=="Advanced"){
            val extras=row();fill(extras,"Details"){details(e)};fill(extras,"Library options"){advanced()};detail.addView(extras)
            if(e.selectable)detail.addView(button("Reset gameplay sound"){reset(e.id);render()})
            if(e.id.startsWith("gate_"))detail.addView(button("Gate cycle preview"){gateCycle()})
            detail.addView(CheckBox(ctx).apply{text="Heard in live gameplay";isChecked=prefs.getBoolean(k+".confirmed",false);setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean(k+".confirmed",checked).apply();refreshList()}})
        }
    }
    private fun assetMeta(name:String):String=(if(name.startsWith("foley031_"))"Recorded Foley · unreviewed | "else "")+"Asset: "+name+(metadata[name]?.let{" · "+"%.2f".format(java.util.Locale.US,it.first)+"s"}?:"")+(if(name in allRaw)""else " · unavailable")
    private fun releasePlayer(){player?.release();player=null;auditionFile?.delete();auditionFile=null}
    private fun audition(name:String,cycle:Boolean=false,review:StudioEntry?=current){
        if(!cycle)stop()else{generation++;releasePlayer()}
        if(!focus()){status.text="Audio focus unavailable — tap Play again";return}
        val res=ctx.resources.getIdentifier(name,"raw",ctx.packageName);if(res==0){status.text="Recording unavailable";return}
        val token=++generation
        try{
            val mp=MediaPlayer();player=mp
            fun attributes(){mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(if(review?.category=="Music")AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_SONIFICATION).build())}
            attributes()
            try{val fd=ctx.resources.openRawResourceFd(res)?:throw java.io.IOException("Compressed audio");fd.use{mp.setDataSource(it.fileDescriptor,it.startOffset,it.length)}}catch(ex:Exception){
                val file=java.io.File.createTempFile("studio_",".ogg",ctx.cacheDir);auditionFile=file
                ctx.resources.openRawResource(res).use{input->file.outputStream().use{output->input.copyTo(output)}};mp.reset();attributes();mp.setDataSource(file.absolutePath)
            }
            mp.setOnPreparedListener{
                if(token!=generation||player!==mp||!dialog.isShowing)return@setOnPreparedListener
                if(!focus()){stop();status.text="Audio focus lost";return@setOnPreparedListener}
                try{
                    val level=metadata[name]?.second?.let{(.10f/it.coerceAtLeast(.001f)).coerceIn(.18f,.85f)}?:.65f
                    mp.setVolume(level,level);mp.start()
                    if(!isolated&&!cycle&&review?.category!="Music"){try{val other=ctx.resources.getIdentifier("fx_0","raw",ctx.packageName);if(other!=0){mixPlayer=MediaPlayer.create(ctx,other);mixPlayer?.setVolume(.22f,.22f);mixPlayer?.start()}}catch(_:Exception){mixPlayer?.release();mixPlayer=null}}
                    review?.let{prefs.edit().putString(key(it,name)+".heard",if(isolated)"Isolated preview"else "Mix preview").apply()}
                    android.util.Log.i("WriggleAudio","STUDIO031 preview started resource=$name");status.text="Playing "+(review?.let{StudioBrowserRules.name(it)}?:"sound")
                }catch(ex:Exception){stop();status.text="Playback failed: "+ex.javaClass.simpleName}
            }
            mp.setOnCompletionListener{if(token==generation){if(gateCycleActive){releasePlayer()}else{stop();status.text="Finished — tap Play to replay"}}}
            mp.setOnErrorListener{_,what,extra->if(token==generation){stop();status.text="Playback error "+what+"/"+extra};true}
            status.text="Preparing sound…";mp.prepareAsync()
        }catch(ex:Exception){stop();status.text="Preview failed: "+ex.javaClass.simpleName}
    }
    private fun gateCycle(){stop();gateCycleActive=true;for((key,at) in listOf("gate_close" to 0L,"gate_relocate" to 400L,"gate_open" to 1400L)){val e=entries.firstOrNull{it.id==key}?:continue;handler.postDelayed({if(gateCycleActive&&dialog.isShowing)audition(chosen(e).takeIf{it in e.assets}?:e.assets.first(),true,e)},at)};handler.postDelayed({stop();status.text="Gate cycle finished"},1900L)}
    fun stop(){gateCycleActive=false;handler.removeCallbacksAndMessages(null);generation++;releasePlayer();mixPlayer?.release();mixPlayer=null;if(::status.isInitialized)status.text="Stopped"}
    fun close(){if(dialog.isShowing)dialog.dismiss()else stop()}
    private fun export(all:Boolean){
        val info=ctx.packageManager.getPackageInfo(ctx.packageName,0);val build=try{ctx.assets.open("studio030/build.txt").bufferedReader().use{it.readText().trim()}}catch(_:Exception){"unknown"};val out=StringBuilder("Wriggle Blast "+(info.versionName?:"")+" code="+info.versionCode+" build="+build+"\n"+diagnostics().substringBefore('\n')+"\n")
        for(e in entries)for(a in e.assets){val k=key(e,a);val rating=prefs.getInt(k+".rating",0);val state=prefs.getString(k+".status","Not tested");val note=prefs.getString(k+".note","");if(!all&&!reviewed(e,a))continue
            out.appendLine(e.id+" | "+e.title+" | "+a+" | rating="+(if(rating==0)"N/T"else rating.toString())+" | "+state+" | selected="+chosen(e)+" | heard="+prefs.getString(k+".heard","Not tested")+" | preferred="+prefs.getString("studio030.preferred."+e.id,"Not chosen")+" | live="+prefs.getString(k+".live","Not confirmed")+" | confirmedLive="+prefs.getBoolean(k+".confirmed",false)+" | "+note)
        }
        val clipboard=ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clipboard.setPrimaryClip(ClipData.newPlainText("Sound Studio feedback",out.toString()));status.text="Feedback copied"
    }
}
