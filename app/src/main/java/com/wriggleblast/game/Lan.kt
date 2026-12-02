package com.wriggleblast.game

import java.io.*
import java.net.*
import java.util.concurrent.atomic.AtomicBoolean

/** Host owns the simulation; a guest sends input and receives full snapshots at ~25Hz. */
internal data class PeerFrame(val input:Input=Input(),val ready:Boolean=false,val paused:Boolean=false)
class Lan(private val host:Boolean, private val address:String="", private val port:Int=PORT):Closeable {
    @Volatile internal var incoming=PeerFrame();private set
    @Volatile private var outgoing=PeerFrame()
    val remote get()=incoming.input
    var local:Input
        get()=outgoing.input
        set(value){synchronized(this){outgoing=outgoing.copy(input=value)}}
    var localReady:Boolean
        get()=outgoing.ready
        set(value){synchronized(this){outgoing=outgoing.copy(ready=value)}}
    var localPaused:Boolean
        get()=outgoing.paused
        set(value){synchronized(this){outgoing=outgoing.copy(paused=value)}}
    val remoteReady get()=incoming.ready
    val remotePaused get()=incoming.paused
    val bothReady get()=connected&&localReady&&remoteReady
    val matchPaused get()=localPaused||remotePaused
    private fun flags(frame:PeerFrame)=(if(frame.ready)1 else 0) or (if(frame.paused)2 else 0)
    private fun receiveFlags(value:Int,input:Input=Input()){require(value in 0..3);incoming=PeerFrame(input,value and 1!=0,value and 2!=0)}
    @Volatile var latest:State?=null; private set
    @Volatile var status="Connecting…"; private set
    @Volatile var connected=false; private set
    @Volatile private var socket:Socket?=null
    @Volatile private var server:ServerSocket?=null
    @Volatile private var snapshot:ByteArray?=null
    @Volatile private var discovery:HarborDiscovery?=null
    private val running=AtomicBoolean(true)
    private val bytes=ByteArrayOutputStream(8192)
    private val writer=DataOutputStream(bytes)
    @Synchronized fun publish(s:State) {bytes.reset();Wire.state(writer,s);snapshot=bytes.toByteArray()}
    fun start() { Thread({ try {
        if(host) {
            val ss=ServerSocket(); server=ss; if(!running.get()) {ss.close();return@Thread}; ss.reuseAddress=true;ss.bind(InetSocketAddress(port));status="Waiting for player 2…";if(port==PORT){discovery=HarborDiscovery();discovery?.start()};socket=ss.accept();discovery?.close();ss.close()
        } else { val s=Socket();socket=s;s.connect(InetSocketAddress(address,port),5000) }
        val s=socket ?: error("Missing socket"); if(!running.get()) {s.close();return@Thread};s.tcpNoDelay=true;s.soTimeout=5000
        val input=DataInputStream(BufferedInputStream(s.getInputStream()));val out=DataOutputStream(BufferedOutputStream(s.getOutputStream()))
        out.writeUTF("WRIGGLE/17");out.flush();require(input.readUTF()=="WRIGGLE/17") {"Incompatible game version"}
        connected=true;status="Connected"
        while(running.get()) {
            if(host) { val peerFlags=input.readUnsignedByte();val command=Wire.input(input);receiveFlags(peerFlags,command); val data=snapshot;out.writeByte(flags(outgoing));out.writeInt(data?.size ?: 0);if(data!=null)out.write(data);out.flush() }
            else { val command=outgoing;out.writeByte(flags(command));Wire.input(out,command.input);out.flush();val peerFlags=input.readUnsignedByte();val n=input.readInt();require(n in 0..2_000_000);if(n>0) {val data=ByteArray(n);input.readFully(data);latest=Wire.state(DataInputStream(ByteArrayInputStream(data)))};receiveFlags(peerFlags);Thread.sleep(33) }
        }
    } catch(e:Exception) { if(running.get()) status="Connection ended: ${e.message ?: "unknown error"}" } finally {discovery?.close();connected=false;incoming=PeerFrame();try{socket?.close()}catch(_:Exception){};try{server?.close()}catch(_:Exception){} } },"wriggle-lan").apply{isDaemon=true;start()} }
    override fun close() { running.set(false);discovery?.close();connected=false;try{server?.close()}catch(_:Exception){};try{socket?.close()}catch(_:Exception){} }
    companion object {
        fun addresses():List<String> = try { NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.filter { it is Inet4Address && !it.isLoopbackAddress }.mapNotNull{it.hostAddress}.distinct() } catch(_:Exception){emptyList()}
    }
}
