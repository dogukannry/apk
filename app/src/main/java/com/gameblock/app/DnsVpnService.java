package com.gameblock.app;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
public class DnsVpnService extends VpnService {
    public static volatile boolean active=false;
    public static volatile String error="";
    public static final AtomicLong answered=new AtomicLong(),failed=new AtomicLong();
    private volatile ParcelFileDescriptor tun;
    private Thread reader;
    private ExecutorService pool;
    private final Set<DatagramSocket> sockets=ConcurrentHashMap.newKeySet();
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null || "STOP".equals(intent.getAction())) {stopSelf();return START_NOT_STICKY;}
        if(active)return START_NOT_STICKY;
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("vpn","GameBlock koruması",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,DnsVpnService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,"vpn").setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("GameBlock aktif").setContentText("Filtreli DNS kullanılıyor").setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Durdur",stop).build()).build();
        if(Build.VERSION.SDK_INT>=34)startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(1,n);
        try {
            error=""; answered.set(0);failed.set(0);
            Builder b=new Builder().setSession("GameBlock").setMtu(1500).addAddress("10.111.0.1",32).addDnsServer("10.111.0.2").addRoute("10.111.0.2",32).setBlocking(true).allowFamily(android.system.OsConstants.AF_INET6);
            if(!intent.getBooleanExtra("all",true)){
                ArrayList<String> apps=intent.getStringArrayListExtra("apps");int count=0;
                if(apps!=null)for(String app:apps){try{b.addAllowedApplication(app);count++;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}}
                if(count==0)throw new IOException("Geçerli uygulama seçilmedi");
            }
            tun=b.establish();if(tun==null)throw new IOException("VPN izni yok");
            active=true;pool=new ThreadPoolExecutor(4,8,20,TimeUnit.SECONDS,new ArrayBlockingQueue<>(64),new ThreadPoolExecutor.AbortPolicy());
            final ParcelFileDescriptor fd=tun; final ExecutorService workers=pool; reader=new Thread(()->run(fd,workers),"GameBlock-reader");reader.start();
        } catch(Exception e){error=e.toString();stopSelf();}
        return START_NOT_STICKY;
    }
    private void run(ParcelFileDescriptor fd,ExecutorService workers){
        try {
            FileInputStream in=new FileInputStream(fd.getFileDescriptor());FileOutputStream out=new FileOutputStream(fd.getFileDescriptor());byte[] buffer=new byte[32768];
            while(active&&tun==fd){int len=in.read(buffer);if(len<0)break;int h=Packets.header(buffer,len);if(h<0)continue;byte[] packet=Arrays.copyOf(buffer,len);try{workers.execute(()->handle(fd,out,packet,h));}catch(RejectedExecutionException e){failed.incrementAndGet();}}
        }catch(IOException e){if(active&&tun==fd)error=e.toString();}finally{if(active&&tun==fd)new Handler(Looper.getMainLooper()).post(()->{if(tun==fd)stopSelf();});}
    }
    private void handle(ParcelFileDescriptor fd,FileOutputStream out,byte[] packet,int h){
        byte[] q=Packets.query(packet,h);if((q[2]&128)!=0)return;
        byte[] answer=null;
        for(String upstream:new String[]{"94.140.14.14","94.140.15.15"}){
            if(!active||tun!=fd)return;
            try(DatagramSocket socket=new DatagramSocket()){
                sockets.add(socket);
                try{
                    if(!protect(socket))throw new IOException("DNS socket protect failed");socket.connect(InetAddress.getByName(upstream),53);socket.setSoTimeout(2000);socket.send(new DatagramPacket(q,q.length));byte[] rb=new byte[4096];DatagramPacket p=new DatagramPacket(rb,rb.length);socket.receive(p);int n=p.getLength();if(n<12||rb[0]!=q[0]||rb[1]!=q[1]||(rb[2]&128)==0)throw new IOException("Invalid DNS response");answer=Arrays.copyOf(rb,n);break;
                }finally{sockets.remove(socket);}
            }catch(IOException ignored){}
        }
        if(!active||tun!=fd)return;
        if(answer==null){failed.incrementAndGet();answer=q.clone();answer[2]=(byte)((answer[2]&1)|0x80);answer[3]=(byte)0x82;for(int i=6;i<12;i++)answer[i]=0;}
        else answered.incrementAndGet();
        try{byte[] reply=Packets.response(packet,h,answer);synchronized(out){if(active&&tun==fd)out.write(reply);}}catch(IOException ignored){}
    }
    @Override public void onRevoke(){stopSelf();super.onRevoke();}
    @Override public void onDestroy(){active=false;ParcelFileDescriptor fd=tun;tun=null;if(fd!=null)try{fd.close();}catch(IOException ignored){}for(DatagramSocket s:sockets)s.close();sockets.clear();if(pool!=null)pool.shutdownNow();if(reader!=null)reader.interrupt();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}