package com.wriggleblast.game

import java.io.*
import java.net.*
import java.util.concurrent.atomic.AtomicBoolean

/** Host owns the simulation; a guest sends input and receives full snapshots at ~25Hz. */
class Lan(private val host:Boolean, private val address:String="", private val port:Int=PORT):Closeable {
    @Volatile var remote=Input(); private set
    @Volatile var local=Input()
    @Volatile var localReady=false
    @Volatile var localPaused=false
    @Volatile var remoteReady=false; private set
    @Volatile var remotePaused=false; private set
    val bothReady get()=connected&&localReady&&remoteReady
    val matchPaused get()=localPaused||remotePaused
    private fun flags()=(if(localReady)1 else 0) or (if(localPaused)2 else 0)
    private fun receiveFlags(value:Int){require(value in 0..3);remoteReady=value and 1!=0;remotePaused=value and 2!=0}
    @Volatile var latest:State?=null; private set
    @Volatile var status="Connecting…"; private set
    @Volatile var connected=false; private set
    @Volatile private var socket:Socket?=null
    @Volatile private var server:ServerSocket?=null
    @Volatile private var snapshot:ByteArray?=null
    @Volatile private var discovery:HarborDiscovery?=null
    private val running=AtomicBoolean(true)
    fun publish(s:State) { val bytes=ByteArrayOutputStream(); DataOutputStream(bytes).use { Wire.state(it,s) }; snapshot=bytes.toByteArray() }
    fun start() { Thread({ try {
        if(host) {
            val ss=ServerSocket(); server=ss; if(!running.get()) {ss.close();return@Thread}; ss.reuseAddress=true;ss.bind(InetSocketAddress(port));status="Waiting for player 2…";if(port==PORT){discovery=HarborDiscovery();discovery?.start()};socket=ss.accept();discovery?.close();ss.close()
        } else { val s=Socket();socket=s;s.connect(InetSocketAddress(address,port),5000) }
        val s=socket ?: error("Missing socket"); if(!running.get()) {s.close();return@Thread};s.tcpNoDelay=true;s.soTimeout=5000
        val input=DataInputStream(BufferedInputStream(s.getInputStream()));val out=DataOutputStream(BufferedOutputStream(s.getOutputStream()))
        out.writeUTF("WRIGGLE/6");out.flush();require(input.readUTF()=="WRIGGLE/6") {"Incompatible game version"}
        connected=true;status="Connected"
        while(running.get()) {
            if(host) { val peerFlags=input.readUnsignedByte();remote=Wire.input(input);receiveFlags(peerFlags); val data=snapshot;out.writeByte(flags());out.writeInt(data?.size ?: 0);if(data!=null)out.write(data);out.flush() }
            else { out.writeByte(flags());Wire.input(out,local);out.flush();val peerFlags=input.readUnsignedByte();val n=input.readInt();require(n in 0..2_000_000);if(n>0) {val data=ByteArray(n);input.readFully(data);latest=Wire.state(DataInputStream(ByteArrayInputStream(data)))};receiveFlags(peerFlags);Thread.sleep(40) }
        }
    } catch(e:Exception) { if(running.get()) status="Connection ended: ${e.message ?: "unknown error"}" } finally {discovery?.close();connected=false;remote=Input();remoteReady=false;remotePaused=false;try{socket?.close()}catch(_:Exception){};try{server?.close()}catch(_:Exception){} } },"wriggle-lan").apply{isDaemon=true;start()} }
    override fun close() { running.set(false);discovery?.close();connected=false;try{server?.close()}catch(_:Exception){};try{socket?.close()}catch(_:Exception){} }
    companion object {
        fun addresses():List<String> = try { NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.filter { it is Inet4Address && !it.isLoopbackAddress }.mapNotNull{it.hostAddress}.distinct() } catch(_:Exception){emptyList()}
    }
}
