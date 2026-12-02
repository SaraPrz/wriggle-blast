package com.wriggleblast.game

import java.io.Closeable
import java.net.*
import java.util.concurrent.atomic.AtomicBoolean

/** LAN-only discovery; the actual match still uses the authoritative TCP connection. */
internal class HarborDiscovery(private val gamePort:Int=PORT,private val discoveryPort:Int=PORT+1):Closeable {
    private val open=AtomicBoolean(true)
    @Volatile private var socket:DatagramSocket?=null
    private val query="WRIGGLE_DISCOVER_12".toByteArray(Charsets.UTF_8)
    fun start(){Thread({
        try{
            if(!open.get())return@Thread
            val s=DatagramSocket(null);socket=s;s.reuseAddress=true;s.bind(InetSocketAddress(discoveryPort));s.soTimeout=400
            while(open.get()){
                val p=DatagramPacket(ByteArray(128),128)
                try{s.receive(p)}catch(_:SocketTimeoutException){continue}
                if(p.length==query.size&&p.data.copyOfRange(p.offset,p.offset+p.length).contentEquals(query)){
                    val answer="WRIGGLE_HOST_12:$gamePort".toByteArray(Charsets.UTF_8)
                    s.send(DatagramPacket(answer,answer.size,p.address,p.port))
                }
            }
        }catch(_:Exception){}finally{socket?.close()}
    },"harbor-discovery").apply{isDaemon=true;start()}}
    override fun close(){open.set(false);socket?.close()}
    companion object {
        internal fun targets():List<InetAddress>{
            val found=linkedSetOf<InetAddress>()
            try{found.add(InetAddress.getByName("255.255.255.255"))}catch(_:Exception){}
            try{for(n in NetworkInterface.getNetworkInterfaces().toList())if(n.isUp&&!n.isLoopback)
                for(a in n.interfaceAddresses)a.broadcast?.let{found.add(it)}}catch(_:Exception){}
            return found.toList()
        }
        fun scan(timeoutMs:Int=1800,port:Int=PORT+1,destinations:List<InetAddress> = targets()):List<String>{
            val found=linkedSetOf<String>()
            try{DatagramSocket().use{s->
                s.broadcast=true;s.soTimeout=180
                val q="WRIGGLE_DISCOVER_12".toByteArray(Charsets.UTF_8)
                val until=System.nanoTime()+timeoutMs*1_000_000L
                var lastSend=0L
                while(System.nanoTime()<until){
                    if(System.nanoTime()-lastSend>400_000_000L){for(a in destinations)try{s.send(DatagramPacket(q,q.size,a,port))}catch(_:Exception){};lastSend=System.nanoTime()}
                    val p=DatagramPacket(ByteArray(128),128)
                    try{s.receive(p);val answer=String(p.data,p.offset,p.length,Charsets.UTF_8);if(answer=="WRIGGLE_HOST_12:$PORT")p.address.hostAddress?.let{found.add(it)}}catch(_:SocketTimeoutException){}
                }
            }}catch(_:Exception){}
            return found.toList()
        }
    }
}
