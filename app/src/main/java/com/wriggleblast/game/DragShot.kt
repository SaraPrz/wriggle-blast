package com.wriggleblast.game

import kotlin.math.*

/** A single spatial gesture; no clock or target selection is involved. */
internal data class DragSample(val aim:Float,val power:Float)
internal class DragShot(private val radius:Float,private val deadZone:Float=9f){
    init { require(radius>deadZone&&deadZone>0f) }
    var active=false;private set
    var originX=0f;private set
    var originY=0f;private set
    var fingerX=0f;private set
    var fingerY=0f;private set
    var sample:DragSample?=null;private set
    private var presented:DragSample?=null
    var awaitingRelease=false;private set
    fun begin(x:Float,y:Float){
        active=true;originX=x;originY=y;fingerX=x;fingerY=y;sample=null;presented=null;awaitingRelease=false
    }
    fun update(x:Float,y:Float):DragSample?{
        if(!active||awaitingRelease)return sample
        fingerX=x;fingerY=y
        val dx=x-originX;val up=originY-y;val distance=hypot(dx,up)
        sample=if(!distance.isFinite()||distance<=deadZone||up< -deadZone) null
        else DragSample((atan2(max(0f,up),dx)*180f/PI.toFloat()).coerceIn(12f,168f),
            ((distance-deadZone)/(radius-deadZone)).coerceIn(0f,1f))
        if(sample==null)presented=null
        return sample
    }
    /** The renderer marks exactly the parameters used for the visible path and meter. */
    fun present():DragSample? {presented=sample;return presented}
    /** Hold the final sample until it is drawn. Even a quick deliberate drag is
     * shown before it launches, without firing for a tap or an interrupted gesture. */
    fun requestRelease(x:Float,y:Float,canceled:Boolean=false):Boolean{
        if(!active||awaitingRelease||canceled||update(x,y)==null){cancel();return false}
        awaitingRelease=true;presented=null;return true
    }
    fun consumeRelease():DragSample?{
        if(!awaitingRelease||presented==null||presented!=sample)return null
        val result=presented;cancel();return result
    }
    fun cancel(){active=false;sample=null;presented=null;awaitingRelease=false}
}
